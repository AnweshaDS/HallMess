package com.hallmess.selection.controller;

import com.hallmess.selection.dto.MealOffPeriodRequest;
import com.hallmess.selection.dto.MealOffPeriodResponse;
import com.hallmess.selection.service.MealOffPeriodService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

// TODO(security, Member 1): RESIDENT only; replace the residentId parameter with the authenticated resident.
@RestController
@RequestMapping("/api/meal-off")
public class MealOffPeriodController {

    private final MealOffPeriodService service;

    public MealOffPeriodController(MealOffPeriodService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MealOffPeriodResponse> create(@RequestParam Long residentId,
                                                        @Valid @RequestBody MealOffPeriodRequest request) {
        MealOffPeriodResponse created = service.create(residentId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public List<MealOffPeriodResponse> findAll(@RequestParam Long residentId) {
        return service.findAll(residentId);
    }

    @GetMapping("/{id}")
    public MealOffPeriodResponse findById(@PathVariable Long id, @RequestParam Long residentId) {
        return service.findById(residentId, id);
    }

    @PutMapping("/{id}")
    public MealOffPeriodResponse update(@PathVariable Long id, @RequestParam Long residentId,
                                        @Valid @RequestBody MealOffPeriodRequest request) {
        return service.update(residentId, id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @RequestParam Long residentId) {
        service.delete(residentId, id);
        return ResponseEntity.noContent().build();
    }
}