package api.tests.reservations;

import api.base.BaseTest;
import api.models.Reservation;
import api.utils.Bookings;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.GET_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;

@Feature("Older reservation routes")
@DisplayName("Cancel a reservation")
@Tag("reservations")
class CancelReservationTest extends BaseTest {

    @Test
    @DisplayName("O7: A cancelled reservation can no longer be fetched or listed")
    void cancelsReservation() {
        Reservation booked = book(addTable().id(), Bookings.standard());

        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        given().spec(api())
        .when().get(GET_RESERVATION.path(), booked.id())
        .then().spec(notFound(GET_RESERVATION));
        assertThat(reservationsFor(booked.tableId()), empty());
    }

    @Test
    @DisplayName("O8: A reservation cannot be cancelled twice")
    @Tag("negative")
    void refusesSecondCancellation() {
        Reservation booked = book(addTable().id(), Bookings.standard());
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(notFound(CANCEL_RESERVATION));
    }

    @Test
    @DisplayName("O8: An unknown reservation is not found")
    @Tag("negative")
    void unknownReservation() {
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), UNKNOWN_ID)
        .then().spec(notFound(CANCEL_RESERVATION));
    }

    @Test
    @DisplayName("O8: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), UNREADABLE_ID)
        .then().spec(error(CANCEL_RESERVATION, 400));
    }
}
