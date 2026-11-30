package com.hallmess.payment.entity;

import com.hallmess.billing.entity.Bill;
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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One payment attempt for a bill. Declined attempts are kept too (status FAILED) as an audit trail.
 * The payer's card or account number is sent to the gateway but never stored.
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    // The gateway's transaction id. Empty for a declined attempt.
    @Column(length = 100)
    private String reference;

    // When the attempt was made.
    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "failure_reason", length = 200)
    private String failureReason;

    protected Payment() {
    }

    public Payment(Bill bill, BigDecimal amount, PaymentMethod method, String reference,
                   LocalDateTime paidAt, PaymentStatus status, String failureReason) {
        this.bill = bill;
        this.amount = amount;
        this.method = method;
        this.reference = reference;
        this.paidAt = paidAt;
        this.status = status;
        this.failureReason = failureReason;
    }

    public Long getId() { return id; }
    public Bill getBill() { return bill; }
    public BigDecimal getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public String getReference() { return reference; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public PaymentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
}
