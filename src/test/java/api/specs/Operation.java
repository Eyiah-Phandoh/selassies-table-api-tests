package api.specs;

/** Every operation in the contract, so that a test names the one it means. */
public enum Operation {
    LIST_TABLES("get", "/api/tables"),
    CREATE_TABLE("post", "/api/tables"),
    GET_TABLE("get", "/api/tables/{id}"),
    UPDATE_TABLE("put", "/api/tables/{id}"),
    DELETE_TABLE("delete", "/api/tables/{id}"),
    RESERVE_TABLE("post", "/api/tables/{tableId}/reservations"),
    LIST_RESERVATIONS("get", "/api/reservations"),
    CREATE_RESERVATION("post", "/api/reservations"),
    GET_RESERVATION("get", "/api/reservations/{id}"),
    UPDATE_RESERVATION("put", "/api/reservations/{id}"),
    CANCEL_RESERVATION("delete", "/api/reservations/{id}"),
    GET_HISTORY("get", "/api/reservations/{id}/history"),
    FIND_AVAILABLE_TABLES("get", "/api/availability");

    private final String method;
    private final String path;

    Operation(String method, String path) {
        this.method = method;
        this.path = path;
    }

    public String method() { return method; }

    public String path() { return path; }
}
