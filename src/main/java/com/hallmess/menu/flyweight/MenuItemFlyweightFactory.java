package com.hallmess.menu.flyweight;

import com.hallmess.menu.dto.MenuItemResponse;
import com.hallmess.menu.entity.MenuItem;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Flyweight factory. MenuItemResponse is immutable, so one instance per menu item can be shared by every
 * meal that lists it. If the item was edited since it was cached, a fresh instance replaces the old one.
 */
@Component
public class MenuItemFlyweightFactory {

    private final ConcurrentMap<Long, MenuItemResponse> pool = new ConcurrentHashMap<>();

    public MenuItemResponse get(MenuItem item) {
        return pool.compute(item.getId(),
                (id, cached) -> cached != null && sameContent(cached, item) ? cached : MenuItemResponse.from(item));
    }

    public int size() {
        return pool.size();
    }

    private static boolean sameContent(MenuItemResponse cached, MenuItem item) {
        return Objects.equals(cached.name(), item.getName())
                && Objects.equals(cached.description(), item.getDescription())
                && Objects.equals(cached.category(), item.getCategory());
    }
}
