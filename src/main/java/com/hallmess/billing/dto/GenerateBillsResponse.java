package com.hallmess.billing.dto;

/**
 * What one generation run did, per resident.
 * generated: new bills created. regenerated: unpaid bills recalculated (only with regenerate=true).
 * skippedPaid: paid bills left untouched (only with regenerate=true). alreadyExisting: bills left untouched
 * because regenerate was off. noCharges: nothing to bill (no usage and no active fixed charge).
 */
public record GenerateBillsResponse(String month, boolean regenerate, int generated, int regenerated,
                                    int skippedPaid, int alreadyExisting, int noCharges) {
}
