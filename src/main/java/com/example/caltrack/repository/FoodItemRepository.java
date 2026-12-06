package com.example.caltrack.repository;

import com.example.caltrack.entity.FoodItemEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FoodItemRepository extends JpaRepository<FoodItemEntity, Long> {
    List<FoodItemEntity> findByNameContainingIgnoreCase(String name);

    List<FoodItemEntity> findByNameContainingIgnoreCase(String name, Pageable pageable);

}
