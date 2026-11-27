package com.hallmess.meal.service;

import com.hallmess.meal.dto.MealRequest;
import com.hallmess.meal.dto.MealResponse;
import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.exception.MealNotFoundException;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.menu.entity.MenuItem;
import com.hallmess.menu.flyweight.MenuItemFlyweightFactory;
import com.hallmess.menu.repository.MenuItemRepository;
import com.hallmess.selection.repository.MealSelectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MealService {

    private final MealRepository mealRepository;
    private final MenuItemRepository menuItemRepository;
    private final MealSelectionRepository selectionRepository;
    private final MenuItemFlyweightFactory menuItemFlyweights;

    public MealService(MealRepository mealRepository,
                       MenuItemRepository menuItemRepository,
                       MealSelectionRepository selectionRepository,
                       MenuItemFlyweightFactory menuItemFlyweights) {
        this.mealRepository = mealRepository;
        this.menuItemRepository = menuItemRepository;
        this.selectionRepository = selectionRepository;
        this.menuItemFlyweights = menuItemFlyweights;
    }

    @Transactional
    public MealResponse create(MealRequest request) {
        validateCutoff(request);
        if (mealRepository.existsByMealDateAndType(request.mealDate(), request.type())) {
            throw duplicateMeal();
        }
        Meal meal = new Meal(request.mealDate(), request.type(), request.price(), request.cutoffTime());
        meal.setMenuItems(loadMenuItems(request.menuItemIds()));
        return toResponse(mealRepository.save(meal));
    }

    @Transactional(readOnly = true)
    public List<MealResponse> find(LocalDate date, LocalDate from, LocalDate to) {
        List<Meal> meals;
        if (date != null) {
            meals = mealRepository.findByMealDate(date);
        } else if (from != null && to != null) {
            if (from.isAfter(to)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must not be after 'to'");
            }
            meals = mealRepository.findByMealDateBetweenOrderByMealDateAscTypeAsc(from, to);
        } else if (from != null || to != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide both 'from' and 'to', or use 'date'");
        } else {
            meals = mealRepository.findAll();
        }
        return meals.stream()
                .sorted(Comparator.comparing(Meal::getMealDate).thenComparing(Meal::getType))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MealResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public MealResponse update(Long id, MealRequest request) {
        Meal meal = getEntity(id);
        if (meal.getStatus() != MealStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only OPEN meals can be edited");
        }
        validateCutoff(request);
        mealRepository.findByMealDateAndType(request.mealDate(), request.type())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw duplicateMeal();
                });
        meal.setMealDate(request.mealDate());
        meal.setType(request.type());
        meal.setPrice(request.price());
        meal.setCutoffTime(request.cutoffTime());
        meal.setMenuItems(loadMenuItems(request.menuItemIds()));
        return toResponse(meal);
    }

    @Transactional
    public void delete(Long id) {
        Meal meal = getEntity(id);
        if (selectionRepository.existsByMealId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Meal already has selections and cannot be deleted");
        }
        mealRepository.delete(meal);
    }

    private MealResponse toResponse(Meal meal) {
        return MealResponse.from(meal, menuItemFlyweights);
    }

    private Meal getEntity(Long id) {
        return mealRepository.findById(id).orElseThrow(() -> new MealNotFoundException(id));
    }

    // The cutoff must fall on or before the meal's own date.
    private void validateCutoff(MealRequest request) {
        if (request.cutoffTime().toLocalDate().isAfter(request.mealDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cutoff time must be on or before the meal date");
        }
    }

    private Set<MenuItem> loadMenuItems(Set<Long> ids) {
        List<MenuItem> found = menuItemRepository.findAllById(ids);
        if (found.size() != ids.size()) {
            Set<Long> foundIds = found.stream().map(MenuItem::getId).collect(Collectors.toSet());
            List<Long> missing = ids.stream().filter(id -> !foundIds.contains(id)).sorted().toList();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown menu item ids: " + missing);
        }
        return new HashSet<>(found);
    }

    private ResponseStatusException duplicateMeal() {
        return new ResponseStatusException(HttpStatus.CONFLICT,
                "A meal of this type already exists on this date");
    }
}