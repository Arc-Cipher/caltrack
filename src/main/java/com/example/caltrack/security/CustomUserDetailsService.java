package com.example.caltrack.security;

import com.example.caltrack.repository.UserRepository;
import com.example.caltrack.repository.UserRepository.UserCredentials;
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
        UserCredentials user = findByUsernameOrEmail(trimmed);

        return User.builder()
                .username(user.getUsername())
                .password(user.getPassword())
                .roles("USER") // In-memory default for Spring Security
                .build();
    }

    private UserCredentials findByUsernameOrEmail(String identifier) {
        if (identifier.contains("@")) {
            return userRepository.findCredentialsByEmail(identifier.toLowerCase())
                    .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        }

        return userRepository.findCredentialsByUsername(identifier.toLowerCase())
                .or(() -> userRepository.findCredentialsByEmail(identifier.toLowerCase()))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}