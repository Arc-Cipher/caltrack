package com.example.caltrack.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

// ProfileEntity.java
@Entity
@Table(name = "profiles")
@Getter
@Setter
public class ProfileEntity {
    @Id
    private String username;

    @OneToOne
    @MapsId
    @JoinColumn(name = "username")
    private UserEntity user;

    private String fullName;
    private Double heightCm;
    private Double weightKg;
    private Integer age;
    @Enumerated(EnumType.STRING)
    private GenderType gender;// MALE, FEMALE, etc.
    @Enumerated(EnumType.STRING)
    private ActivityLevel activityLevel;  // SEDENTARY, MODERATE, ACTIVE
    private Double bmi;
    private Integer targetCalories;
}
