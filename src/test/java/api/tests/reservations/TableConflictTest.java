package api.tests.reservations;

import api.base.BaseTest;
import api.models.Reservation;
import api.models.ReservationRequest;
import api.models.ReserveTableRequest;
import api.specs.Operation;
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
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.CREATE_RESERVATION;
import static api.specs.Operation.RESERVE_TABLE;
import static api.specs.Operation.UPDATE_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.RequestSpecs.apiWithKey;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.refusal;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Guarantee: a taken table is refused")
@DisplayName("A table already taken is refused")
@Tag("reservations")
@Tag("conflict")
class TableConflictTest extends BaseTest {

    private static final ReserveTableRequest BOOKING = Bookings.standard();
    private static final String TABLE_TAKEN = "TABLE_TAKEN";

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("C1: A second diner cannot have a table that is already taken")
    @Description("Two parties once arrived for the same table at the same time, and one was turned away at the "
            + "door. The second request must be refused, and the first reservation must stand.")
    void takenTableIsRefused() {
        Long tableId = addTable().id();
        Reservation first = book(tableId, BOOKING);

        given().spec(apiWithKey(Bookings.newKey())).body(Bookings.anotherDiner())
        .when().post(RESERVE_TABLE.path(), tableId)
        .then().spec(refusal(RESERVE_TABLE, 409, TABLE_TAKEN));

        assertThat("reservations for the table", reservationsFor(tableId), contains(first.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("C2: Of several diners asking at once, one gets the table")
    void simultaneousDinersGetOneReservation() throws Exception {
        Long tableId = addTable().id();

        for (int round = 0; round < Together.ROUNDS; round++) {
            ReserveTableRequest booking = BOOKING.withDate(BOOKING.date().plusDays(round));

            List<Response> responses = Together.runCopies(
                    "Reserving one table", 5, () -> reserve(tableId, Bookings.newKey(), booking));

            assertOneBookedAndTheRestRefused(responses, RESERVE_TABLE);
        }

        assertEquals(Together.ROUNDS, reservationsFor(tableId).size());
    }

    @ParameterizedTest(name = "{0} minutes from the first")
    @ValueSource(ints = {-119, -60, -1, 1, 60, 119})
    @DisplayName("C3: Refuses an overlapping seating that starts")
    void overlappingSeatingIsRefused(int minutes) {
        Long tableId = addTable().id();
        Reservation first = book(tableId, BOOKING);

        reserve(tableId, Bookings.newKey(), BOOKING.startingAt(BOOKING.start().plusMinutes(minutes)))
        .then().spec(refusal(RESERVE_TABLE, 409, TABLE_TAKEN));

        assertThat(reservationsFor(tableId), contains(first.id()));
    }

    @ParameterizedTest(name = "{0} minutes from the first")
    @ValueSource(ints = {-120, 120})
    @DisplayName("C4: Accepts a back-to-back seating that starts")
    void backToBackSeatingIsAccepted(int minutes) {
        Long tableId = addTable().id();
        book(tableId, BOOKING);

        reserve(tableId, Bookings.newKey(), BOOKING.startingAt(BOOKING.start().plusMinutes(minutes)))
        .then().spec(documented(RESERVE_TABLE, 201));
    }

    @Test
    @DisplayName("C5: A late seating still holds the table after midnight")
    void seatingAcrossMidnightHoldsTheTable() {
        Long tableId = addTable().id();
        LocalDateTime late = BOOKING.date().atTime(23, 0);
        book(tableId, BOOKING.startingAt(late));

        reserve(tableId, Bookings.newKey(), BOOKING.startingAt(late.plusMinutes(90)))
        .then().spec(refusal(RESERVE_TABLE, 409, TABLE_TAKEN));
        reserve(tableId, Bookings.newKey(), BOOKING.startingAt(late.plusHours(2)))
        .then().spec(documented(RESERVE_TABLE, 201));
    }

    @Test
    @DisplayName("C6: The older route cannot book a taken table either")
    void olderCreateIsRefused() {
        Long tableId = addTable().id();
        Reservation first = book(tableId, BOOKING);

        given().spec(api()).body(Bookings.anotherDiner().forTable(tableId))
        .when().post(CREATE_RESERVATION.path())
        .then().spec(refusal(CREATE_RESERVATION, 409, TABLE_TAKEN));

        assertThat(reservationsFor(tableId), contains(first.id()));
    }

    @Test
    @DisplayName("C7: A reservation cannot be moved onto a taken table")
    void moveOntoTakenTableIsRefused() {
        Long takenTable = addTable().id();
        Reservation first = book(takenTable, BOOKING);
        Reservation moving = book(addTable().id(), Bookings.anotherDiner());

        given().spec(api()).body(Bookings.anotherDiner().forTable(takenTable))
        .when().put(UPDATE_RESERVATION.path(), moving.id())
        .then().spec(refusal(UPDATE_RESERVATION, 409, TABLE_TAKEN));

        assertThat(reservationsFor(takenTable), contains(first.id()));
        assertThat(reservationsFor(moving.tableId()), contains(moving.id()));
    }

    @Test
    @DisplayName("C8: Cancelling frees the table for someone else")
    void cancellingFreesTheTable() {
        Long tableId = addTable().id();
        Reservation first = book(tableId, BOOKING);
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), first.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        reserve(tableId, Bookings.newKey(), Bookings.anotherDiner())
        .then().spec(documented(RESERVE_TABLE, 201));
    }

    @Test
    @DisplayName("C9: Two tables can be booked for the same time")
    void otherTableIsUnaffected() {
        book(addTable().id(), BOOKING);

        reserve(addTable().id(), Bookings.newKey(), Bookings.anotherDiner())
        .then().spec(documented(RESERVE_TABLE, 201));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("C10: The same request sent twice to the older route makes one reservation")
    @Tag("retry-safety")
    void repeatedOlderCreateIsRefused() {
        Long tableId = addTable().id();
        ReservationRequest request = BOOKING.forTable(tableId);
        Reservation first =
                create(request)
                .then().spec(documented(CREATE_RESERVATION, 201)).extract().as(Reservation.class);

        create(request)
        .then().spec(refusal(CREATE_RESERVATION, 409, TABLE_TAKEN));

        assertThat(reservationsFor(tableId), contains(first.id()));
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("C11: Of several older requests at once, one gets the table")
    void simultaneousOlderCreatesMakeOneReservation() throws Exception {
        Long tableId = addTable().id();

        for (int round = 0; round < Together.ROUNDS; round++) {
            ReserveTableRequest booking = BOOKING.withDate(BOOKING.date().plusDays(round));

            List<Response> responses = Together.runCopies(
                    "Reserving one table through the older route", 5, () -> create(booking.forTable(tableId)));

            assertOneBookedAndTheRestRefused(responses, CREATE_RESERVATION);
        }

        assertEquals(Together.ROUNDS, reservationsFor(tableId).size());
    }

    @Test
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("C12: Of two reservations moved to one table at once, one gets it")
    void simultaneousMovesFillTheTableOnce() throws Exception {
        Long wantedTable = addTable().id();
        Long firstTable = addTable().id();
        Long secondTable = addTable().id();
        List<Long> moved = new ArrayList<>();
        List<Long> refused = new ArrayList<>();

        for (int round = 0; round < Together.ROUNDS; round++) {
            ReserveTableRequest booking = BOOKING.withDate(BOOKING.date().plusDays(round));
            Long first = book(firstTable, booking).id();
            Long second = book(secondTable, booking).id();

            List<Response> responses = Together.run("Moving two reservations to one table", List.of(
                    () -> move(first, booking.forTable(wantedTable)),
                    () -> move(second, booking.forTable(wantedTable))));

            int winner = responses.getFirst().statusCode() == 200 ? 0 : 1;
            responses.get(winner).then().spec(documented(UPDATE_RESERVATION, 200));
            responses.get(1 - winner).then().spec(refusal(UPDATE_RESERVATION, 409, TABLE_TAKEN));
            moved.add(winner == 0 ? first : second);
            refused.add(winner == 0 ? second : first);
        }

        List<Long> stayed = new ArrayList<>(reservationsFor(firstTable));
        stayed.addAll(reservationsFor(secondTable));
        assertThat(reservationsFor(wantedTable), containsInAnyOrder(moved.toArray()));
        assertThat(stayed, containsInAnyOrder(refused.toArray()));
    }

    private static void assertOneBookedAndTheRestRefused(List<Response> responses, Operation operation) {
        List<Response> refused = responses.stream().filter(response -> response.statusCode() != 201).toList();
        assertEquals(responses.size() - 1, refused.size(), "requests refused");
        refused.forEach(response -> response.then().spec(refusal(operation, 409, TABLE_TAKEN)));
    }

    private static Response create(ReservationRequest request) {
        return given().spec(api()).body(request)
                .when().post(CREATE_RESERVATION.path());
    }

    private static Response move(Long id, ReservationRequest change) {
        return given().spec(api()).body(change)
                .when().put(UPDATE_RESERVATION.path(), id);
    }
}
