package com.example.caltrack.security;

import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String trimmed = identifier == null ? "" : identifier.trim();
        UserEntity user = findByUsernameOrEmail(trimmed);

        return User.builder()
                .username(user.getUsername())
                .password(user.getPassword())
                .roles("USER") // In-memory default for Spring Security
                .build();
    }

    private UserEntity findByUsernameOrEmail(String identifier) {
        if (identifier.contains("@")) {
            return userRepository.findByEmailIgnoreCase(identifier.toLowerCase())
                    .orElseThrow(() -> new UserNotFoundException("User not found with email: " + identifier));
        }

        return userRepository.findById(identifier)
                .orElseGet(() -> userRepository.findByEmailIgnoreCase(identifier.toLowerCase())
                        .orElseThrow(() -> new UserNotFoundException("User not found with username: " + identifier)));
    }
}