package ua.garage.lelviv.ai.exception;

import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
@RequiredArgsConstructor
public class AiExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(AiServiceUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleAiServiceUnavailableException(AiServiceUnavailableException ex) {
        return problemDetailFactory.create(
                HttpStatus.SERVICE_UNAVAILABLE, "AI Service Unavailable", "/ai-unavailable", ex.getMessage());
    }
}
