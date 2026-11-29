package com.example.caltrack.services;

import com.example.caltrack.dto.loginDto;
import com.example.caltrack.dto.loginResponseDto;
import com.example.caltrack.dto.registeruserDto;
import com.example.caltrack.dto.showuserDto;
import com.example.caltrack.entity.ProfileEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.UserAlreadyExistsException;
import com.example.caltrack.repository.UserRepository;
import com.example.caltrack.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate stringRedisTemplate;

    public showuserDto registerUser(registeruserDto dto) {
        if (userRepository.existsById(dto.getUsername())) {
            throw new UserAlreadyExistsException("Username already taken: " + dto.getUsername());
        }
        UserEntity user = new UserEntity();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword())); // ENCRYPT PASSWORD HERE

        ProfileEntity profile = new ProfileEntity();
        profile.setUser(user);
        user.setProfile(profile);

        UserEntity saveduser = userRepository.save(user);
        return new showuserDto(saveduser.getUsername());
    }

    public loginResponseDto loginUser(loginDto logindto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(logindto.getUsername(),logindto.getPassword())
        );

        String jwtToken=jwtService.generateJwtToken((UserDetails) Objects.requireNonNull(authentication.getPrincipal()));
        return new loginResponseDto(jwtToken);
    }

    public void logout(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return;
        }
        String token = authHeader.substring(7);
        try {
            long remainingMs = jwtService.getRemainingExpirationMs(token);
            if (remainingMs > 0) {
                stringRedisTemplate.opsForValue().set("blacklist:" + token, "revoked", remainingMs, TimeUnit.MILLISECONDS);
            }
        } catch (Exception ignored) {
            // If token is already invalid/expired, nothing to blacklist
        }
    }
}
