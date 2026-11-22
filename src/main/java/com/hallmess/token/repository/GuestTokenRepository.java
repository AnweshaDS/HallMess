package com.hallmess.token.repository;

import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GuestTokenRepository extends JpaRepository<GuestToken, Long> {

    Optional<GuestToken> findByCode(String code);

    List<GuestToken> findByResidentIdOrderByCreatedAtDesc(Long residentId);

    @Query("select count(g) from GuestToken g where g.meal.id = :mealId and g.status = :status")
    long countByMealIdAndStatus(@Param("mealId") Long mealId, @Param("status") TokenStatus status);
}
