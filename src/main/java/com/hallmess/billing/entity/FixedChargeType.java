package com.hallmess.billing.entity;

public enum FixedChargeType {
    /** Charged once per month. */
    MONTHLY_FLAT,
    /** Charged for every day of the month except days inside a meal-off period (those get a REBATE line). */
    PER_DAY
}
