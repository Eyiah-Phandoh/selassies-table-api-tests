package api.utils;

/** Inputs that the API must refuse on any route that takes them. The ones for a single field are in testdata/. */
public final class BadInput {

    /** Well formed, but never used: the API numbers tables and reservations upwards from 1. */
    public static final long UNKNOWN_ID = 999_999_999L;

    /** Not a number, so the API cannot read it as an id. */
    public static final String UNREADABLE_ID = "abc";

    /** Cut off, so it is not valid JSON. */
    public static final String UNREADABLE_JSON = "{not json";

    private BadInput() {
    }
}
