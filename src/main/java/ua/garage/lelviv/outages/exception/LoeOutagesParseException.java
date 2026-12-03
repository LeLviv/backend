package ua.garage.lelviv.outages.exception;

public class LoeOutagesParseException extends RuntimeException {

    public LoeOutagesParseException(String message) {
        super(message);
    }

    public LoeOutagesParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
