package com.hallmess.billing.service;

/**
 * Who is asking to read a bill. canViewAnyBill is true for a MANAGER or an ADMIN; everyone else (a resident)
 * may read only the bills of their own account.
 */
public record BillViewer(Long userId, boolean canViewAnyBill) {
}
