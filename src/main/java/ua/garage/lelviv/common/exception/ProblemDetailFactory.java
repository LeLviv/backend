package ua.garage.lelviv.common.exception;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

@Component
@RequiredArgsConstructor
public class ProblemDetailFactory {

    private final ExceptionProperties exceptionProperties;

    public ProblemDetail createDetail(HttpStatus httpStatus, String title, String errorPath, String detail) {
        URI errorUri = UriComponentsBuilder.fromUriString(exceptionProperties.baseErrorsUrl())
                .path(errorPath)
                .build()
                .toUri();

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(httpStatus, detail);
        problemDetail.setTitle(title);
        problemDetail.setType(errorUri);
        problemDetail.setProperty("timestamp", Instant.now());

        return problemDetail;
    }

    public ResponseEntity<ProblemDetail> create(HttpStatus httpStatus, String title, String errorPath, String detail) {
        ProblemDetail problemDetail = createDetail(httpStatus, title, errorPath, detail);
        return toResponse(problemDetail);
    }

    public ResponseEntity<ProblemDetail> toResponse(ProblemDetail problemDetail) {
        resetResponseContentType();

        return ResponseEntity.status(problemDetail.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }

    public ResponseEntity<Object> toResponse(ProblemDetail problemDetail, HttpHeaders headers) {
        resetResponseContentType();

        HttpHeaders updatedHeaders = new HttpHeaders();
        updatedHeaders.putAll(headers);
        updatedHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);

        return ResponseEntity.status(problemDetail.getStatus())
                .headers(updatedHeaders)
                .body(problemDetail);
    }

    private void resetResponseContentType() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletResponse response = attrs.getResponse();
            if (response != null && !response.isCommitted()) {
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            }
        }
    }
}
