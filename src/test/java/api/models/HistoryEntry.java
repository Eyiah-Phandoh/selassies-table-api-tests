package api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/** One change to a reservation. Fields added to the API later are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HistoryEntry(String action, Instant at, Reservation before, Reservation after) {
}
