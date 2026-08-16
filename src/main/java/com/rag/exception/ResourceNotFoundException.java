package com.rag.exception;

public class ResourceNotFoundException extends RagException {
    public ResourceNotFoundException(String resourceType, String resourceId) {
        super(
            String.format("%s not found: %s", resourceType, resourceId),
            "RESOURCE_NOT_FOUND",
            404
        );
    }
}
