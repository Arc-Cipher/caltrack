package com.example.caltrack.dto;

import com.example.caltrack.entity.MealType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class createfoodlogdto {

    private Long fdcId;// USDA ID selected by user

    private Long customMealId;   // NEW

    @Size(max = 100, message = "Food name must be at most 100 characters")
    private String foodName;

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be greater than 0")
    private Double amount;       // Quantity in grams

    @NotNull(message = "Meal type is required")
    private MealType mealType;   // BREAKFAST, LUNCH, DINNER, SNACK

    private LocalDate logDate;   // optional, yyyy-MM-dd, the client's calendar day
}