package com.hallmess.auth.repository;

import com.hallmess.auth.entity.JwtBlacklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface JwtBlacklistRepository extends JpaRepository<JwtBlacklist, String> {

    // existsById(jti) is inherited and is what the JWT validator will call.

    @Modifying
    @Query("delete from JwtBlacklist b where b.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
