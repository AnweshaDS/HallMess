package com.hallmess.meal.dto;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;
import com.hallmess.menu.dto.MenuItemResponse;
import com.hallmess.menu.flyweight.MenuItemFlyweightFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record MealResponse(
        Long id,
        LocalDate mealDate,
        MealType type,
        BigDecimal price,
        LocalDateTime cutoffTime,
        MealStatus status,
        List<MenuItemResponse> menuItems
) {

    public static MealResponse from(Meal meal, MenuItemFlyweightFactory menuItemFlyweights) {
        List<MenuItemResponse> items = meal.getMenuItems().stream()
                .map(menuItemFlyweights::get)
                .sorted(Comparator.comparing(MenuItemResponse::name))
                .toList();
        return new MealResponse(meal.getId(), meal.getMealDate(), meal.getType(), meal.getPrice(),
                meal.getCutoffTime(), meal.getStatus(), items);
    }
}