package api.utils;

import api.models.InvalidCase;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/** Reads request bodies from {@code testdata/}. */
public final class TestDataReader {

    private static final JsonMapper JSON = new JsonMapper();

    private TestDataReader() {
    }

    public static <T> T read(String file, String entry, Class<T> type) {
        return JSON.treeToValue(entry(file, entry), type);
    }

    public static List<InvalidCase> invalidCases(String file, String entry) {
        return JSON.convertValue(entry(file, entry), new TypeReference<>() { });
    }

    /** The valid request as a JSON body, changed in the one way that the case describes. */
    public static Map<String, Object> spoil(Object validRequest, InvalidCase invalid) {
        Map<String, Object> body = JSON.convertValue(validRequest, new TypeReference<>() { });
        invalid.remove().forEach(body::remove);
        body.putAll(invalid.set());
        return body;
    }

    private static JsonNode entry(String file, String entry) {
        String path = "/testdata/" + file;
        try (InputStream in = TestDataReader.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalArgumentException("No such file: " + path);
            }
            JsonNode found = JSON.readTree(in).get(entry);
            if (found == null) {
                throw new IllegalArgumentException("No entry '" + entry + "' in " + path);
            }
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
