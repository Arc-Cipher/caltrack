package com.example.caltrack.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomMealResponseDto {
    private Long id;
    private String name;
    private Double calories;
    private Double protein100Grams;
    private Double carbs100Grams;
    private Double fat100Grams;
}