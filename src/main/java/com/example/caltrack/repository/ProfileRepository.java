package com.example.caltrack.repository;

import com.example.caltrack.entity.ProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<ProfileEntity,String> {
}
