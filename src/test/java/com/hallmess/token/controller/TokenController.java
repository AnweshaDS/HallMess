package com.hallmess.token.controller;

import com.hallmess.token.dto.TokenResponse;
import com.hallmess.token.service.ResidentTokenService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tokens")
@PreAuthorize("hasRole('RESIDENT')")
public class TokenController {

    private final ResidentTokenService tokenService;

    public TokenController(ResidentTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @GetMapping("/me")
    public List<TokenResponse> mine(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication) {
        return tokenService.findMyTokens(CallerId.of(authentication), date);
    }

    @GetMapping("/{id}/qr")
    public ResponseEntity<byte[]> qr(@PathVariable Long id, Authentication authentication) {
        byte[] png = tokenService.mealTokenQr(CallerId.of(authentication), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}