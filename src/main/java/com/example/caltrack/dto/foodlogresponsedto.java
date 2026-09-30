package com.example.caltrack.dto;

import com.example.caltrack.entity.MealType;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class foodlogresponsedto {
    private Long id;
    private Long fdcId;          // Link to shared catalog entry
    private Long customMealId;   // NEW
    private String foodName;     // Pulled directly from FoodItemEntity
    private Double amount;       // Quantity logged in grams
    private Double calories;    // Scaled portion calories
    private Double proteinGrams; // Scaled portion protein
    private Double carbsGrams;   // Scaled portion carbs
    private Double fatGrams;     // Scaled portion fat
    private MealType mealType;   // BREAKFAST, LUNCH, DINNER, SNACK
    private LocalDateTime dateTime;
}