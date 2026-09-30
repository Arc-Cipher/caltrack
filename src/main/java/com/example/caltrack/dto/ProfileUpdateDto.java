package com.example.caltrack.dto;

import com.example.caltrack.entity.ActivityLevel;
import com.example.caltrack.entity.GenderType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateDto {

    @Size(max = 100, message = "Full name cannot exceed 100 characters")
    private String fullName;

    @Positive(message = "Height must be greater than 0")
    private Double heightCm;

    @Positive(message = "Weight must be greater than 0")
    private Double weightKg;

    @Min(value = 1, message = "Age must be at least 1")
    @Max(value = 120, message = "Age must be valid")
    private Integer age;

    private GenderType gender;        // "MALE", "FEMALE"
    private ActivityLevel activityLevel; // "SEDENTARY", "LIGHTLY_ACTIVE", "MODERATELY_ACTIVE", "VERY_ACTIVE", "EXTRA_ACTIVE"
}