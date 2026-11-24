package com.hallmess.common.exception;

/** Maps to 409: duplicate data, state conflicts, passed cutoffs, already-used tokens. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
