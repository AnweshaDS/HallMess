package com.hallmess.selection.dto;

import com.hallmess.selection.entity.SelectionStatus;
import jakarta.validation.constraints.NotNull;

public record SelectionRequest(@NotNull SelectionStatus status) {
}