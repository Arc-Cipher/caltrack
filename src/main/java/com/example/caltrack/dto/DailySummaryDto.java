package com.example.caltrack.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailySummaryDto {
    private LocalDate date;
    private Integer targetCalories;
    private Double consumedCalories;
    private Double remainingCalories;
    private Double totalProteinGrams;
    private Double totalCarbsGrams;
    private Double totalFatGrams;
}