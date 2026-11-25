package com.hallmess.token.repository;

import com.hallmess.token.dto.UsedMealView;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MealTokenRepository extends JpaRepository<MealToken, Long> {

    Optional<MealToken> findByCode(String code);

    Optional<MealToken> findBySelectionId(Long selectionId);

    @Query("select count(t) from MealToken t where t.selection.meal.id = :mealId and t.status = :status")
    long countByMealIdAndStatus(@Param("mealId") Long mealId, @Param("status") TokenStatus status);

    /**
     * Atomic compare-and-set: the row changes only if it still has the expected status.
     * Returns the number of rows changed (1 on success, 0 if someone else got there first).
     */
    @Modifying(clearAutomatically = true)
    @Query("update MealToken t set t.status = :newStatus, t.usedAt = :usedAt, t.scannedByUserId = :userId "
            + "where t.id = :id and t.status = :expected")
    int markUsed(@Param("id") Long id,
                 @Param("expected") TokenStatus expected,
                 @Param("newStatus") TokenStatus newStatus,
                 @Param("usedAt") LocalDateTime usedAt,
                 @Param("userId") Long userId);

    @Query("""
            select new com.hallmess.token.dto.UsedMealView(m.mealDate, m.type, m.price)
            from MealToken t join t.selection s join s.meal m
            where s.residentId = :residentId
              and t.status = :status
              and m.mealDate between :startDate and :endDate
            order by m.mealDate, m.type
            """)
    List<UsedMealView> findUsedMeals(@Param("residentId") Long residentId,
                                     @Param("status") TokenStatus status,
                                     @Param("startDate") LocalDate startDate,
                                     @Param("endDate") LocalDate endDate);

    @Query("""
            select t from MealToken t join fetch t.selection s join fetch s.meal m
            where s.residentId = :residentId and m.mealDate = :mealDate
            order by m.id
            """)
    List<MealToken> findByResidentIdAndMealDate(@Param("residentId") Long residentId,
                                                @Param("mealDate") LocalDate mealDate);
}