package com.hallmess.meal.repository;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MealRepository extends JpaRepository<Meal, Long> {

    List<Meal> findByMealDate(LocalDate mealDate);

    List<Meal> findByMealDateBetweenOrderByMealDateAscTypeAsc(LocalDate from, LocalDate to);

    Optional<Meal> findByMealDateAndType(LocalDate mealDate, MealType type);

    List<Meal> findByStatusAndCutoffTimeBefore(MealStatus status, LocalDateTime time);

    boolean existsByMealDateAndType(LocalDate mealDate, MealType type);

    boolean existsByMenuItemsId(Long menuItemId);
}