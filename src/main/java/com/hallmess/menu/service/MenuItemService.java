package com.hallmess.menu.service;

import com.hallmess.meal.repository.MealRepository;
import com.hallmess.menu.dto.MenuItemRequest;
import com.hallmess.menu.dto.MenuItemResponse;
import com.hallmess.menu.entity.MenuItem;
import com.hallmess.menu.exception.MenuItemNotFoundException;
import com.hallmess.menu.repository.MenuItemRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class MenuItemService {

    private final MenuItemRepository menuItemRepository;
    private final MealRepository mealRepository;

    public MenuItemService(MenuItemRepository menuItemRepository, MealRepository mealRepository) {
        this.menuItemRepository = menuItemRepository;
        this.mealRepository = mealRepository;
    }

    @Transactional
    public MenuItemResponse create(MenuItemRequest request) {
        String name = request.name().trim();
        if (menuItemRepository.existsByName(name)) {
            throw nameTaken(name);
        }
        MenuItem saved = menuItemRepository.save(
                new MenuItem(name, request.description(), request.category().trim()));
        return MenuItemResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> findAll() {
        return menuItemRepository.findAll(Sort.by("name")).stream()
                .map(MenuItemResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MenuItemResponse findById(Long id) {
        return MenuItemResponse.from(getEntity(id));
    }

    @Transactional
    public MenuItemResponse update(Long id, MenuItemRequest request) {
        MenuItem item = getEntity(id);
        String name = request.name().trim();
        menuItemRepository.findByName(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw nameTaken(name);
                });
        item.setName(name);
        item.setDescription(request.description());
        item.setCategory(request.category().trim());
        return MenuItemResponse.from(item);
    }

    @Transactional
    public void delete(Long id) {
        MenuItem item = getEntity(id);
        if (mealRepository.existsByMenuItemsId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Menu item is used in a meal and cannot be deleted");
        }
        menuItemRepository.delete(item);
    }

    private MenuItem getEntity(Long id) {
        return menuItemRepository.findById(id).orElseThrow(() -> new MenuItemNotFoundException(id));
    }

    private ResponseStatusException nameTaken(String name) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Menu item already exists: " + name);
    }
}