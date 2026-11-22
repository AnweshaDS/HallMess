package com.hallmess.token.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class SelectionNotFoundException extends RuntimeException {

    public SelectionNotFoundException(Long selectionId) {
        super("Meal selection not found: " + selectionId);
    }
}
