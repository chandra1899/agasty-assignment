package com.rag.exception;

public class RagException extends RuntimeException {
    private final String code;
    private final int httpStatus;

    public RagException(String message) {
        this(message, "INTERNAL_ERROR", 500);
    }

    public RagException(String message, String code, int httpStatus) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public RagException(String message, Throwable cause) {
        this(message, "INTERNAL_ERROR", 500, cause);
    }

    public RagException(String message, String code, int httpStatus, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() { return code; }
    public int getHttpStatus() { return httpStatus; }
}
