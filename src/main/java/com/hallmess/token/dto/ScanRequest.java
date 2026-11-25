package com.hallmess.token.dto;

import jakarta.validation.constraints.NotBlank;

public record ScanRequest(@NotBlank String code) {
}
