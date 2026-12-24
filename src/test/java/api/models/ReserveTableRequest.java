package api.models;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** A booking for the table named in the path. */
public record ReserveTableRequest(LocalDate date, LocalTime time, int partySize, String guestName, String phone) {

    public LocalDateTime start() { return date.atTime(time); }

    public ReserveTableRequest startingAt(LocalDateTime start) {
        return new ReserveTableRequest(start.toLocalDate(), start.toLocalTime(), partySize, guestName, phone);
    }

    public ReserveTableRequest withDate(LocalDate newDate) {
        return new ReserveTableRequest(newDate, time, partySize, guestName, phone);
    }

    public ReserveTableRequest withPartySize(int newPartySize) {
        return new ReserveTableRequest(date, time, newPartySize, guestName, phone);
    }

    public ReserveTableRequest withGuestName(String newGuestName) {
        return new ReserveTableRequest(date, time, partySize, newGuestName, phone);
    }

    public ReserveTableRequest withPhone(String newPhone) {
        return new ReserveTableRequest(date, time, partySize, guestName, newPhone);
    }

    /** The same booking in the form that the older routes take. */
    public ReservationRequest forTable(Long tableId) {
        return new ReservationRequest(tableId, date, time, partySize, guestName, phone);
    }
}
