package ua.garage.lelviv.bus_routes.exception;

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
public class VehicleExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(VehicleProviderException.class)
    public ResponseEntity<ProblemDetail> handleVehicleProviderException(VehicleProviderException ex) {
        return problemDetailFactory.create(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Vehicle Service Unavailable",
                "/vehicle-unavailable",
                "Сервіс транспорту тимчасово недоступний");
    }

    @ExceptionHandler(VehicleNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleVehicleNotFoundException(VehicleNotFoundException ex) {
        return problemDetailFactory.create(
                HttpStatus.NOT_FOUND, "Vehicle Not Found", "/vehicle-not-found", ex.getMessage());
    }

    @ExceptionHandler(RouteNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleRouteNotFoundException(RouteNotFoundException ex) {
        return problemDetailFactory.create(
                HttpStatus.NOT_FOUND, "Route Not Found", "/route-not-found", ex.getMessage());
    }

    @ExceptionHandler(StopNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleStopNotFoundException(StopNotFoundException ex) {
        return problemDetailFactory.create(HttpStatus.NOT_FOUND, "Stop Not Found", "/stop-not-found", ex.getMessage());
    }
}
