package com.nexuspay.destips.endpoints;

import org.springframework.http.HttpStatus;

/** A refusal answered with the spec's ErrorApiResponse. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String reasonCode;
    private final String name;

    public ApiException(HttpStatus status, String reasonCode, String name, String description) {
        super(description);
        this.status = status;
        this.reasonCode = reasonCode;
        this.name = name;
    }

    public HttpStatus status() { return status; }
    public String reasonCode() { return reasonCode; }
    public String name() { return name; }
}
