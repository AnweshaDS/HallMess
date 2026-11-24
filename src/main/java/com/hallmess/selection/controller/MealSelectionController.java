package com.hallmess.selection.controller;

import com.hallmess.selection.dto.SelectionRequest;
import com.hallmess.selection.dto.SelectionResponse;
import com.hallmess.selection.service.MealSelectionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// TODO(security, Member 1): RESIDENT only; replace the residentId parameter with the authenticated resident.
@RestController
public class MealSelectionController {

    private final MealSelectionService selectionService;

    public MealSelectionController(MealSelectionService selectionService) {
        this.selectionService = selectionService;
    }

    @PutMapping("/api/meals/{mealId}/selection")
    public SelectionResponse select(@PathVariable Long mealId,
                                    @RequestParam Long residentId,
                                    @Valid @RequestBody SelectionRequest request) {
        return selectionService.select(residentId, mealId, request.status());
    }

    @GetMapping("/api/selections/me")
    public List<SelectionResponse> mine(@RequestParam Long residentId) {
        return selectionService.findForResident(residentId);
    }
}
