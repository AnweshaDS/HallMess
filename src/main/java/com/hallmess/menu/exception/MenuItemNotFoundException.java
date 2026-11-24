package com.hallmess.menu.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class MenuItemNotFoundException extends ResponseStatusException {

    public MenuItemNotFoundException(Long id) {
        super(HttpStatus.NOT_FOUND, "Menu item not found: " + id);
    }
}