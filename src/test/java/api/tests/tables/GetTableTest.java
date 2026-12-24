package api.tests.tables;

import api.base.BaseTest;
import api.models.Table;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static api.specs.Operation.GET_TABLE;
import static api.specs.Operation.LIST_TABLES;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.notFound;
import static api.utils.BadInput.UNKNOWN_ID;
import static api.utils.BadInput.UNREADABLE_ID;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Tables")
@DisplayName("Look up tables")
@Tag("tables")
class GetTableTest extends BaseTest {

    @Test
    @DisplayName("T2: A table can be fetched by its id")
    void fetchesTable() {
        Table table = addTable();

        Table fetched =
                given().spec(api())
                .when().get(GET_TABLE.path(), table.id())
                .then().spec(documented(GET_TABLE, 200)).extract().as(Table.class);

        assertEquals(table, fetched);
    }

    @Test
    @DisplayName("T8: The list contains every table")
    void listsTables() {
        Table first = addTable(2);
        Table second = addTable(6);

        List<Table> tables =
                given().spec(api())
                .when().get(LIST_TABLES.path())
                .then().spec(documented(LIST_TABLES, 200)).extract().jsonPath().getList("$", Table.class);

        assertThat(tables, hasItems(first, second));
        assertNoneListedTwice(tables.stream().map(Table::id).toList());
    }

    @Test
    @DisplayName("T6: An unknown table is not found")
    @Tag("negative")
    void unknownTable() {
        given().spec(api())
        .when().get(GET_TABLE.path(), UNKNOWN_ID)
        .then().spec(notFound(GET_TABLE));
    }

    @Test
    @DisplayName("T7: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api())
        .when().get(GET_TABLE.path(), UNREADABLE_ID)
        .then().spec(error(GET_TABLE, 400));
    }
}
