package api.tests.reservations;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Reservation;
import api.models.ReservationRequest;
import api.utils.Bookings;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.GET_RESERVATION;
import static api.specs.Operation.UPDATE_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.errorNaming;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static api.utils.BadInput.UNREADABLE_JSON;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Older reservation routes")
@DisplayName("Change a reservation")
@Tag("reservations")
class UpdateReservationTest extends BaseTest {

    @Test
    @DisplayName("O5: A change is returned and kept")
    void changesReservation() {
        Reservation booked = book(addTable().id(), Bookings.standard());
        ReservationRequest change = Bookings.changed().forTable(booked.tableId());

        Reservation changed =
                given().spec(api()).body(change)
                .when().put(UPDATE_RESERVATION.path(), booked.id())
                .then().spec(documented(UPDATE_RESERVATION, 200)).extract().as(Reservation.class);

        assertEquals(Reservation.of(booked.id(), change), changed);
        assertEquals(changed, fetch(booked.id()));
    }

    @Test
    @DisplayName("O5: A reservation does not conflict with itself")
    void savesWithoutChanges() {
        Reservation booked = book(addTable().id(), Bookings.standard());

        given().spec(api()).body(Bookings.standard().forTable(booked.tableId()))
        .when().put(UPDATE_RESERVATION.path(), booked.id())
        .then().spec(documented(UPDATE_RESERVATION, 200));

        assertEquals(booked, fetch(booked.id()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBookings")
    @DisplayName("O6: Refuses, and changes nothing, given")
    @Tag("negative")
    void refusesInvalidChange(InvalidCase invalid) {
        Reservation booked = book(addTable().id(), Bookings.standard());

        given().spec(api()).body(TestDataReader.spoil(Bookings.changed().forTable(booked.tableId()), invalid))
        .when().put(UPDATE_RESERVATION.path(), booked.id())
        .then().spec(invalid.field() == null
                ? error(UPDATE_RESERVATION, 400)
                : errorNaming(invalid.field(), UPDATE_RESERVATION, 400));

        assertEquals(booked, fetch(booked.id()));
    }

    @Test
    @DisplayName("O6: Refuses JSON that cannot be read")
    @Tag("negative")
    void refusesUnreadableJson() {
        Reservation booked = book(addTable().id(), Bookings.standard());

        given().spec(api()).body(UNREADABLE_JSON)
        .when().put(UPDATE_RESERVATION.path(), booked.id())
        .then().spec(error(UPDATE_RESERVATION, 400));
    }

    @Test
    @DisplayName("O6: An unknown reservation is not found")
    @Tag("negative")
    void unknownReservation() {
        given().spec(api()).body(Bookings.standard().forTable(addTable().id()))
        .when().put(UPDATE_RESERVATION.path(), UNKNOWN_ID)
        .then().spec(notFound(UPDATE_RESERVATION));
    }

    @Test
    @DisplayName("O6: Cannot be moved to an unknown table")
    @Tag("negative")
    void unknownTable() {
        Reservation booked = book(addTable().id(), Bookings.standard());

        given().spec(api()).body(Bookings.standard().forTable(UNKNOWN_ID))
        .when().put(UPDATE_RESERVATION.path(), booked.id())
        .then().spec(notFound(UPDATE_RESERVATION));

        assertEquals(booked, fetch(booked.id()));
    }

    @Test
    @DisplayName("O6: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api()).body(Bookings.standard().forTable(addTable().id()))
        .when().put(UPDATE_RESERVATION.path(), UNREADABLE_ID)
        .then().spec(error(UPDATE_RESERVATION, 400));
    }

    static List<InvalidCase> invalidBookings() {
        return TestDataReader.invalidCases("invalid-reservations.json", "olderRoutes");
    }

    private static Reservation fetch(Long id) {
        return given().spec(api())
                .when().get(GET_RESERVATION.path(), id)
                .then().spec(documented(GET_RESERVATION, 200)).extract().as(Reservation.class);
    }
}
