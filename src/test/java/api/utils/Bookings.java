package api.utils;

import api.models.ReserveTableRequest;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** Valid bookings, dated from today because the API refuses times in the past. */
public final class Bookings {

    private static final ZoneId RESTAURANT_ZONE = ZoneId.of("Africa/Accra");

    /** Far enough ahead that no test comes near the present, where the API starts to refuse bookings. */
    private static final int BOOKING_LEAD_DAYS = 30;

    private Bookings() {
    }

    public static ReserveTableRequest standard() { return booking("standard"); }

    /** Differs from the standard booking in time, party, name and phone number. */
    public static ReserveTableRequest changed() { return booking("changed"); }

    /** Someone else who wants the same time as the standard booking. */
    public static ReserveTableRequest anotherDiner() { return booking("anotherDiner"); }

    public static LocalDate daysFromToday(int days) { return LocalDate.now(RESTAURANT_ZONE).plusDays(days); }

    public static String newKey() { return UUID.randomUUID().toString(); }

    private static ReserveTableRequest booking(String entry) {
        return TestDataReader.read("reservations.json", entry, ReserveTableRequest.class)
                .withDate(daysFromToday(BOOKING_LEAD_DAYS));
    }
}
