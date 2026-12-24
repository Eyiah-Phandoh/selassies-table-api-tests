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

import java.util.List;

import static api.specs.Operation.CANCEL_RESERVATION;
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
        String key = Bookings.newKey();

        List<Response> responses = Together.run(5, () -> reserve(tableId, key, BOOKING));

        responses.forEach(response -> response.then().spec(documented(RESERVE_TABLE, 201)));
        assertEquals(1, responses.stream().map(response -> response.as(Reservation.class)).distinct().count());
        assertEquals(1, responses.stream().filter(response -> response.header("Idempotency-Replayed") == null).count());
        assertEquals(1, reservationsFor(tableId).size());
    }

    @Test
    @DisplayName("R3: A retry after a change returns the changed reservation")
    void retryAfterChange() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING).then().statusCode(201).extract().as(Reservation.class);
        Reservation changed =
                given().spec(api()).body(Bookings.changed().forTable(tableId))
                .when().put(UPDATE_RESERVATION.path(), booked.id())
                .then().statusCode(200).extract().as(Reservation.class);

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
        Reservation booked = reserve(tableId, key, BOOKING).then().statusCode(201).extract().as(Reservation.class);
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().statusCode(204);

        reserve(tableId, key, BOOKING)
        .then().spec(refusal(RESERVE_TABLE, 409, "BOOKING_CANCELLED"));

        assertThat(reservationsFor(tableId), empty());
    }

    @Test
    @DisplayName("R5: A key cannot be used again for a different booking")
    @Tag("negative")
    void keyReusedForDifferentBooking() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, BOOKING).then().statusCode(201).extract().as(Reservation.class);

        reserve(tableId, key, Bookings.changed())
        .then().spec(refusal(RESERVE_TABLE, 422, "KEY_REUSED"))
                .spec(errorNaming("Idempotency-Key", RESERVE_TABLE, 422));

        assertThat(reservationsFor(tableId), contains(booked.id()));
    }

    @Test
    @DisplayName("R6: A refused request can be retried with the same key once the table is free")
    void retryAfterRefusal() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation inTheWay = book(tableId, Bookings.anotherDiner());
        reserve(tableId, key, BOOKING).then().statusCode(409);
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), inTheWay.id())
        .then().statusCode(204);

        Reservation booked =
                reserve(tableId, key, BOOKING)
                .then().spec(documented(RESERVE_TABLE, 201))
                        .header("Idempotency-Replayed", nullValue()).extract().as(Reservation.class);

        assertThat(reservationsFor(tableId), contains(booked.id()));
    }
}
