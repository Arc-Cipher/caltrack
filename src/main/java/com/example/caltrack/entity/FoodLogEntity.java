package com.example.caltrack.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "food_logs")
@Getter
@Setter
public class FoodLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Double amount; // Quantity in grams (e.g., 150.0)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MealType mealType;

    @Column(nullable = false)
    private LocalDateTime dateTime;

    // Foreign Key mapping to 'foods' catalog table
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fdc_id", nullable = true)
    private FoodItemEntity foodItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "username", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "custom_meal_id", nullable = true)
    private CustomMealsEntity customMeal;

    // Portion-calculated macros saved for instant SQL SUM queries
    private Double calories;
    private Double proteinGrams;
    private Double carbsGrams;
    private Double fatGrams;
}