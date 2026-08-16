package com.rag.exception;

public class ValidationException extends RagException {
    public ValidationException(String message) {
        super(message, "VALIDATION_ERROR", 400);
    }
}
