package api.tests.reservations;

import api.base.BaseTest;
import api.models.Reservation;
import api.utils.Bookings;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static api.specs.Operation.GET_RESERVATION;
import static api.specs.Operation.LIST_RESERVATIONS;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Older reservation routes")
@DisplayName("Look up reservations")
@Tag("reservations")
class GetReservationTest extends BaseTest {

    @Test
    @DisplayName("O3: A reservation can be fetched by its id")
    void fetchesReservation() {
        Reservation booked = book(addTable().id(), Bookings.standard());

        Reservation fetched =
                given().spec(api())
                .when().get(GET_RESERVATION.path(), booked.id())
                .then().spec(documented(GET_RESERVATION, 200)).extract().as(Reservation.class);

        assertEquals(booked, fetched);
    }

    @Test
    @DisplayName("O9: The list contains every reservation")
    void listsReservations() {
        Long tableId = addTable().id();
        Reservation first = book(tableId, Bookings.standard());
        Reservation second = book(tableId, Bookings.standard().withDate(first.date().plusDays(1)));

        List<Reservation> all =
                given().spec(api())
                .when().get(LIST_RESERVATIONS.path())
                .then().spec(documented(LIST_RESERVATIONS, 200)).extract().jsonPath().getList("$", Reservation.class);

        assertThat(all, hasItems(first, second));
        assertNoneListedTwice(all.stream().map(Reservation::id).toList());
    }

    @Test
    @DisplayName("O10: The list can be limited to one date")
    void listsReservationsForOneDate() {
        Long tableId = addTable().id();
        Reservation wanted = book(tableId, Bookings.standard());
        Reservation otherDay = book(tableId, Bookings.standard().withDate(wanted.date().plusDays(1)));

        List<Reservation> found =
                given().spec(api()).queryParam("date", wanted.date().toString())
                .when().get(LIST_RESERVATIONS.path())
                .then().spec(documented(LIST_RESERVATIONS, 200)).extract().jsonPath().getList("$", Reservation.class);

        assertThat(found, hasItem(wanted));
        assertThat(found, not(hasItem(otherDay)));
        assertNoneListedTwice(found.stream().map(Reservation::id).toList());
        assertThat(found.stream().map(Reservation::date).toList(), everyItem(equalTo(wanted.date())));
    }

    @Test
    @DisplayName("O4: An unknown reservation is not found")
    @Tag("negative")
    void unknownReservation() {
        given().spec(api())
        .when().get(GET_RESERVATION.path(), UNKNOWN_ID)
        .then().spec(notFound(GET_RESERVATION));
    }

    @Test
    @DisplayName("O4: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api())
        .when().get(GET_RESERVATION.path(), UNREADABLE_ID)
        .then().spec(error(GET_RESERVATION, 400));
    }

    @Test
    @DisplayName("O4: Refuses a date that cannot be read")
    @Tag("negative")
    void refusesUnreadableDate() {
        given().spec(api()).queryParam("date", "tomorrow")
        .when().get(LIST_RESERVATIONS.path())
        .then().spec(error(LIST_RESERVATIONS, 400));
    }
}
