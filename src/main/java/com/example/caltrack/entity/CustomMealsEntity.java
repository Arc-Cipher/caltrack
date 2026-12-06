package com.example.caltrack.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name="custom_meals")
public class CustomMealsEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    // Baseline macros per 100g serving
    @Column(nullable = false)
    private Double calories;

    @Column(nullable = false)
    private Double protein100Grams;

    @Column(nullable = false)
    private Double carbs100Grams;

    @Column(nullable = false)
    private Double fat100Grams;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "username", nullable = false)
    private UserEntity user;

}
