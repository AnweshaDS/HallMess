package com.hallmess.billing.service;

import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.entity.FixedChargeType;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.entity.MealOffPeriod;
import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The billing rules as a pure calculation: no database access, so it is easy to test.
 * <ul>
 *   <li>A meal is charged only when its token was USED. Identical meals (same type and price) become one line.</li>
 *   <li>Guest meals are separate GUEST_MEAL lines.</li>
 *   <li>MONTHLY_FLAT charges appear once. PER_DAY charges are billed for every day of the month, then a
 *       negative REBATE line removes the days that fall inside the resident's meal-off periods.</li>
 * </ul>
 */
@Component
public class BillCalculator {

    private record Priced(MealType type, BigDecimal price) {
    }

    public List<BillLine> calculate(YearMonth month, List<UsedMealView> meals, List<UsedGuestMealView> guestMeals,
                                    List<FixedCharge> charges, List<MealOffPeriod> offPeriods) {
        List<BillLine> lines = new ArrayList<>();

        lines.addAll(mealLines(meals.stream().map(m -> priced(m.mealType(), m.price())).toList(),
                BillItemType.MEAL, ""));
        lines.addAll(mealLines(guestMeals.stream().map(m -> priced(m.mealType(), m.price())).toList(),
                BillItemType.GUEST_MEAL, "Guest "));

        int daysInMonth = month.lengthOfMonth();
        int mealOffDays = countMealOffDays(month, offPeriods);
        for (FixedCharge charge : charges) {
            BigDecimal unit = money(charge.getAmount());
            if (charge.getType() == FixedChargeType.MONTHLY_FLAT) {
                lines.add(new BillLine(BillItemType.FIXED_CHARGE, charge.getName(), 1, unit, unit));
            } else {
                lines.add(new BillLine(BillItemType.FIXED_CHARGE, charge.getName() + " (" + daysInMonth + " days)",
                        daysInMonth, unit, times(unit, daysInMonth)));
                if (mealOffDays > 0) {
                    lines.add(new BillLine(BillItemType.REBATE,
                            "Rebate: " + charge.getName() + " (" + mealOffDays + " meal-off days)",
                            mealOffDays, unit, times(unit, mealOffDays).negate()));
                }
            }
        }
        return lines;
    }

    private List<BillLine> mealLines(List<Priced> meals, BillItemType type, String prefix) {
        List<Priced> sorted = new ArrayList<>(meals);
        sorted.sort(Comparator.comparing(Priced::type).thenComparing(Priced::price));

        List<BillLine> lines = new ArrayList<>();
        int i = 0;
        while (i < sorted.size()) {
            Priced current = sorted.get(i);
            int quantity = 0;
            while (i < sorted.size() && sorted.get(i).type() == current.type()
                    && sorted.get(i).price().compareTo(current.price()) == 0) {
                quantity++;
                i++;
            }
            lines.add(new BillLine(type, prefix + label(current.type()), quantity,
                    current.price(), times(current.price(), quantity)));
        }
        return lines;
    }

    /** Days of this month covered by at least one meal-off period. Overlapping periods count each day once. */
    private int countMealOffDays(YearMonth month, List<MealOffPeriod> offPeriods) {
        int count = 0;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            for (MealOffPeriod period : offPeriods) {
                if (!date.isBefore(period.getStartDate()) && !date.isAfter(period.getEndDate())) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static Priced priced(MealType type, BigDecimal price) {
        return new Priced(type, money(price));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal times(BigDecimal unit, int quantity) {
        return money(unit.multiply(BigDecimal.valueOf(quantity)));
    }

    private static String label(MealType type) {
        String name = type.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
