package com.example.caltrack.services;

import com.example.caltrack.dto.CreateCustomMealDto;
import com.example.caltrack.dto.CustomMealResponseDto;
import com.example.caltrack.entity.CustomMealsEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.ResourceNotFoundException;
import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.repository.CustomMealRepository;
import com.example.caltrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomMealService {

    private final CustomMealRepository customMealRepository;
    private final UserRepository userRepository;

    @Transactional
    public CustomMealResponseDto createCustomMeal(CreateCustomMealDto dto, String username) {
        if (!userRepository.existsById(username)) {
            throw new UserNotFoundException("User not found: " + username);
        }
        UserEntity user = userRepository.getReferenceById(username);

        CustomMealsEntity entity = new CustomMealsEntity();
        entity.setName(dto.getName());
        entity.setCalories(dto.getCalories());
        entity.setProtein100Grams(dto.getProtein100Grams());
        entity.setCarbs100Grams(dto.getCarbs100Grams());
        entity.setFat100Grams(dto.getFat100Grams());
        entity.setUser(user);

        CustomMealsEntity savedEntity = customMealRepository.save(entity);
        return mapToResponseDto(savedEntity);
    }

    @Transactional(readOnly = true)
    public List<CustomMealResponseDto> getAllCustomMeals(String username) {
        return customMealRepository.findByUserUsername(username)
                .stream()
                .map(this::mapToResponseDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public CustomMealResponseDto getCustomMealById(Long id, String username) {
        CustomMealsEntity meal = customMealRepository.findByIdAndUserUsername(id, username)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found or unauthorized access for ID: " + id));

        return mapToResponseDto(meal);
    }

    @Transactional
    public CustomMealResponseDto updateCustomMeal(Long id, CreateCustomMealDto dto, String username) {
        CustomMealsEntity meal = customMealRepository.findByIdAndUserUsername(id, username)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found or unauthorized access for ID: " + id));

        meal.setName(dto.getName());
        meal.setCalories(dto.getCalories());
        meal.setProtein100Grams(dto.getProtein100Grams());
        meal.setCarbs100Grams(dto.getCarbs100Grams());
        meal.setFat100Grams(dto.getFat100Grams());

        CustomMealsEntity updatedEntity = customMealRepository.save(meal);
        return mapToResponseDto(updatedEntity);
    }

    @Transactional
    public void deleteCustomMeal(Long id, String username) {
        CustomMealsEntity meal = customMealRepository.findByIdAndUserUsername(id, username)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found or unauthorized access for ID: " + id));

        customMealRepository.delete(meal);
    }

    private CustomMealResponseDto mapToResponseDto(CustomMealsEntity entity) {
        return CustomMealResponseDto.builder()
                .id(entity.getId())
                .name(entity.getName())
                .calories(entity.getCalories())
                .protein100Grams(entity.getProtein100Grams())
                .carbs100Grams(entity.getCarbs100Grams())
                .fat100Grams(entity.getFat100Grams())
                .build();
    }
}