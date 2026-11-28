package com.hallmess.billing.entity;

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

/** One line on a bill. Created only through Bill.addItem so the bill total always matches its lines. */
@Entity
@Table(name = "bill_items")
public class BillItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillItemType type;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitAmount;

    // Negative for REBATE lines.
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    protected BillItem() {
    }

    BillItem(Bill bill, BillItemType type, String description, int quantity,
             BigDecimal unitAmount, BigDecimal amount) {
        this.bill = bill;
        this.type = type;
        this.description = description;
        this.quantity = quantity;
        this.unitAmount = unitAmount;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public Bill getBill() { return bill; }
    public BillItemType getType() { return type; }
    public String getDescription() { return description; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitAmount() { return unitAmount; }
    public BigDecimal getAmount() { return amount; }
}
