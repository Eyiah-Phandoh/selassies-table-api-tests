package api.tests.contract;

import api.specs.Operation;
import api.utils.ContractValidator;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static api.specs.Operation.CREATE_RESERVATION;
import static api.specs.Operation.GET_RESERVATION;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The other tests trust the contract check, so it has to be shown to fail when it should. */
@Feature("Contract check")
@DisplayName("The contract check itself")
@Tag("contract")
class ContractValidatorTest {

    private static final String RESERVATION = """
            {"id":1,"tableId":2,"date":"2030-01-15","time":"19:30:00","partySize":3,
             "guestName":"Yaa Boateng","phone":"0209988776"}""";
    private static final String CONFLICT = """
            {"timestamp":"2030-01-15T10:00:00Z","status":409,"error":"Conflict","code":"TABLE_TAKEN",
             "message":"Taken","fields":{}}""";

    @Test
    @DisplayName("Accepts a body that follows the contract")
    void acceptsDocumentedBody() {
        assertThat(RESERVATION, ContractValidator.matchesContract(GET_RESERVATION, 200));
        assertThat(CONFLICT, ContractValidator.matchesContract(CREATE_RESERVATION, 409));
    }

    @Test
    @DisplayName("Accepts a field added later, such as one for the waitlist")
    void acceptsNewField() {
        String withNewField = RESERVATION.replace("{\"id\"", "{\"waitlistPosition\":4,\"id\"");

        assertThat(withNewField, ContractValidator.matchesContract(GET_RESERVATION, 200));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            a missing field         | "partySize":3,           | ''
            a renamed field         | "guestName"              | "name"
            a number sent as text   | "partySize":3            | "partySize":"3"
            a date in another form  | 2030-01-15               | 15/01/2030
            """)
    @DisplayName("Rejects a reservation with")
    void rejectsBrokenReservation(String problem, String original, String replacement) {
        assertRejected(RESERVATION.replace(original, replacement), GET_RESERVATION, 200);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            no message              | "message":"Taken",       | ''
            a code nobody defined   | TABLE_TAKEN              | TABLE_BUSY
            """)
    @DisplayName("Rejects an error with")
    void rejectsBrokenError(String problem, String original, String replacement) {
        assertRejected(CONFLICT.replace(original, replacement), CREATE_RESERVATION, 409);
    }

    @Test
    @DisplayName("Rejects an empty object")
    void rejectsEmptyObject() { assertRejected("{}", GET_RESERVATION, 200); }

    @Test
    @DisplayName("Refuses to check a status the contract does not list")
    void refusesUndocumentedStatus() {
        assertThrows(IllegalArgumentException.class, () -> ContractValidator.matchesContract(GET_RESERVATION, 409));
    }

    private static void assertRejected(String body, Operation operation, int status) {
        assertThat(body, not(ContractValidator.matchesContract(operation, status)));
    }
}
