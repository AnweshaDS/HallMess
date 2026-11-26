package com.hallmess.token.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GuestTokenRequest(@NotNull Long mealId,
                                @NotBlank @Size(max = 100) String guestName) {
}