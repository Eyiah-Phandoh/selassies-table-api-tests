package api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;
import java.time.LocalTime;

/** A reservation as the API returns it. Fields added to the API later are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Reservation(Long id, Long tableId, LocalDate date, LocalTime time, int partySize, String guestName,
                          String phone) {

    public static Reservation of(Long id, ReservationRequest request) {
        return new Reservation(id, request.tableId(), request.date(), request.time(), request.partySize(),
                request.guestName(), request.phone());
    }
}
