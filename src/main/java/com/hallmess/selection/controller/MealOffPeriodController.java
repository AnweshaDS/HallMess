package com.hallmess.selection.controller;

import com.hallmess.selection.dto.MealOffPeriodRequest;
import com.hallmess.selection.dto.MealOffPeriodResponse;
import com.hallmess.selection.service.CurrentResidentResolver;
import com.hallmess.selection.service.MealOffPeriodService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/meal-off")
@PreAuthorize("hasRole('RESIDENT')")
public class MealOffPeriodController {

    private final MealOffPeriodService service;
    private final CurrentResidentResolver currentResident;

    public MealOffPeriodController(MealOffPeriodService service, CurrentResidentResolver currentResident) {
        this.service = service;
        this.currentResident = currentResident;
    }

    @PostMapping
    public ResponseEntity<MealOffPeriodResponse> create(@Valid @RequestBody MealOffPeriodRequest request,
                                                        Authentication authentication) {
        MealOffPeriodResponse created = service.create(currentResident.idOf(authentication), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public List<MealOffPeriodResponse> findAll(Authentication authentication) {
        return service.findAll(currentResident.idOf(authentication));
    }

    @GetMapping("/{id}")
    public MealOffPeriodResponse findById(@PathVariable Long id, Authentication authentication) {
        return service.findById(currentResident.idOf(authentication), id);
    }

    @PutMapping("/{id}")
    public MealOffPeriodResponse update(@PathVariable Long id,
                                        @Valid @RequestBody MealOffPeriodRequest request,
                                        Authentication authentication) {
        return service.update(currentResident.idOf(authentication), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        service.delete(currentResident.idOf(authentication), id);
        return ResponseEntity.noContent().build();
    }
}