package api.base;

import api.models.Reservation;
import api.models.ReserveTableRequest;
import api.models.Table;
import api.models.TableRequest;
import api.specs.RequestSpecs;
import api.utils.Bookings;
import api.utils.TestDataReader;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

import static api.specs.Operation.CANCEL_RESERVATION;
import static api.specs.Operation.CREATE_TABLE;
import static api.specs.Operation.DELETE_TABLE;
import static api.specs.Operation.LIST_RESERVATIONS;
import static api.specs.Operation.RESERVE_TABLE;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.oneOf;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Gives each test tables of its own and removes them afterwards, with their reservations. No test can then
 * affect another, whatever order they run in.
 */
public abstract class BaseTest {

    private final ConcurrentLinkedDeque<Long> ownTables = new ConcurrentLinkedDeque<>();

    /** Adds the standard four-seat table for this test. */
    protected Table addTable() { return addTable(4); }

    protected Table addTable(int seats) {
        TableRequest request = TestDataReader.read("tables.json", "standard", TableRequest.class).withSeats(seats);
        Table table = given().spec(RequestSpecs.api()).body(request)
                .when().post(CREATE_TABLE.path())
                .then().statusCode(201).extract().as(Table.class);
        removeAfterwards(table.id());
        return table;
    }

    /** For a table that the test added itself. */
    protected void removeAfterwards(Long tableId) { ownTables.add(tableId); }

    /** Sends a booking through the route that recognises retries. The caller checks the response. */
    protected Response reserve(Long tableId, String idempotencyKey, ReserveTableRequest booking) {
        return given().spec(RequestSpecs.apiWithKey(idempotencyKey)).body(booking)
                .when().post(RESERVE_TABLE.path(), tableId);
    }

    /** A booking that must succeed, as the starting point for a test. */
    protected Reservation book(Long tableId, ReserveTableRequest booking) {
        return reserve(tableId, Bookings.newKey(), booking).then().statusCode(201).extract().as(Reservation.class);
    }

    /** The ids of the reservations that now stand for this table, whichever route made them. */
    protected List<Long> reservationsFor(Long tableId) {
        return given().spec(RequestSpecs.api())
                .when().get(LIST_RESERVATIONS.path())
                .then().statusCode(200).extract().jsonPath()
                .param("table", tableId).getList("findAll { it.tableId == table }.id", Long.class);
    }

    protected static void assertNoneListedTwice(List<Long> ids) {
        assertEquals(ids.stream().distinct().toList(), ids, "each id should be listed once");
    }

    @AfterEach
    void removeOwnTables() {
        for (Long tableId : ownTables) {
            reservationsFor(tableId).forEach(id -> given().spec(RequestSpecs.api())
                    .when().delete(CANCEL_RESERVATION.path(), id)
                    .then().statusCode(is(oneOf(204, 404))));
            given().spec(RequestSpecs.api())
                    .when().delete(DELETE_TABLE.path(), tableId)
                    .then().statusCode(is(oneOf(204, 404)));
        }
    }
}
