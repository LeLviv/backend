package ua.garage.lelviv.ai.exception;

public class AiServiceUnavailableException extends RuntimeException {
    public AiServiceUnavailableException() {
        super("AI service is temporarily unavailable");
    }
}
