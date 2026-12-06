package com.example.caltrack.repository;

import com.example.caltrack.entity.CustomMealsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomMealRepository extends JpaRepository<CustomMealsEntity, Long> {

    List<CustomMealsEntity> findByUserUsername(String username);

    Optional<CustomMealsEntity> findByIdAndUserUsername(Long id, String username);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CustomMealsEntity m WHERE m.user.username = :username")
    void deleteByUserUsername(@Param("username") String username);
}
