package com.hallmess.selection.repository;

import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MealSelectionRepository extends JpaRepository<MealSelection, Long> {

    Optional<MealSelection> findByResidentIdAndMealId(Long residentId, Long mealId);

    List<MealSelection> findByResidentId(Long residentId);

    List<MealSelection> findByMealIdAndStatus(Long mealId, SelectionStatus status);

    long countByMealIdAndStatus(Long mealId, SelectionStatus status);

    boolean existsByMealId(Long mealId);

    @Query("select s from MealSelection s join fetch s.meal m "
            + "where s.residentId = :residentId and s.status = :status "
            + "and m.mealDate between :from and :to")
    List<MealSelection> findByResidentAndStatusAndMealDateBetween(@Param("residentId") Long residentId,
                                                                  @Param("status") SelectionStatus status,
                                                                  @Param("from") LocalDate from,
                                                                  @Param("to") LocalDate to);
}