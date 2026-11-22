package dev.hrutishaa.delegation.api;

import dev.hrutishaa.delegation.error.InvalidInputException;
import dev.hrutishaa.delegation.error.PlaybookNotFoundException;
import dev.hrutishaa.delegation.error.RunNotFoundException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public final class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return ResponseEntity.badRequest()
                .body(new ApiError("invalid_request", "Request validation failed", details));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiError("invalid_request", "Request body is not valid JSON", List.of()));
    }

    @ExceptionHandler(InvalidInputException.class)
    ResponseEntity<ApiError> input(InvalidInputException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiError("invalid_input", exception.getMessage(), exception.fields()));
    }

    @ExceptionHandler(PlaybookNotFoundException.class)
    ResponseEntity<ApiError> missingPlaybook(PlaybookNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("playbook_not_found", exception.getMessage(), List.of()));
    }

    @ExceptionHandler(RunNotFoundException.class)
    ResponseEntity<ApiError> missingRun(RunNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("run_not_found", exception.getMessage(), List.of()));
    }
}
