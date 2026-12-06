package com.example.caltrack.repository;

import com.example.caltrack.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, String> {
    Optional<UserEntity> findByUsername(String username);
    // Spring Data JPA automatically provides findAll(), findById(), save(), deleteById(), and more out of the box.
    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmailIgnoreCase(String email);

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    Optional<UserCredentials> findCredentialsByUsername(String username);
    Optional<UserCredentials> findCredentialsByEmailIgnoreCase(String email);
    Optional<UserCredentials> findCredentialsByEmail(String email);

    /** Just the two columns login needs, so the profile isn't loaded as well. */
    interface UserCredentials {
        String getUsername();
        String getPassword();
    }
}