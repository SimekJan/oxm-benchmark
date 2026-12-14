package cz.cuni.mff.simekjan.application.column;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Handles exceptions related to column configuration and returns appropriate HTTP responses.
 */
@RestControllerAdvice
public class ColumnConfigurationExceptionHandler {
    @ExceptionHandler(ColumnConfigurationException.class)
    public ProblemDetail handle(ColumnConfigurationException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
