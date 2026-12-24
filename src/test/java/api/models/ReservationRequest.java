package api.models;

import java.time.LocalDate;
import java.time.LocalTime;

/** The body of the older routes, which names the table itself. */
public record ReservationRequest(Long tableId, LocalDate date, LocalTime time, int partySize, String guestName,
                                 String phone) {
}
