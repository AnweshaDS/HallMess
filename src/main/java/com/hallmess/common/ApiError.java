package com.hallmess.common;

import java.time.Instant;

/** The one error body returned by every endpoint: {timestamp, status, error, message, path}. */
public record ApiError(Instant timestamp, int status, String error, String message, String path) {
}
