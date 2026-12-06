package com.example.caltrack.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.Map;

@Entity
@Table(name = "foods")
@Getter
@Setter
public class FoodItemEntity {

    @Id
    private Long fdcId; // Primary key coming directly from USDA

    @Column(nullable = false)
    private String name;

    // Baseline macros per 100g serving
    @Column(nullable = false)
    private Double calories;

    @Column(nullable = false)
    private Double proteinGrams;

    @Column(nullable = false)
    private Double carbsGrams;

    @Column(nullable = false)
    private Double fatGrams;

    // Captures ALL other nutrients (Vitamins, Fiber, Sodium) dynamic as JSON
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> usdaNutrientDetails;
}