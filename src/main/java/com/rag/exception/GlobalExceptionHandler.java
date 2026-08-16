package com.rag.exception;

import com.rag.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private String getCorrelationId() {
        String correlationId = MDC.get("correlationId");
        return correlationId != null ? correlationId : "unknown";
    }

    @ExceptionHandler(RagException.class)
    public ResponseEntity<ApiResponse<Void>> handleRagException(RagException ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.warn("RagException [{}]: {} ({})", correlationId, ex.getCode(), ex.getMessage());

        ApiResponse<Void> response = ApiResponse.error(ex.getCode(), ex.getMessage(), correlationId);
        return ResponseEntity.status(ex.getHttpStatus()).body(response);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFound(ResourceNotFoundException ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.info("Resource not found [{}]: {}", correlationId, ex.getMessage());

        ApiResponse<Void> response = ApiResponse.error("RESOURCE_NOT_FOUND", ex.getMessage(), correlationId);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(ValidationException ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.warn("Validation error [{}]: {}", correlationId, ex.getMessage());

        ApiResponse<Void> response = ApiResponse.error("VALIDATION_ERROR", ex.getMessage(), correlationId);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, WebRequest request) {
        String correlationId = getCorrelationId();

        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));

        logger.warn("Method argument validation error [{}]: {}", correlationId, errors);

        ApiResponse<Void> response = ApiResponse.error("VALIDATION_ERROR", "Validation failed: " + errors, correlationId);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.warn("File upload size exceeded [{}]", correlationId);

        ApiResponse<Void> response = ApiResponse.error(
            "FILE_TOO_LARGE",
            "File size exceeds maximum allowed limit (20MB)",
            correlationId
        );
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(NoHandlerFoundException ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.warn("Resource not found [{}]: {} {}", correlationId, ex.getHttpMethod(), ex.getRequestURL());

        ApiResponse<Void> response = ApiResponse.error(
            "ENDPOINT_NOT_FOUND",
            String.format("Endpoint not found: %s %s", ex.getHttpMethod(), ex.getRequestURL()),
            correlationId
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception ex, WebRequest request) {
        String correlationId = getCorrelationId();
        logger.error("Unexpected error [{}]", correlationId, ex);

        ApiResponse<Void> response = ApiResponse.error(
            "INTERNAL_ERROR",
            "An unexpected error occurred. Please contact support with correlation ID: " + correlationId,
            correlationId
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
