package api.specs;

import api.utils.ContractValidator;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.ResponseSpecification;

import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

public final class ResponseSpecs {

    private ResponseSpecs() {
    }

    /** The status, content type and body shape that the contract gives for this operation. */
    public static ResponseSpecification documented(Operation operation, int status) {
        ResponseSpecBuilder spec = new ResponseSpecBuilder().expectStatusCode(status);
        if (ContractValidator.hasBody(operation, status)) {
            spec.expectContentType(ContentType.JSON).expectBody(ContractValidator.matchesContract(operation, status));
        } else {
            spec.expectBody(emptyString());
        }
        return spec.build();
    }

    /** A documented error whose body repeats the status. */
    public static ResponseSpecification error(Operation operation, int status) {
        return new ResponseSpecBuilder().addResponseSpecification(documented(operation, status))
                .expectBody("status", equalTo(status))
                .expectBody("error", equalTo(reasonFor(status)))
                .build();
    }

    /** A {@code 400} or {@code 422} that names the input at fault. */
    public static ResponseSpecification errorNaming(String field, Operation operation, int status) {
        return new ResponseSpecBuilder().addResponseSpecification(error(operation, status))
                .expectBody("fields", hasKey(field))
                .build();
    }

    /** The {@code 404} for an unknown id, which has no input to name. */
    public static ResponseSpecification notFound(Operation operation) {
        return new ResponseSpecBuilder().addResponseSpecification(error(operation, 404))
                .expectBody("fields", anEmptyMap())
                .build();
    }

    /** A {@code 409} or {@code 422} with the code that clients act on. */
    public static ResponseSpecification refusal(Operation operation, int status, String code) {
        return new ResponseSpecBuilder().addResponseSpecification(error(operation, status))
                .expectBody("code", equalTo(code))
                .build();
    }

    private static String reasonFor(int status) {
        return switch (status) {
            case 400 -> "Bad Request";
            case 404 -> "Not Found";
            case 409 -> "Conflict";
            case 422 -> "Unprocessable Content";
            default -> throw new IllegalArgumentException("Not an error in the contract: " + status);
        };
    }
}
