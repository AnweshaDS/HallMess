package com.hallmess.token.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class InvalidSelectionStateException extends RuntimeException {

    public InvalidSelectionStateException(String message) {
        super(message);
    }
}
