package api.tests.tables;

import api.base.BaseTest;
import api.models.InvalidCase;
import api.models.Table;
import api.models.TableRequest;
import api.utils.TestDataReader;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static api.specs.Operation.CREATE_TABLE;
import static api.specs.Operation.GET_TABLE;
import static api.specs.RequestSpecs.api;
import static api.specs.ResponseSpecs.documented;
import static api.specs.ResponseSpecs.error;
import static api.specs.ResponseSpecs.errorNaming;
import static api.utils.BadInput.UNREADABLE_JSON;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Feature("Tables")
@DisplayName("Add a table")
@Tag("tables")
class CreateTableTest extends BaseTest {

    private static final TableRequest VALID = TestDataReader.read("tables.json", "standard", TableRequest.class);

    @Test
    @DisplayName("T1: A new table is returned with a link that leads to it")
    void addsTable() {
        Response response =
                given().spec(api()).body(VALID)
                .when().post(CREATE_TABLE.path())
                .then().spec(documented(CREATE_TABLE, 201)).extract().response();

        Table created = response.as(Table.class);
        removeAfterwards(created.id());
        assertEquals(Table.of(created.id(), VALID), created);
        assertThat(response.header("Location"), endsWith("/api/tables/" + created.id()));
        Table linked =
                given().spec(api())
                .when().get(response.header("Location"))
                .then().spec(documented(GET_TABLE, 200)).extract().as(Table.class);
        assertEquals(created, linked);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTables")
    @DisplayName("T5: Refuses a table with")
    @Tag("negative")
    void refusesInvalidTable(InvalidCase invalid) {
        given().spec(api()).body(TestDataReader.spoil(VALID, invalid))
        .when().post(CREATE_TABLE.path())
        .then().spec(invalid.field() == null
                ? error(CREATE_TABLE, 400)
                : errorNaming(invalid.field(), CREATE_TABLE, 400));
    }

    @Test
    @DisplayName("T5: Refuses JSON that cannot be read")
    @Tag("negative")
    void refusesUnreadableJson() {
        given().spec(api()).body(UNREADABLE_JSON)
        .when().post(CREATE_TABLE.path())
        .then().spec(error(CREATE_TABLE, 400));
    }

    static List<InvalidCase> invalidTables() { return TestDataReader.invalidCases("tables.json", "invalid"); }
}
