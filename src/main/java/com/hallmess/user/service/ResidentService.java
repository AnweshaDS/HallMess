package com.hallmess.user.service;

import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.user.dto.ResidentResponse;
import com.hallmess.user.dto.UpdateResidentRequest;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidentService {

    private final ResidentRepository residentRepository;

    public ResidentService(ResidentRepository residentRepository) {
        this.residentRepository = residentRepository;
    }

    @Transactional(readOnly = true)
    public ResidentResponse getMe(Long userId) {
        return ResidentResponse.from(findByUser(userId));
    }

    @Transactional
    public ResidentResponse updateMe(Long userId, UpdateResidentRequest request) {
        Resident resident = findByUser(userId);
        resident.getUser().setFullName(request.fullName().trim());
        resident.setRoomNo(request.roomNo().trim());
        resident.setHallName(request.hallName().trim());
        return ResidentResponse.from(resident);
    }

    private Resident findByUser(Long userId) {
        return residentRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resident profile not found"));
    }
}
