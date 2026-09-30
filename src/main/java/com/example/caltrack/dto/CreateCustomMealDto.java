package com.example.caltrack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomMealDto {
    @NotBlank
    private String name;

    @NotNull @PositiveOrZero
    private Double calories;

    @NotNull @PositiveOrZero
    private Double protein100Grams;

    @NotNull @PositiveOrZero
    private Double carbs100Grams;

    @NotNull @PositiveOrZero
    private Double fat100Grams;
}