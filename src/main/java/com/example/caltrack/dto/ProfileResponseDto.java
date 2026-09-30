package com.example.caltrack.dto;

import com.example.caltrack.entity.ActivityLevel;
import com.example.caltrack.entity.GenderType;
import lombok.Data;

@Data
public class ProfileResponseDto {
    private String username;
    private String fullName;
    private Double heightCm;
    private Double weightKg;
    private Integer age;
    private GenderType gender;
    private ActivityLevel activityLevel;
    private Double bmi;
    private Integer targetCalories;
    private boolean profileComplete;
}