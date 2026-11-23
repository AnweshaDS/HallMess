package com.hallmess.user.repository;

import com.hallmess.user.entity.Resident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResidentRepository extends JpaRepository<Resident, Long> {

    Optional<Resident> findByUserId(Long userId);

    boolean existsByStudentId(String studentId);
}
