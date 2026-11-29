package com.example.caltrack.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailySummaryDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private LocalDate date;
    private Integer targetCalories;
    private Double consumedCalories;
    private Double remainingCalories;
    private Double totalProteinGrams;
    private Double totalCarbsGrams;
    private Double totalFatGrams;
}
