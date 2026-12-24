package api.tests.reservations;

import api.base.BaseTest;
import api.models.HistoryEntry;
import api.models.Reservation;
import api.utils.Bookings;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.GET_HISTORY;
import static api.specs.Operation.RESERVE_TABLE;
import static api.specs.Operation.UPDATE_RESERVATION;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.errorNaming;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Reservation history")
@DisplayName("Look up the history of a reservation")
@Tag("reservations")
@Tag("history")
class ReservationHistoryTest extends BaseTest {

    @Test
    @DisplayName("H1: Creating, changing and cancelling are listed in order with their values")
    void recordsEveryChange() {
        Reservation booked = book(addTable().id(), Bookings.standard());
        Reservation changed =
                given().spec(api()).body(Bookings.changed().forTable(booked.tableId()))
                .when().put(UPDATE_RESERVATION.path(), booked.id())
                .then().spec(documented(UPDATE_RESERVATION, 200)).extract().as(Reservation.class);
        given().spec(api())
        .when().delete(CANCEL_RESERVATION.path(), booked.id())
        .then().spec(documented(CANCEL_RESERVATION, 204));

        List<HistoryEntry> history = historyOf(booked.id());

        assertThat("actions, oldest first", history.stream().map(HistoryEntry::action).toList(),
                contains("CREATED", "CHANGED", "CANCELLED"));
        assertValues(history, "CREATED", null, booked);
        assertValues(history, "CHANGED", booked, changed);
        assertValues(history, "CANCELLED", changed, null);
    }

    @Test
    @DisplayName("H2: A retry adds nothing to the history")
    @Tag("retry-safety")
    void retryAddsNoEntry() {
        Long tableId = addTable().id();
        String key = Bookings.newKey();
        Reservation booked = reserve(tableId, key, Bookings.standard())
                .then().spec(documented(RESERVE_TABLE, 201)).extract().as(Reservation.class);
        reserve(tableId, key, Bookings.standard()).then().spec(documented(RESERVE_TABLE, 201));

        List<HistoryEntry> history = historyOf(booked.id());

        assertThat(history.stream().map(HistoryEntry::action).toList(), contains("CREATED"));
    }

    @Test
    @DisplayName("H3: An unknown reservation has no history")
    @Tag("negative")
    void unknownReservation() {
        given().spec(api())
        .when().get(GET_HISTORY.path(), UNKNOWN_ID)
        .then().spec(notFound(GET_HISTORY));
    }

    @Test
    @DisplayName("H3: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api())
        .when().get(GET_HISTORY.path(), UNREADABLE_ID)
        .then().spec(errorNaming("id", GET_HISTORY, 400));
    }

    private static void assertValues(List<HistoryEntry> history, String action, Reservation before,
                                     Reservation after) {
        HistoryEntry entry = history.stream().filter(candidate -> candidate.action().equals(action)).findFirst()
                .orElseThrow(() -> new AssertionError("No " + action + " entry in the history"));
        assertEquals(before, entry.before(), "before, in the " + action + " entry");
        assertEquals(after, entry.after(), "after, in the " + action + " entry");
    }

    private static List<HistoryEntry> historyOf(Long id) {
        return given().spec(api())
                .when().get(GET_HISTORY.path(), id)
                .then().spec(documented(GET_HISTORY, 200)).extract().jsonPath().getList("$", HistoryEntry.class);
    }
}
