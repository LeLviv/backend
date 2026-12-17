package ua.garage.lelviv.events.exception;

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
public class EventExceptionHandler {
    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(EventNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleEventNotFoundException(EventNotFoundException ex) {
        return problemDetailFactory.create(
                HttpStatus.NOT_FOUND, "Event Not Found", "/events-unavailable", ex.getMessage());
    }

    @ExceptionHandler(BadEventRequestException.class)
    public ResponseEntity<ProblemDetail> handleBadEventRequestException(BadEventRequestException ex) {
        return problemDetailFactory.create(
                HttpStatus.BAD_REQUEST, "Bad Event Request", "/events-bad-request", ex.getMessage());
    }
}
