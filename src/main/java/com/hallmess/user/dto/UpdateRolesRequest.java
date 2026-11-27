package com.hallmess.user.dto;

import com.hallmess.user.entity.RoleName;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record UpdateRolesRequest(@NotNull Set<RoleName> roles) {
}
