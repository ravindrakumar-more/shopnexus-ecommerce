package com.shopnexus.shared.error;

/** A requested resource does not exist (or is not visible to the caller). Mapped to HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, Object id) {
        super("%s '%s' was not found".formatted(resource, id));
    }
}
