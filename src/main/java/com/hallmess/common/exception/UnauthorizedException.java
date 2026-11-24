package com.hallmess.common.exception;

/** Maps to 401 with the given message (for example a failed login). */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
