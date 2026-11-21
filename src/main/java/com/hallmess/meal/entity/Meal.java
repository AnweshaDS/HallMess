package com.hallmess.meal.entity;

import com.hallmess.menu.entity.MenuItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "meals",
        uniqueConstraints = @UniqueConstraint(name = "uk_meal_date_type", columnNames = {"meal_date", "meal_type"}))
public class Meal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 20)
    private MealType type;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "cutoff_time", nullable = false)
    private LocalDateTime cutoffTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MealStatus status = MealStatus.OPEN;

    @ManyToMany
    @JoinTable(name = "meal_menu_items",
            joinColumns = @JoinColumn(name = "meal_id"),
            inverseJoinColumns = @JoinColumn(name = "menu_item_id"))
    private Set<MenuItem> menuItems = new HashSet<>();

    protected Meal() {
    }

    public Meal(LocalDate mealDate, MealType type, BigDecimal price, LocalDateTime cutoffTime) {
        this.mealDate = mealDate;
        this.type = type;
        this.price = price;
        this.cutoffTime = cutoffTime;
    }

    public Long getId() { return id; }
    public LocalDate getMealDate() { return mealDate; }
    public void setMealDate(LocalDate mealDate) { this.mealDate = mealDate; }
    public MealType getType() { return type; }
    public void setType(MealType type) { this.type = type; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public LocalDateTime getCutoffTime() { return cutoffTime; }
    public void setCutoffTime(LocalDateTime cutoffTime) { this.cutoffTime = cutoffTime; }
    public MealStatus getStatus() { return status; }
    public void setStatus(MealStatus status) { this.status = status; }
    public Set<MenuItem> getMenuItems() { return menuItems; }
    public void setMenuItems(Set<MenuItem> menuItems) { this.menuItems = menuItems; }
}