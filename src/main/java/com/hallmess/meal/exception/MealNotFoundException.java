package com.hallmess.meal.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class MealNotFoundException extends ResponseStatusException {

    public MealNotFoundException(Long id) {
        super(HttpStatus.NOT_FOUND, "Meal not found: " + id);
    }
}