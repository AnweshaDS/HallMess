package com.hallmess.billing.repository;

import com.hallmess.billing.entity.FixedCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FixedChargeRepository extends JpaRepository<FixedCharge, Long> {

    /** The charges the billing engine applies. */
    List<FixedCharge> findByActiveTrueOrderByIdAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
