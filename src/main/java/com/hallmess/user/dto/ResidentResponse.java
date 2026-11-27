package com.hallmess.user.dto;

import com.hallmess.user.entity.Resident;

public record ResidentResponse(Long id, Long userId, String fullName, String email,
                               String studentId, String roomNo, String hallName, boolean active) {

    public static ResidentResponse from(Resident resident) {
        return new ResidentResponse(resident.getId(), resident.getUser().getId(),
                resident.getUser().getFullName(), resident.getUser().getEmail(),
                resident.getStudentId(), resident.getRoomNo(), resident.getHallName(), resident.isActive());
    }
}
