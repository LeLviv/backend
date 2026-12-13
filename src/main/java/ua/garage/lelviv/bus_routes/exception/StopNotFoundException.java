package ua.garage.lelviv.bus_routes.exception;

public class StopNotFoundException extends RuntimeException {
    public StopNotFoundException(String message) {
        super(message);
    }
}
