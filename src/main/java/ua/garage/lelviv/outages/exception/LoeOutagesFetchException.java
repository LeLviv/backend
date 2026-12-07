package ua.garage.lelviv.outages.exception;

public class LoeOutagesFetchException extends RuntimeException {

    public LoeOutagesFetchException(String message) {
        super(message);
    }

    public LoeOutagesFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
