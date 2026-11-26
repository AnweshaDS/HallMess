package com.hallmess.token.controller;

import com.hallmess.token.dto.ScanRequest;
import com.hallmess.token.dto.ScanResult;
import com.hallmess.token.service.TokenValidationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff scanner endpoint. Every business outcome (valid, already used, expired and so on) comes back
 * as HTTP 200 with an "outcome" field, so the scanner screen can show the reason.
 */
@RestController
@RequestMapping("/api/staff/tokens")
@PreAuthorize("hasRole('STAFF')")
public class StaffTokenController {

    private final TokenValidationService validationService;

    public StaffTokenController(TokenValidationService validationService) {
        this.validationService = validationService;
    }

    @PostMapping("/validate")
    public ScanResult validate(@Valid @RequestBody ScanRequest request, Authentication authentication) {
        return validationService.validate(request.code(), CallerId.of(authentication));
    }
}