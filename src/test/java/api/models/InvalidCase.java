package api.models;

import java.util.List;
import java.util.Map;

/**
 * A way to spoil a valid request body, read from a JSON file.
 *
 * @param name   what is wrong, shown in the report
 * @param field  the field the error must name, or null if the contract does not say that it is named
 * @param remove fields to leave out
 * @param set    fields to replace
 */
public record InvalidCase(String name, String field, List<String> remove, Map<String, Object> set) {

    public InvalidCase {
        remove = remove == null ? List.of() : remove;
        set = set == null ? Map.of() : set;
    }

    @Override
    public String toString() { return name; }
}
