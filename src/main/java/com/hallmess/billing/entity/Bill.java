package com.hallmess.billing.entity;

import com.hallmess.user.entity.Resident;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One bill per resident per month (enforced by the unique constraint). */
@Entity
@Table(name = "bills",
        uniqueConstraints = @UniqueConstraint(name = "uk_bill_resident_month",
                columnNames = {"resident_id", "billing_month"}))
public class Bill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id", nullable = false)
    private Resident resident;

    // Always the first day of the billed month, for example 2026-10-01 for October 2026.
    @Column(name = "billing_month", nullable = false)
    private LocalDate billingMonth;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillStatus status = BillStatus.GENERATED;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<BillItem> items = new ArrayList<>();

    protected Bill() {
    }

    public Bill(Resident resident, LocalDate billingMonth, LocalDateTime generatedAt) {
        this.resident = resident;
        this.billingMonth = billingMonth;
        this.generatedAt = generatedAt;
    }

    /** Adds a line and keeps the total equal to the sum of all line amounts. */
    public void addItem(BillItemType type, String description, int quantity,
                        BigDecimal unitAmount, BigDecimal amount) {
        items.add(new BillItem(this, type, description, quantity, unitAmount, amount));
        totalAmount = totalAmount.add(amount);
    }

    /**
     * Throws away every line so the bill can be calculated again, and records when that happened.
     * A paid bill is final and can never be recalculated.
     */
    public void startRecalculation(LocalDateTime at) {
        if (status == BillStatus.PAID) {
            throw new IllegalStateException("A paid bill cannot be recalculated");
        }
        items.clear();
        totalAmount = BigDecimal.ZERO.setScale(2);
        generatedAt = at;
    }

    public void markPaid() {
        this.status = BillStatus.PAID;
    }

    public Long getId() { return id; }
    public Resident getResident() { return resident; }
    public LocalDate getBillingMonth() { return billingMonth; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BillStatus getStatus() { return status; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public List<BillItem> getItems() { return Collections.unmodifiableList(items); }
}
