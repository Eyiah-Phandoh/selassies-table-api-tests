package api.tests.tables;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Table;
import api.models.TableRequest;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.GET_TABLE;
import static api.specs.Operation.UPDATE_TABLE;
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

@Feature("Tables")
@DisplayName("Change a table")
@Tag("tables")
class UpdateTableTest extends BaseTest {

    private static final TableRequest CHANGED = TestDataReader.read("tables.json", "changed", TableRequest.class);

    @Test
    @DisplayName("T3: A change is returned and kept")
    void changesTable() {
        Table table = addTable();

        Table changed =
                given().spec(api()).body(CHANGED)
                .when().put(UPDATE_TABLE.path(), table.id())
                .then().spec(documented(UPDATE_TABLE, 200)).extract().as(Table.class);

        assertEquals(Table.of(table.id(), CHANGED), changed);
        assertEquals(changed, fetch(table.id()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTables")
    @DisplayName("T5: Refuses, and changes nothing, given")
    @Tag("negative")
    void refusesInvalidChange(InvalidCase invalid) {
        Table table = addTable();

        given().spec(api()).body(TestDataReader.spoil(CHANGED, invalid))
        .when().put(UPDATE_TABLE.path(), table.id())
        .then().spec(invalid.field() == null
                ? error(UPDATE_TABLE, 400)
                : errorNaming(invalid.field(), UPDATE_TABLE, 400));

        assertEquals(table, fetch(table.id()));
    }

    @Test
    @DisplayName("T5: Refuses JSON that cannot be read")
    @Tag("negative")
    void refusesUnreadableJson() {
        Table table = addTable();

        given().spec(api()).body(UNREADABLE_JSON)
        .when().put(UPDATE_TABLE.path(), table.id())
        .then().spec(error(UPDATE_TABLE, 400));
    }

    @Test
    @DisplayName("T6: An unknown table is not found")
    @Tag("negative")
    void unknownTable() {
        given().spec(api()).body(CHANGED)
        .when().put(UPDATE_TABLE.path(), UNKNOWN_ID)
        .then().spec(notFound(UPDATE_TABLE));
    }

    @Test
    @DisplayName("T7: Refuses an id that is not a number")
    @Tag("negative")
    void refusesUnreadableId() {
        given().spec(api()).body(CHANGED)
        .when().put(UPDATE_TABLE.path(), UNREADABLE_ID)
        .then().spec(error(UPDATE_TABLE, 400));
    }

    static List<InvalidCase> invalidTables() { return TestDataReader.invalidCases("tables.json", "invalid"); }

    private static Table fetch(Long id) {
        return given().spec(api())
                .when().get(GET_TABLE.path(), id)
                .then().spec(documented(GET_TABLE, 200)).extract().as(Table.class);
    }
}
