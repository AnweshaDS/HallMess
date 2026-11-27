package com.hallmess.user.controller;

import com.hallmess.common.CurrentUser;
import com.hallmess.user.dto.ResidentResponse;
import com.hallmess.user.dto.UpdateResidentRequest;
import com.hallmess.user.service.ResidentService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/residents")
@PreAuthorize("hasRole('RESIDENT')")
public class ResidentController {

    private final ResidentService residentService;

    public ResidentController(ResidentService residentService) {
        this.residentService = residentService;
    }

    @GetMapping("/me")
    public ResidentResponse me(Authentication authentication) {
        return residentService.getMe(CurrentUser.id(authentication));
    }

    @PutMapping("/me")
    public ResidentResponse updateMe(@Valid @RequestBody UpdateResidentRequest request,
                                     Authentication authentication) {
        return residentService.updateMe(CurrentUser.id(authentication), request);
    }
}
