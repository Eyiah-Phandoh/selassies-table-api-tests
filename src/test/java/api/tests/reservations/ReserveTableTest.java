package api.tests.reservations;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Reservation;
import api.models.ReserveTableRequest;
import api.models.Table;
import api.utils.Bookings;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.GET_RESERVATION;
import static api.specs.Operation.RESERVE_TABLE;
import static api.specs.RequestSpecs.api;
import static api.specs.RequestSpecs.apiWithKey;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.errorNaming;
import static api.specs.ResponseSpecs.notFound;
import static api.specs.ResponseSpecs.refusal;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static api.utils.BadInput.UNREADABLE_JSON;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Reserve a table")
@DisplayName("Reserve a table")
@Tag("reservations")
class ReserveTableTest extends BaseTest {

    private static final ReserveTableRequest VALID = Bookings.standard();

    @Test
    @DisplayName("V1: A new reservation is returned with a link that leads to it")
    void reservesTable() {
        Table table = addTable();

        Response response =
                given().spec(apiWithKey(Bookings.newKey())).body(VALID)
                .when().post(RESERVE_TABLE.path(), table.id())
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", nullValue()).extract().response();

        Reservation created = response.as(Reservation.class);
        assertEquals(Reservation.of(created.id(), VALID.forTable(table.id())), created);
        assertThat(response.header("Location"), endsWith("/api/reservations/" + created.id()));
        Reservation linked =
                given().spec(api())
                .when().get(response.header("Location"))
                .then().spec(documented(GET_RESERVATION, 200)).extract().as(Reservation.class);
        assertEquals(created, linked);
    }

    @Test
    @DisplayName("V2: Accepts a party that exactly fills the table")
    void acceptsFullTable() {
        Table table = addTable(4);

        reserve(table.id(), Bookings.newKey(), VALID.withPartySize(4))
        .then().spec(documented(RESERVE_TABLE, 201)).body("partySize", equalTo(4));
    }

    @Test
    @DisplayName("V2: Accepts the longest name and key allowed")
    void acceptsLongestNameAndKey() {
        Table table = addTable();
        String name = "n".repeat(100);
        String key = Bookings.newKey() + "k".repeat(255 - Bookings.newKey().length());

        reserve(table.id(), key, VALID.withGuestName(name))
        .then().spec(documented(RESERVE_TABLE, 201)).body("guestName", equalTo(name));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBookings")
    @DisplayName("V3: Refuses, and books nothing, given")
    @Tag("negative")
    void refusesInvalidBooking(InvalidCase invalid) {
        Table table = addTable();

        given().spec(apiWithKey(Bookings.newKey())).body(TestDataReader.spoil(VALID, invalid))
        .when().post(RESERVE_TABLE.path(), table.id())
        .then().spec(errorNaming(invalid.field(), RESERVE_TABLE, 400));

        assertThat(reservationsFor(table.id()), empty());
    }

    @Test
    @DisplayName("V4: Refuses a booking without an Idempotency-Key")
    @Tag("negative")
    void refusesMissingKey() {
        Table table = addTable();

        given().spec(api()).body(VALID)
        .when().post(RESERVE_TABLE.path(), table.id())
        .then().spec(errorNaming("Idempotency-Key", RESERVE_TABLE, 400));

        assertThat(reservationsFor(table.id()), empty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidKeys")
    @DisplayName("V4: Refuses an Idempotency-Key with")
    @Tag("negative")
    void refusesInvalidKey(String problem, String key) {
        Table table = addTable();

        reserve(table.id(), key, VALID)
        .then().spec(errorNaming("Idempotency-Key", RESERVE_TABLE, 400));

        assertThat(reservationsFor(table.id()), empty());
    }

    @Test
    @DisplayName("V5: Refuses a body that names a different table from the path")
    @Tag("negative")
    void refusesMismatchedTable() {
        Table table = addTable();
        Table other = addTable();

        given().spec(apiWithKey(Bookings.newKey())).body(VALID.forTable(other.id()))
        .when().post(RESERVE_TABLE.path(), table.id())
        .then().spec(errorNaming("tableId", RESERVE_TABLE, 400));

        assertThat(reservationsFor(table.id()), empty());
        assertThat(reservationsFor(other.id()), empty());
    }

    @Test
    @DisplayName("V6: Refuses JSON that cannot be read")
    @Tag("negative")
    void refusesUnreadableJson() {
        Table table = addTable();

        given().spec(apiWithKey(Bookings.newKey())).body(UNREADABLE_JSON)
        .when().post(RESERVE_TABLE.path(), table.id())
        .then().spec(error(RESERVE_TABLE, 400));
    }

    @Test
    @DisplayName("V6: Refuses a table id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(apiWithKey(Bookings.newKey())).body(VALID)
        .when().post(RESERVE_TABLE.path(), UNREADABLE_ID)
        .then().spec(errorNaming("tableId", RESERVE_TABLE, 400));
    }

    @Test
    @DisplayName("V7: Refuses a date in the past")
    @Tag("negative")
    void refusesPastDate() {
        Table table = addTable();

        reserve(table.id(), Bookings.newKey(), VALID.withDate(Bookings.daysFromToday(-1)))
        .then().spec(errorNaming("date", RESERVE_TABLE, 400));

        assertThat(reservationsFor(table.id()), empty());
    }

    @Test
    @DisplayName("V8: Refuses a party one larger than the table")
    @Tag("negative")
    void refusesPartyTooLarge() {
        Table table = addTable(4);

        reserve(table.id(), Bookings.newKey(), VALID.withPartySize(5))
        .then().spec(refusal(RESERVE_TABLE, 422, "PARTY_TOO_LARGE"))
                .spec(errorNaming("partySize", RESERVE_TABLE, 422));

        assertThat(reservationsFor(table.id()), empty());
    }

    @Test
    @DisplayName("V9: An unknown table is not found")
    @Tag("negative")
    void unknownTable() {
        reserve(UNKNOWN_ID, Bookings.newKey(), VALID)
        .then().spec(notFound(RESERVE_TABLE));
    }

    static List<InvalidCase> invalidBookings() {
        return TestDataReader.invalidCases("invalid-reservations.json", "reserveTable");
    }

    static List<Arguments> invalidKeys() {
        return List.of(
                Arguments.of("256 characters", "k".repeat(256)),
                Arguments.of("a space", "two words"),
                Arguments.of("a slash", "a/b"));
    }
}
