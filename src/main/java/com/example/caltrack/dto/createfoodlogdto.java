package com.example.caltrack.dto;

import com.example.caltrack.entity.MealType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class createfoodlogdto {

    private Long fdcId;// USDA ID selected by user

    private Long customMealId;   // NEW

    private String foodName;     // Search term fallback

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be greater than 0")
    private Double amount;       // Quantity in grams

    @NotNull(message = "Meal type is required")
    private MealType mealType;   // BREAKFAST, LUNCH, DINNER, SNACK
}