package com.example.caltrack.dto;

public interface DailyTotalsProjection {
    Double getConsumedCalories();
    Double getTotalProtein();
    Double getTotalCarbs();
    Double getTotalFat();
}