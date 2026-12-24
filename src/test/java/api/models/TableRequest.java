package api.models;

public record TableRequest(String label, int seats, String area) {

    public TableRequest withSeats(int newSeats) { return new TableRequest(label, newSeats, area); }
}
