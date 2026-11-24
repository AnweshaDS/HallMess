package com.hallmess.selection.repository;

import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MealSelectionRepository extends JpaRepository<MealSelection, Long> {

    Optional<MealSelection> findByResidentIdAndMealId(Long residentId, Long mealId);

    List<MealSelection> findByResidentId(Long residentId);

    List<MealSelection> findByMealIdAndStatus(Long mealId, SelectionStatus status);

    long countByMealIdAndStatus(Long mealId, SelectionStatus status);

    boolean existsByMealId(Long mealId);
}