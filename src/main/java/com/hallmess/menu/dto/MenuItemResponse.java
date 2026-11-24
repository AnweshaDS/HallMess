package com.hallmess.menu.dto;

import com.hallmess.menu.entity.MenuItem;

public record MenuItemResponse(Long id, String name, String description, String category) {

    public static MenuItemResponse from(MenuItem item) {
        return new MenuItemResponse(item.getId(), item.getName(), item.getDescription(), item.getCategory());
    }
}