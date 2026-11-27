package com.hallmess.selection.controller;

import com.hallmess.selection.dto.SelectionRequest;
import com.hallmess.selection.dto.SelectionResponse;
import com.hallmess.selection.service.CurrentResidentResolver;
import com.hallmess.selection.service.MealSelectionService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasRole('RESIDENT')")
public class MealSelectionController {

    private final MealSelectionService selectionService;
    private final CurrentResidentResolver currentResident;

    public MealSelectionController(MealSelectionService selectionService,
                                   CurrentResidentResolver currentResident) {
        this.selectionService = selectionService;
        this.currentResident = currentResident;
    }

    @PutMapping("/api/meals/{mealId}/selection")
    public SelectionResponse select(@PathVariable Long mealId,
                                    @Valid @RequestBody SelectionRequest request,
                                    Authentication authentication) {
        return selectionService.select(currentResident.idOf(authentication), mealId, request.status());
    }

    @GetMapping("/api/selections/me")
    public List<SelectionResponse> mine(Authentication authentication) {
        return selectionService.findForResident(currentResident.idOf(authentication));
    }
}