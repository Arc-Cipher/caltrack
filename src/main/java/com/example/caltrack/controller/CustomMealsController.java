package com.example.caltrack.controller;

import com.example.caltrack.dto.CreateCustomMealDto;
import com.example.caltrack.dto.CustomMealResponseDto;
import com.example.caltrack.services.CustomMealService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/custom-meals")
@RequiredArgsConstructor
public class CustomMealsController {

    private final CustomMealService customMealService;

    @PostMapping
    public ResponseEntity<CustomMealResponseDto> createMeal(
            Principal principal,
           @Valid @RequestBody CreateCustomMealDto dto) {
        CustomMealResponseDto createdMeal = customMealService.createCustomMeal(dto, principal.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdMeal);
    }

    @GetMapping
    public ResponseEntity<List<CustomMealResponseDto>> showAllMeals(Principal principal) {
        List<CustomMealResponseDto> meals = customMealService.getAllCustomMeals(principal.getName());
        return ResponseEntity.ok(meals);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomMealResponseDto> getMealById(
            Principal principal,
            @PathVariable Long id) {
        CustomMealResponseDto meal = customMealService.getCustomMealById(id, principal.getName());
        return ResponseEntity.ok(meal);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomMealResponseDto> updateMeal(
            Principal principal,
            @PathVariable Long id,
            @Valid @RequestBody CreateCustomMealDto dto) {
        CustomMealResponseDto updatedMeal = customMealService.updateCustomMeal(id, dto, principal.getName());
        return ResponseEntity.ok(updatedMeal);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMeal(
            Principal principal,
            @PathVariable Long id) {
        customMealService.deleteCustomMeal(id, principal.getName());
        return ResponseEntity.ok().build();
    }
}