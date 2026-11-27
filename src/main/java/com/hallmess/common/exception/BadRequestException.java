package com.hallmess.common.exception;

/** Maps to 400 for rule violations that bean validation cannot express. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
