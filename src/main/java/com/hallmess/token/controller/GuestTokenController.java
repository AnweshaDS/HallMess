package com.hallmess.token.controller;

import com.hallmess.token.dto.GuestTokenRequest;
import com.hallmess.token.dto.GuestTokenResponse;
import com.hallmess.token.service.ResidentTokenService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/guest-tokens")
@PreAuthorize("hasRole('RESIDENT')")
public class GuestTokenController {

    private final ResidentTokenService tokenService;

    public GuestTokenController(ResidentTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuestTokenResponse create(@Valid @RequestBody GuestTokenRequest request,
                                     Authentication authentication) {
        return tokenService.createGuestToken(CallerId.of(authentication), request);
    }

    @GetMapping("/me")
    public List<GuestTokenResponse> mine(Authentication authentication) {
        return tokenService.findMyGuestTokens(CallerId.of(authentication));
    }

    @GetMapping("/{id}/qr")
    public ResponseEntity<byte[]> qr(@PathVariable Long id, Authentication authentication) {
        byte[] png = tokenService.guestTokenQr(CallerId.of(authentication), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}