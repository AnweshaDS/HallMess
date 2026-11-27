package com.hallmess.billing.controller;

import com.hallmess.billing.dto.FixedChargeRequest;
import com.hallmess.billing.dto.FixedChargeResponse;
import com.hallmess.billing.service.FixedChargeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/fixed-charges")
@PreAuthorize("hasRole('ADMIN')")
public class FixedChargeController {

    private final FixedChargeService service;

    public FixedChargeController(FixedChargeService service) {
        this.service = service;
    }

    @GetMapping
    public List<FixedChargeResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public FixedChargeResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<FixedChargeResponse> create(@Valid @RequestBody FixedChargeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public FixedChargeResponse update(@PathVariable Long id, @Valid @RequestBody FixedChargeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
