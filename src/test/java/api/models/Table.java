package api.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A table as the API returns it. Fields added to the API later are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Table(Long id, String label, int seats, String area) {

    public static Table of(Long id, TableRequest request) {
        return new Table(id, request.label(), request.seats(), request.area());
    }
}
