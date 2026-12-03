package ua.garage.lelviv.outages.exception;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;

@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
@RequiredArgsConstructor
public class LoeOutagesExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(LoeOutagesFetchException.class)
    public ProblemDetail handleFetchException(LoeOutagesFetchException ex) {
        log.error("LOE outages fetch error: {}", ex.getMessage(), ex);
        return problemDetailFactory.create(
                HttpStatus.BAD_GATEWAY, "LOE Outages Fetch Failed", "/loe-outages-fetch-failed", ex.getMessage());
    }

    @ExceptionHandler(LoeOutagesParseException.class)
    public ProblemDetail handleParseException(LoeOutagesParseException ex) {
        log.error("LOE outages parse error: {}", ex.getMessage(), ex);
        return problemDetailFactory.create(
                HttpStatus.BAD_GATEWAY, "LOE Outages Parse Failed", "/loe-outages-parse-failed", ex.getMessage());
    }

    @ExceptionHandler(OutageGroupNotFoundException.class)
    public ProblemDetail handleGroupNotFound(OutageGroupNotFoundException ex) {
        log.warn("LOE outage group not found: {}", ex.getMessage());
        return problemDetailFactory.create(
                HttpStatus.NOT_FOUND, "Outage Group Not Found", "/outage-group-not-found", ex.getMessage());
    }
}
