package com.hallmess.token.repository;

import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MealTokenRepository extends JpaRepository<MealToken, Long> {

    Optional<MealToken> findByCode(String code);

    Optional<MealToken> findBySelectionId(Long selectionId);

    @Query("select count(t) from MealToken t where t.selection.meal.id = :mealId and t.status = :status")
    long countByMealIdAndStatus(@Param("mealId") Long mealId, @Param("status") TokenStatus status);
}