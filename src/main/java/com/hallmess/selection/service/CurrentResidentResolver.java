package com.hallmess.selection.service;

import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Maps the logged-in user (the JWT subject is the user id) to their Resident id. */
@Component
public class CurrentResidentResolver {

    private final ResidentRepository residentRepository;

    public CurrentResidentResolver(ResidentRepository residentRepository) {
        this.residentRepository = residentRepository;
    }

    public Long idOf(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        return residentRepository.findByUserId(userId)
                .map(Resident::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No resident profile found for this account"));
    }
}