package com.example.caltrack.services;

import com.example.caltrack.dto.ProfileResponseDto;
import com.example.caltrack.dto.ProfileUpdateDto;
import com.example.caltrack.entity.ActivityLevel;
import com.example.caltrack.entity.GenderType;
import com.example.caltrack.entity.ProfileEntity;
import com.example.caltrack.exception.ResourceNotFoundException;
import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.repository.CustomMealRepository;
import com.example.caltrack.repository.FoodlogRepository;
import com.example.caltrack.repository.ProfileRepository;
import com.example.caltrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final FoodlogRepository foodlogRepository;
    private final ProfileRepository profileRepository;
    private final CustomMealRepository customMealRepository;

    @Cacheable(value = "userProfile", key = "#username")
    public ProfileResponseDto getProfile(String username) {
        ProfileEntity profile = profileRepository.findById(username)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user: " + username));
        return mapToDto(profile);
    }

    @Caching(
            put = { @CachePut(value = "userProfile", key = "#username") },
            evict = { @CacheEvict(value = "dailySummary", allEntries = true) }
    )
    @Transactional
    public ProfileResponseDto updateProfilePut(String username, ProfileUpdateDto dto) {
        ProfileEntity profile = profileRepository.findById(username)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user: " + username));

        profile.setFullName(dto.getFullName());
        profile.setHeightCm(dto.getHeightCm());
        profile.setWeightKg(dto.getWeightKg());
        profile.setAge(dto.getAge());
        profile.setGender(dto.getGender());
        profile.setActivityLevel(dto.getActivityLevel());

        recalculateMetricsIfComplete(profile);

        return mapToDto(profileRepository.save(profile));
    }

    @Caching(
            put = { @CachePut(value = "userProfile", key = "#username") },
            evict = { @CacheEvict(value = "dailySummary", allEntries = true) }
    )
    @Transactional
    public ProfileResponseDto updateProfilePatch(String username, ProfileUpdateDto dto) {
        ProfileEntity profile = profileRepository.findById(username)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user: " + username));

        if (dto.getFullName() != null) profile.setFullName(dto.getFullName());
        if (dto.getHeightCm() != null) profile.setHeightCm(dto.getHeightCm());
        if (dto.getWeightKg() != null) profile.setWeightKg(dto.getWeightKg());
        if (dto.getAge() != null) profile.setAge(dto.getAge());
        if (dto.getGender() != null) profile.setGender(dto.getGender());
        if (dto.getActivityLevel() != null) profile.setActivityLevel(dto.getActivityLevel());

        recalculateMetricsIfComplete(profile);

        return mapToDto(profileRepository.save(profile));
    }

    private void recalculateMetricsIfComplete(ProfileEntity profile) {
        boolean isBiometricsComplete = profile.getHeightCm() != null &&
                profile.getWeightKg() != null &&
                profile.getAge() != null &&
                profile.getGender() != null &&
                profile.getActivityLevel() != null;

        if (isBiometricsComplete) {
            // 1. BMI Calculation = weight (kg) / height (m)^2
            double heightMeters = profile.getHeightCm() / 100.0;
            double bmi = profile.getWeightKg() / (heightMeters * heightMeters);
            profile.setBmi(Math.round(bmi * 10.0) / 10.0);

            // 2. BMR Calculation (Mifflin-St Jeor) using GenderType enum
            double bmr;
            if (profile.getGender() == GenderType.MALE) {
                bmr = (10 * profile.getWeightKg()) + (6.25 * profile.getHeightCm()) - (5 * profile.getAge()) + 5;
            } else {
                bmr = (10 * profile.getWeightKg()) + (6.25 * profile.getHeightCm()) - (5 * profile.getAge()) - 161;
            }

            // 3. Activity Level Multiplier using ActivityLevel enum switch expression
            double activityMultiplier = switch (profile.getActivityLevel()) {
                case SEDENTARY -> 1.2;
                case LIGHTLY_ACTIVE -> 1.375;
                case MODERATELY_ACTIVE -> 1.55;
                case VERY_ACTIVE -> 1.725;
                case EXTRA_ACTIVE -> 1.9;
            };

            int targetCalories = (int) Math.round(bmr * activityMultiplier);
            profile.setTargetCalories(targetCalories);
        } else {
            profile.setBmi(null);
            profile.setTargetCalories(null);
        }
    }

    @Caching(evict = {
            @CacheEvict(value = "userProfile", key = "#username"),
            @CacheEvict(value = "dailySummary", allEntries = true)
    })
    @Transactional
    public void deleteUser(String username) {
        if (!userRepository.existsById(username)) {
            throw new UserNotFoundException("User not found with username: " + username);
        }

        // Deletes all food logs in a single SQL query
        foodlogRepository.deleteByUserUsername(username);

        // Deletes all custom meals belonging to the user
        customMealRepository.deleteByUserUsername(username);

        // Deletes user and cascades automatically to ProfileEntity
        userRepository.deleteById(username);
    }

    private ProfileResponseDto mapToDto(ProfileEntity profile) {
        boolean isComplete = profile.getHeightCm() != null &&
                profile.getWeightKg() != null &&
                profile.getAge() != null &&
                profile.getGender() != null &&
                profile.getActivityLevel() != null;

        ProfileResponseDto dto = new ProfileResponseDto();
        dto.setUsername(profile.getUsername());
        dto.setFullName(profile.getFullName());
        dto.setHeightCm(profile.getHeightCm());
        dto.setWeightKg(profile.getWeightKg());
        dto.setAge(profile.getAge());
        dto.setGender(profile.getGender());
        dto.setActivityLevel(profile.getActivityLevel());
        dto.setBmi(profile.getBmi());
        dto.setTargetCalories(profile.getTargetCalories());
        dto.setProfileComplete(isComplete);

        return dto;
    }
}
