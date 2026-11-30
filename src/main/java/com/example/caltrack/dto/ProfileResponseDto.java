package com.example.caltrack.dto;

import com.example.caltrack.entity.ActivityLevel;
import com.example.caltrack.entity.GenderType;
import lombok.Data;

import java.io.Serializable;

@Data
public class ProfileResponseDto implements Serializable {
    private static final long serialVersionUID = 1L;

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
