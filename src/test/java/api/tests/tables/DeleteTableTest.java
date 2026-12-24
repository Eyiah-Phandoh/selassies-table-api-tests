package api.tests.tables;

import api.base.BaseTest;
import api.models.Table;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static api.specs.Operation.DELETE_TABLE;
import static api.specs.Operation.GET_TABLE;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static io.restassured.RestAssured.given;

@Feature("Tables")
@DisplayName("Remove a table")
@Tag("tables")
class DeleteTableTest extends BaseTest {

    @Test
    @DisplayName("T4: A removed table can no longer be fetched")
    void removesTable() {
        Table table = addTable();

        given().spec(api())
        .when().delete(DELETE_TABLE.path(), table.id())
        .then().spec(documented(DELETE_TABLE, 204));

        given().spec(api())
        .when().get(GET_TABLE.path(), table.id())
        .then().spec(notFound(GET_TABLE));
    }

    @Test
    @DisplayName("T6: An unknown table is not found")
    @Tag("negative")
    void unknownTable() {
        given().spec(api())
        .when().delete(DELETE_TABLE.path(), UNKNOWN_ID)
        .then().spec(notFound(DELETE_TABLE));
    }

    @Test
    @DisplayName("T7: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api())
        .when().delete(DELETE_TABLE.path(), UNREADABLE_ID)
        .then().spec(error(DELETE_TABLE, 400));
    }
}
