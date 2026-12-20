package ua.garage.lelviv.userinfo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;
import ua.garage.lelviv.complaints.exception.FileStorageException;
import ua.garage.lelviv.complaints.exception.InvalidFileTypeException;

@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "ua.garage.lelviv.userinfo")
@RequiredArgsConstructor
public class UserInfoExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(InvalidFileTypeException.class)
    public ResponseEntity<ProblemDetail> handleInvalidFileType(InvalidFileTypeException ex) {
        log.warn("Rejected invalid profile photo type: {}", ex.getMessage());
        return problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "Invalid File Type",
                "/invalid-file-type",
                "Unsupported file format. Allowed formats: JPEG, PNG, WEBP");
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ProblemDetail> handleFileStorage(FileStorageException ex) {
        log.error("Failed to process profile photo in storage", ex);
        return problemDetailFactory.create(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "File Storage Error",
                "/file-storage-error",
                "Failed to process profile photo");
    }
}
