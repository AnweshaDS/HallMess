package com.hallmess.billing.repository;

import com.hallmess.billing.entity.Bill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    boolean existsByResidentIdAndBillingMonth(Long residentId, LocalDate billingMonth);

    @EntityGraph(attributePaths = "items")
    List<Bill> findByResidentIdOrderByBillingMonthDesc(Long residentId);

    @EntityGraph(attributePaths = "items")
    Optional<Bill> findByResidentIdAndBillingMonth(Long residentId, LocalDate billingMonth);

    /** A bill with all its lines loaded. */
    @EntityGraph(attributePaths = "items")
    Optional<Bill> findWithItemsById(Long id);

    /** The id of the user account that owns the bill. Used for the ownership check. */
    @Query("select b.resident.user.id from Bill b where b.id = :id")
    Optional<Long> findOwnerUserId(@Param("id") Long id);

    /**
     * Loads the bill and locks its row until the transaction ends. Payments use it so that two simultaneous
     * payment requests for the same bill cannot both be charged.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bill b where b.id = :id")
    Optional<Bill> findByIdForUpdate(@Param("id") Long id);

    /**
     * Same lock, found by resident and month. Regeneration uses it so a bill cannot be recalculated
     * at the moment it is being paid.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bill b where b.resident.id = :residentId and b.billingMonth = :billingMonth")
    Optional<Bill> findForUpdate(@Param("residentId") Long residentId, @Param("billingMonth") LocalDate billingMonth);
}
