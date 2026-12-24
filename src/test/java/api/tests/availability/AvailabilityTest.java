package api.tests.availability;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Reservation;
import api.models.ReserveTableRequest;
import api.models.Table;
import api.utils.Bookings;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.FIND_AVAILABLE_TABLES;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.errorNaming;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Availability")
@DisplayName("Find a free table")
@Tag("availability")
class AvailabilityTest extends BaseTest {

    private static final ReserveTableRequest WANTED = Bookings.standard();

    @Test
    @DisplayName("A1: Free tables that fit are listed, smallest first")
    void listsFreeTables() {
        Table large = addTable(6);
        Table small = addTable(4);

        List<Table> free = search(WANTED);

        assertThat(free, hasItems(small, large));
        assertNoneListedTwice(free.stream().map(Table::id).toList());
        List<Integer> seats = free.stream().map(Table::seats).toList();
        assertEquals(seats.stream().sorted().toList(), seats);
    }

    @Test
    @DisplayName("A2: A taken table is left out until its reservation is cancelled")
    void leavesOutTakenTable() {
        Table table = addTable();
        Reservation booked = book(table.id(), WANTED);

        assertThat(search(WANTED), not(hasItem(table)));

        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));
        assertThat(search(WANTED), hasItem(table));
    }

    @Test
    @DisplayName("A3: A table too small for the party is left out")
    void leavesOutSmallTable() {
        Table table = addTable(4);

        assertThat(search(WANTED.withPartySize(4)), hasItem(table));
        assertThat(search(WANTED.withPartySize(5)), not(hasItem(table)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidSearches")
    @DisplayName("A4: Refuses a search with")
    @Tag("negative")
    void refusesInvalidSearch(InvalidCase invalid) {
        given().spec(api()).queryParams(TestDataReader.spoil(query(WANTED), invalid))
        .when().get(FIND_AVAILABLE_TABLES.path())
        .then().spec(errorNaming(invalid.field(), FIND_AVAILABLE_TABLES, 400));
    }

    @Test
    @DisplayName("A4: Refuses a date in the past")
    @Tag("negative")
    void refusesPastDate() {
        given().spec(api()).queryParams(query(WANTED.withDate(Bookings.daysFromToday(-1))))
        .when().get(FIND_AVAILABLE_TABLES.path())
        .then().spec(errorNaming("date", FIND_AVAILABLE_TABLES, 400));
    }

    static List<InvalidCase> invalidSearches() {
        return TestDataReader.invalidCases("invalid-availability.json", "search");
    }

    private static Map<String, Object> query(ReserveTableRequest wanted) {
        return Map.of("date", wanted.date().toString(), "time", wanted.time().toString(),
                "partySize", wanted.partySize());
    }

    private static List<Table> search(ReserveTableRequest wanted) {
        return given().spec(api()).queryParams(query(wanted))
                .when().get(FIND_AVAILABLE_TABLES.path())
                .then().spec(documented(FIND_AVAILABLE_TABLES, 200)).extract().jsonPath().getList("$", Table.class);
    }
}
