package com.hallmess.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A resident can change their name, room and hall. The student id stays fixed. */
public record UpdateResidentRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Size(max = 20) String roomNo,
        @NotBlank @Size(max = 100) String hallName) {
}
