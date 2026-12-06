package com.example.caltrack.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Only the numbers that come from food logs. Target calories are deliberately NOT
 * here: they come from the profile, so caching them with the totals meant every
 * profile update had to wipe cached summaries.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyTotalsDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Double consumedCalories;
    private Double totalProteinGrams;
    private Double totalCarbsGrams;
    private Double totalFatGrams;
}