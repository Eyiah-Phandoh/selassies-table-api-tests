package api.tests.reservations;

import api.base.BaseTest;
import api.models.Reservation;
import api.models.ReserveTableRequest;
import api.utils.Bookings;
import api.utils.Together;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.GET_RESERVATION;
import static api.specs.Operation.RESERVE_TABLE;
import static api.specs.Operation.UPDATE_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.RequestSpecs.apiWithKey;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.errorNaming;
import static api.specs.ResponseSpecs.refusal;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Guarantee: a retry never books twice")
@DisplayName("A repeated request creates nothing new")
@Tag("reservations")
@Tag("retry-safety")
class RetrySafetyTest extends BaseTest {

    private static final ReserveTableRequest BOOKING = Bookings.standard();

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("R1: The same request sent twice makes one reservation")
    @Description("The booking app sends a request again when the first reply is lost. The diner must get their "
            + "reservation back, and the restaurant must not end up with two.")
    void repeatedRequestCreatesNoSecondReservation() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();

        Response first =
                given().spec(apiWithKey(key)).body(BOOKING)
                .when().post(RESERVE_TABLE.path(), tableId)
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", nullValue()).extract().response();
        Response retry =
                given().spec(apiWithKey(key)).body(BOOKING)
                .when().post(RESERVE_TABLE.path(), tableId)
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", "true").extract().response();

        Reservation booked = first.as(Reservation.class);
        assertEquals(booked, retry.as(Reservation.class));
        assertEquals(first.header("Location"), retry.header("Location"));
        assertThat("reservations for the table", reservationsFor(tableId), contains(booked.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("R2: The same request sent several times at once makes one reservation")
    void simultaneousRequestsCreateOneReservation() throws Exception {
        Long tableId = addTable().id();

        for (int round = 0; round < Together.ROUNDS; round++) {
            String key = Bookings.newKey();
            ReserveTableRequest booking = BOOKING.withDate(BOOKING.date().plusDays(round));

            List<Response> responses = Together.runCopies(
                    "Sending one booking with one key", 5, () -> reserve(tableId, key, booking));

            responses.forEach(response -> response.then().spec(documented(RESERVE_TABLE, 201)));
            assertEquals(1, responses.stream().map(response -> response.as(Reservation.class)).distinct().count());
            assertEquals(1, responses.stream()
                    .filter(response -> response.header("Idempotency-Replayed") == null).count());
        }

        assertEquals(Together.ROUNDS, reservationsFor(tableId).size());
    }

    @Test
    @DisplayName("R3: A retry after a change returns the changed reservation")
    void retryAfterChange() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201)).extract().as(Reservation.class);
        Reservation changed =
                given().spec(api()).body(Bookings.changed().forTable(tableId))
                .when().put(UPDATE_RESERVATION.path(), booked.id())
                .then().spec(documented(UPDATE_RESERVATION, 200)).extract().as(Reservation.class);

        Reservation retried =
                reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", "true").extract().as(Reservation.class);

        assertEquals(changed, retried);
        assertThat(reservationsFor(tableId), contains(booked.id()));
    }

    @Test
    @DisplayName("R4: A retry after a cancellation books nothing")
    @Tag("negative")
    void retryAfterCancellation() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201)).extract().as(Reservation.class);
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        reserve(tableId, key, BOOKING)
        .then().spec(refusal(RESERVE_TABLE, 409, "BOOKING_CANCELLED"));

        assertThat(reservationsFor(tableId), empty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bookingsWithOneChange")
    @DisplayName("R5: A key cannot be used again with a different")
    @Tag("negative")
    void keyReusedWithOneChange(String changedField, ReserveTableRequest changed) {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201)).extract().as(Reservation.class);

        reserve(tableId, key, changed)
        .then().spec(refusal(RESERVE_TABLE, 422, "KEY_REUSED"))
                .spec(errorNaming("Idempotency-Key", RESERVE_TABLE, 422));

        assertThat(reservationsFor(tableId), contains(booked.id()));
        assertEquals(booked, fetch(booked.id()));
    }

    @Test
    @DisplayName("R5: A key cannot be used again for a different table")
    @Tag("negative")
    void keyReusedForDifferentTable() {
        Long tableId = addTable().id();
        Long otherTableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201)).extract().as(Reservation.class);

        reserve(otherTableId, key, BOOKING)
        .then().spec(refusal(RESERVE_TABLE, 422, "KEY_REUSED"))
                .spec(errorNaming("Idempotency-Key", RESERVE_TABLE, 422));

        assertThat(reservationsFor(otherTableId), empty());
        assertThat(reservationsFor(tableId), contains(booked.id()));
        assertEquals(booked, fetch(booked.id()));
    }

    @Test
    @DisplayName("R6: A refused request can be retried with the same key once the table is free")
    void retryAfterRefusal() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation inTheWay = book(tableId, Bookings.anotherDiner());
        reserve(tableId, key, BOOKING).then().spec(refusal(RESERVE_TABLE, 409, "TABLE_TAKEN"));
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), inTheWay.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        Reservation booked =
                reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", nullValue()).extract().as(Reservation.class);

        assertThat(reservationsFor(tableId), contains(booked.id()));
    }

    /** Each differs from the first booking in one way only, so an API that ignores that field is caught. */
    static List<Arguments> bookingsWithOneChange() {
        return List.of(
                Arguments.of("date", BOOKING.withDate(BOOKING.date().plusDays(1))),
                Arguments.of("time", BOOKING.startingAt(BOOKING.start().plusHours(3))),
                Arguments.of("party size", BOOKING.withPartySize(BOOKING.partySize() - 1)),
                Arguments.of("guest name", BOOKING.withGuestName(Bookings.anotherDiner().guestName())),
                Arguments.of("phone number", BOOKING.withPhone(Bookings.anotherDiner().phone())));
    }

    private static Reservation fetch(Long id) {
        return given().spec(api())
                .when().get(GET_RESERVATION.path(), id)
                .then().spec(documented(GET_RESERVATION, 200)).extract().as(Reservation.class);
    }
}
