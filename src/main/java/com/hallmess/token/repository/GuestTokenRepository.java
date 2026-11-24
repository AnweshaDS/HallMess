package com.hallmess.token.repository;

import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GuestTokenRepository extends JpaRepository<GuestToken, Long> {

    Optional<GuestToken> findByCode(String code);

    List<GuestToken> findByResidentIdOrderByCreatedAtDesc(Long residentId);

    @Query("select count(g) from GuestToken g where g.meal.id = :mealId and g.status = :status")
    long countByMealIdAndStatus(@Param("mealId") Long mealId, @Param("status") TokenStatus status);

    /** Atomic compare-and-set, same idea as MealTokenRepository.markUsed. */
    @Modifying(clearAutomatically = true)
    @Query("update GuestToken g set g.status = :newStatus, g.usedAt = :usedAt, g.scannedByUserId = :userId "
            + "where g.id = :id and g.status = :expected")
    int markUsed(@Param("id") Long id,
                 @Param("expected") TokenStatus expected,
                 @Param("newStatus") TokenStatus newStatus,
                 @Param("usedAt") LocalDateTime usedAt,
                 @Param("userId") Long userId);

    @Query("""
            select new com.hallmess.token.dto.UsedGuestMealView(m.mealDate, m.type, g.price)
            from GuestToken g join g.meal m
            where g.residentId = :residentId
              and g.status = :status
              and m.mealDate between :startDate and :endDate
            order by m.mealDate, m.type
            """)
    List<UsedGuestMealView> findUsedGuestMeals(@Param("residentId") Long residentId,
                                               @Param("status") TokenStatus status,
                                               @Param("startDate") LocalDate startDate,
                                               @Param("endDate") LocalDate endDate);
}