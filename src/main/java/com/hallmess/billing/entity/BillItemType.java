package com.hallmess.billing.entity;

public enum BillItemType {
    /** Resident meals that staff scanned (token USED). */
    MEAL,
    /** Guest meals that staff scanned. */
    GUEST_MEAL,
    /** A fixed charge: monthly flat or per day. */
    FIXED_CHARGE,
    /** Negative line: PER_DAY charges for days inside a meal-off period. */
    REBATE
}
