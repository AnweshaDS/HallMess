package com.hallmess.token.entity;

import com.hallmess.selection.entity.MealSelection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(name = "meal_tokens",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_meal_token_code", columnNames = "code"),
                @UniqueConstraint(name = "uk_meal_token_selection", columnNames = "selection_id")
        })
public class MealToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selection_id", nullable = false)
    private MealSelection selection;

    @Column(nullable = false, length = 64)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TokenStatus status;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    // User entity is owned by Member 1; kept as a plain id until it lands on develop.
    @Column(name = "scanned_by_user_id")
    private Long scannedByUserId;

    protected MealToken() {
    }

    public MealToken(MealSelection selection, String code, LocalDateTime issuedAt) {
        this.selection = selection;
        this.code = code;
        this.issuedAt = issuedAt;
        this.status = TokenStatus.ISSUED;
    }

    public Long getId() { return id; }
    public MealSelection getSelection() { return selection; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public TokenStatus getStatus() { return status; }
    public void setStatus(TokenStatus status) { this.status = status; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
    public LocalDateTime getUsedAt() { return usedAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
    public Long getScannedByUserId() { return scannedByUserId; }
    public void setScannedByUserId(Long scannedByUserId) { this.scannedByUserId = scannedByUserId; }
}