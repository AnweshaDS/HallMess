package com.hallmess.billing.dto;

/**
 * generated: new bills created. alreadyExisting: residents who already had a bill for the month (left unchanged).
 * noCharges: residents with nothing to bill (no usage and no active fixed charge).
 */
public record GenerateBillsResponse(String month, int generated, int alreadyExisting, int noCharges) {
}
