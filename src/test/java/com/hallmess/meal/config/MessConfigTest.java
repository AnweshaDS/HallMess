package com.hallmess.meal.config;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessConfigTest {

    @Test
    void getInstance_alwaysReturnsTheSameObject() {
        assertSame(MessConfig.getInstance(), MessConfig.getInstance());
    }

    @Test
    void constructor_isPrivate_soNobodyElseCanCreateAnInstance() {
        Constructor<?>[] constructors = MessConfig.class.getDeclaredConstructors();

        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
    }

    @Test
    void maxMealOffDays_isSixty() {
        assertEquals(60, MessConfig.getInstance().maxMealOffDays());
    }
}
