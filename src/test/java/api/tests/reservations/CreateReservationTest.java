package api.tests.reservations;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Reservation;
import api.models.ReservationRequest;
import api.models.Table;
import api.utils.Bookings;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.CREATE_RESERVATION;
import static api.specs.Operation.GET_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.errorNaming;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_JSON;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Older reservation routes")
@DisplayName("Make a reservation through the older route")
@Tag("reservations")
class CreateReservationTest extends BaseTest {

    @Test
    @DisplayName("O1: A new reservation is returned with a link that leads to it")
    void createsReservation() {
        ReservationRequest request = Bookings.standard().forTable(addTable().id());

        Response response =
                given().spec(api()).body(request)
                .when().post(CREATE_RESERVATION.path())
                .then().spec(documented(CREATE_RESERVATION, 201)).extract().response();

        Reservation created = response.as(Reservation.class);
        assertEquals(Reservation.of(created.id(), request), created);
        assertThat(response.header("Location"), endsWith("/api/reservations/" + created.id()));
        Reservation linked =
                given().spec(api())
                .when().get(response.header("Location"))
                .then().spec(documented(GET_RESERVATION, 200)).extract().as(Reservation.class);
        assertEquals(created, linked);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBookings")
    @DisplayName("O2: Refuses, and books nothing, given")
    @Tag("negative")
    void refusesInvalidBooking(InvalidCase invalid) {
        Table table = addTable();

        given().spec(api()).body(TestDataReader.spoil(Bookings.standard().forTable(table.id()), invalid))
        .when().post(CREATE_RESERVATION.path())
        .then().spec(invalid.field() == null
                ? error(CREATE_RESERVATION, 400)
                : errorNaming(invalid.field(), CREATE_RESERVATION, 400));

        assertThat(reservationsFor(table.id()), empty());
    }

    @Test
    @DisplayName("O2: Refuses JSON that cannot be read")
    @Tag("negative")
    void refusesUnreadableJson() {
        given().spec(api()).body(UNREADABLE_JSON)
        .when().post(CREATE_RESERVATION.path())
        .then().spec(error(CREATE_RESERVATION, 400));
    }

    @Test
    @DisplayName("O2: An unknown table is not found")
    @Tag("negative")
    void unknownTable() {
        given().spec(api()).body(Bookings.standard().forTable(UNKNOWN_ID))
        .when().post(CREATE_RESERVATION.path())
        .then().spec(notFound(CREATE_RESERVATION));
    }

    static List<InvalidCase> invalidBookings() {
        return TestDataReader.invalidCases("invalid-reservations.json", "olderRoutes");
    }
}
