package com.hallmess.billing.service;

import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.entity.FixedChargeType;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.entity.MealOffPeriod;
import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class BillCalculatorTest {

    private static final YearMonth FEB_2025 = YearMonth.of(2025, 2); // 28 days

    private final BillCalculator calculator = new BillCalculator();

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static LocalDate feb(int day) {
        return LocalDate.of(2025, 2, day);
    }

    @Test
    void calculate_groupsMealsByTypeAndPrice_keepsGuestMealsSeparate_andAddsMonthlyFlatCharge() {
        List<UsedMealView> meals = List.of(
                new UsedMealView(feb(3), MealType.LUNCH, money("60.00")),
                new UsedMealView(feb(4), MealType.LUNCH, money("60.00")),
                new UsedMealView(feb(5), MealType.LUNCH, money("65.00")),
                new UsedMealView(feb(3), MealType.DINNER, money("55.50")),
                new UsedMealView(feb(4), MealType.DINNER, money("55.50")));
        List<UsedGuestMealView> guestMeals = List.of(
                new UsedGuestMealView(feb(6), MealType.LUNCH, money("70.00")));
        List<FixedCharge> charges = List.of(
                new FixedCharge("Hall fee", money("300.00"), FixedChargeType.MONTHLY_FLAT, true));

        List<BillLine> lines = calculator.calculate(FEB_2025, meals, guestMeals, charges, List.of());

        assertThat(lines).extracting(BillLine::type, BillLine::description, BillLine::quantity, BillLine::amount)
                .containsExactly(
                        tuple(BillItemType.MEAL, "Lunch", 2, money("120.00")),
                        tuple(BillItemType.MEAL, "Lunch", 1, money("65.00")),
                        tuple(BillItemType.MEAL, "Dinner", 2, money("111.00")),
                        tuple(BillItemType.GUEST_MEAL, "Guest Lunch", 1, money("70.00")),
                        tuple(BillItemType.FIXED_CHARGE, "Hall fee", 1, money("300.00")));
        assertThat(lines.stream().map(BillLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("666.00");
    }

    @Test
    void calculate_perDayCharge_isRebatedForMealOffDays_countingOverlapsOnceAndClampingToTheMonth() {
        List<FixedCharge> charges = List.of(
                new FixedCharge("Utility", money("10.00"), FixedChargeType.PER_DAY, true));
        List<MealOffPeriod> offPeriods = List.of(
                new MealOffPeriod(1L, feb(10), feb(14), "Home visit"),               // 10-14: 5 days
                new MealOffPeriod(1L, feb(13), feb(16), "Extended"),                 // overlaps; adds 15-16: 2 days
                new MealOffPeriod(1L, LocalDate.of(2025, 1, 30), feb(2), "Winter"),  // only Feb 1-2 count: 2 days
                new MealOffPeriod(1L, LocalDate.of(2025, 3, 5), LocalDate.of(2025, 3, 8), "Next month")); // ignored

        List<BillLine> lines = calculator.calculate(FEB_2025, List.of(), List.of(), charges, offPeriods);

        assertThat(lines).extracting(BillLine::type, BillLine::description, BillLine::quantity, BillLine::amount)
                .containsExactly(
                        tuple(BillItemType.FIXED_CHARGE, "Utility (28 days)", 28, money("280.00")),
                        tuple(BillItemType.REBATE, "Rebate: Utility (9 meal-off days)", 9, money("-90.00")));
    }

    @Test
    void calculate_withNoUsageAndNoCharges_returnsNoLines() {
        assertThat(calculator.calculate(FEB_2025, List.of(), List.of(), List.of(), List.of())).isEmpty();
    }
}
