package com.hallmess.menu.flyweight;

import com.hallmess.meal.dto.MealResponse;
import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.menu.dto.MenuItemResponse;
import com.hallmess.menu.entity.MenuItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class MenuItemFlyweightFactoryTest {

    private MenuItemFlyweightFactory factory;

    @BeforeEach
    void setUp() {
        factory = new MenuItemFlyweightFactory();
    }

    private MenuItem item(long id, String name) {
        MenuItem item = new MenuItem(name, "desc", "Main");
        ReflectionTestUtils.setField(item, "id", id);
        return item;
    }

    private Meal mealWith(MenuItem item, LocalDate date) {
        Meal meal = new Meal(date, MealType.LUNCH, new BigDecimal("60.00"), date.minusDays(1).atTime(20, 0));
        meal.setMenuItems(Set.of(item));
        return meal;
    }

    @Test
    void get_sameItemTwice_returnsTheSharedInstance() {
        MenuItem rice = item(1L, "Rice");

        assertSame(factory.get(rice), factory.get(rice));
        assertEquals(1, factory.size());
    }

    @Test
    void get_differentItems_returnDifferentInstances() {
        assertNotSame(factory.get(item(1L, "Rice")), factory.get(item(2L, "Dal")));
        assertEquals(2, factory.size());
    }

    @Test
    void get_afterTheItemWasEdited_returnsAFreshInstance() {
        MenuItem rice = item(1L, "Rice");
        MenuItemResponse before = factory.get(rice);

        rice.setName("Fried rice");
        MenuItemResponse after = factory.get(rice);

        assertNotSame(before, after);
        assertEquals("Fried rice", after.name());
        assertEquals(1, factory.size());
    }

    @Test
    void mealResponses_ofDifferentMeals_shareTheSameMenuItemObject() {
        MenuItem rice = item(1L, "Rice");

        MealResponse monday = MealResponse.from(mealWith(rice, LocalDate.of(2026, 12, 7)), factory);
        MealResponse tuesday = MealResponse.from(mealWith(rice, LocalDate.of(2026, 12, 8)), factory);

        assertSame(monday.menuItems().get(0), tuesday.menuItems().get(0));
    }
}