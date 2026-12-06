package com.example.caltrack.repository;

import com.example.caltrack.dto.DailyTotalsProjection;
import com.example.caltrack.entity.FoodLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FoodlogRepository extends JpaRepository<FoodLogEntity,Long> {
    // Derived query traversing the FoodLogEntity -> UserEntity -> username relationship
    List<FoodLogEntity> findByUserUsername(String username);

    Optional<FoodLogEntity> findByIdAndUserUsername(Long id, String username);

    List<FoodLogEntity> findByUserUsernameAndDateTimeBetween(
            String username,
            LocalDateTime start,
            LocalDateTime end
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM FoodLogEntity f WHERE f.user.username = :username")
    void deleteByUserUsername(@Param("username") String username);

    @Query("""
    SELECT 
        COALESCE(SUM(f.calories), 0.0) AS consumedCalories,
        COALESCE(SUM(f.proteinGrams), 0.0) AS totalProtein,
        COALESCE(SUM(f.carbsGrams), 0.0) AS totalCarbs,
        COALESCE(SUM(f.fatGrams), 0.0) AS totalFat
    FROM FoodLogEntity f
    WHERE f.user.username = :username 
      AND f.dateTime >= :startOfDay 
      AND f.dateTime <= :endOfDay
""")
    DailyTotalsProjection getDailyTotals(
            @Param("username") String username,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay
    );

}
