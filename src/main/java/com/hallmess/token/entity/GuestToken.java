package com.hallmess.token.entity;

import com.hallmess.meal.entity.Meal;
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
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "guest_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uk_guest_token_code", columnNames = "code"))
public class GuestToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Resident entity is owned by Member 1; kept as a plain id until it lands on develop.
    @Column(name = "resident_id", nullable = false)
    private Long residentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_id", nullable = false)
    private Meal meal;

    @Column(name = "guest_name", nullable = false, length = 100)
    private String guestName;

    @Column(nullable = false, length = 64)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TokenStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "scanned_by_user_id")
    private Long scannedByUserId;

    protected GuestToken() {
    }

    public GuestToken(Long residentId, Meal meal, String guestName, String code,
                      BigDecimal price, LocalDateTime createdAt) {
        this.residentId = residentId;
        this.meal = meal;
        this.guestName = guestName;
        this.code = code;
        this.price = price;
        this.createdAt = createdAt;
        this.status = TokenStatus.ISSUED;
    }

    public Long getId() { return id; }
    public Long getResidentId() { return residentId; }
    public Meal getMeal() { return meal; }
    public String getGuestName() { return guestName; }
    public String getCode() { return code; }
    public TokenStatus getStatus() { return status; }
    public void setStatus(TokenStatus status) { this.status = status; }
    public BigDecimal getPrice() { return price; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUsedAt() { return usedAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
    public Long getScannedByUserId() { return scannedByUserId; }
    public void setScannedByUserId(Long scannedByUserId) { this.scannedByUserId = scannedByUserId; }
}