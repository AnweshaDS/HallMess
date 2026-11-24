package com.hallmess.token.dto;

public enum ScanOutcome {
    VALID,
    ALREADY_USED,
    REVOKED,
    EXPIRED,
    NOT_TODAY,
    NOT_FOUND
}
