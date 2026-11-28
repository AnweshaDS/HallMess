package com.hallmess.billing.repository;

import com.hallmess.billing.entity.Bill;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    boolean existsByResidentIdAndBillingMonth(Long residentId, LocalDate billingMonth);

    @EntityGraph(attributePaths = "items")
    List<Bill> findByResidentIdOrderByBillingMonthDesc(Long residentId);

    @EntityGraph(attributePaths = "items")
    Optional<Bill> findByResidentIdAndBillingMonth(Long residentId, LocalDate billingMonth);
}
