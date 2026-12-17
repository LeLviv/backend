package ua.garage.lelviv.authorization.exception;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
@RequiredArgsConstructor
public class AuthenticationExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(UserAlreadyExistException.class)
    public ResponseEntity<ProblemDetail> handleUserAlreadyExists(UserAlreadyExistException ex) {
        return problemDetailFactory.create(
                HttpStatus.CONFLICT, "User Already Exists", "/user-already-exists", ex.getMessage());
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ProblemDetail> handleTokenExpired(ExpiredJwtException ex) {
        return problemDetailFactory.create(
                HttpStatus.UNAUTHORIZED, "Token Expired", "/token-expired", "Your access token has expired");
    }

    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ProblemDetail> handleJwtException(JwtException ex) {
        return problemDetailFactory.create(
                HttpStatus.UNAUTHORIZED, "Invalid Token", "/invalid-token", "Your access token is invalid");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleUnauthorized(AuthenticationException ex) {
        return problemDetailFactory.create(HttpStatus.UNAUTHORIZED, "Unauthorized", "/unauthorized", ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        return problemDetailFactory.create(HttpStatus.FORBIDDEN, "Forbidden", "/forbidden", ex.getMessage());
    }
}
