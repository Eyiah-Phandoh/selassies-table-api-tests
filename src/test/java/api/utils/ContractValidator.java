package api.utils;

import api.specs.Operation;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Checks a response body against the schema that {@code contract/openapi.yaml} gives for that operation and
 * status.
 *
 * <p>The contract's success schemas list their fields without marking any as required, so an empty object would
 * satisfy them. Here every listed field is required in those schemas. Fields the contract does not list are
 * allowed, so a new one breaks nothing.
 */
public final class ContractValidator {

    private static final String CONTRACT = "/contract/openapi.yaml";
    private static final ObjectNode SPEC = load();
    private static final SchemaRegistry SCHEMAS =
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    private ContractValidator() {
    }

    public static boolean hasBody(Operation operation, int status) {
        return response(operation, status).has("content");
    }

    /** Use a new matcher for each response, because it remembers the problems it found. */
    public static Matcher<String> matchesContract(Operation operation, int status) {
        Schema schema = schemaFor(operation, status);
        return new TypeSafeMatcher<>() {
            private List<String> problems = List.of();

            @Override
            protected boolean matchesSafely(String body) {
                problems = problemsIn(body, schema);
                return problems.isEmpty();
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("a body matching the contract for " + operation + " " + status);
                if (!problems.isEmpty()) {
                    description.appendText(", but found: " + String.join("; ", problems));
                }
            }
        };
    }

    private static List<String> problemsIn(String body, Schema schema) {
        return schema.validate(body, InputFormat.JSON,
                        context -> context.executionConfig(config -> config.formatAssertionsEnabled(true)))
                .stream().map(Object::toString).toList();
    }

    private static Schema schemaFor(Operation operation, int status) {
        ObjectNode document = SPEC.objectNode();
        document.set("components", SPEC.get("components"));
        document.putArray("allOf")
                .add(response(operation, status).at("/content/application~1json/schema"));
        return SCHEMAS.getSchema(document);
    }

    private static JsonNode response(Operation operation, int status) {
        JsonNode response = SPEC.path("paths").path(operation.path()).path(operation.method())
                .path("responses").path(String.valueOf(status));
        if (response.isMissingNode()) {
            throw new IllegalArgumentException("The contract has no " + status + " for " + operation);
        }
        return response.has("$ref") ? SPEC.at(response.get("$ref").asString().substring(1)) : response;
    }

    private static ObjectNode load() {
        try (InputStream in = ContractValidator.class.getResourceAsStream(CONTRACT)) {
            ObjectNode spec = (ObjectNode) new YAMLMapper().readTree(in);
            for (JsonNode schema : spec.at("/components/schemas")) {
                if (schema.has("properties") && !schema.has("required")) {
                    ArrayNode required = ((ObjectNode) schema).putArray("required");
                    schema.get("properties").propertyNames().forEach(required::add);
                }
            }
            return spec;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
