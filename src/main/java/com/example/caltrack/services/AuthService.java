package com.example.caltrack.services;

import com.example.caltrack.dto.*;
import com.example.caltrack.entity.ProfileEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.UserAlreadyExistsException;
import com.example.caltrack.repository.UserRepository;
import com.example.caltrack.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Duration OTP_TTL = Duration.ofMinutes(15);
    private static final String OTP_KEY_PREFIX = "otp:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate stringRedisTemplate;
    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;

    public record PendingRegistration(String username, String email, String encodedPassword) {}

    public void requestRegistrationOtp(registeruserDto dto) {
        String normalizedUsername = dto.getUsername().trim();
        String normalizedEmail = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new UserAlreadyExistsException("Username already taken: " + normalizedUsername);
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new UserAlreadyExistsException("Email already registered: " + normalizedEmail);
        }

        String otp = generateUniqueOtp();
        String encodedPassword = passwordEncoder.encode(dto.getPassword());
        PendingRegistration pending = new PendingRegistration(
                normalizedUsername,
                normalizedEmail,
                encodedPassword
        );

        String redisKey = OTP_KEY_PREFIX + otp;
        try {
            stringRedisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(pending), OTP_TTL);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to store OTP registration data", e);
        }

        try {
            sendOtpEmail(normalizedEmail, otp);
        } catch (Exception e) {
            stringRedisTemplate.delete(redisKey);
            throw new IllegalStateException("Failed to send verification email", e);
        }
    }

    @Transactional
    public showuserDto verifyRegistrationOtp(verifyOtpDto dto) {
        String otp = dto.getOtp().trim();
        String redisKey = OTP_KEY_PREFIX + otp;

        String rawJson = stringRedisTemplate.opsForValue().get(redisKey);
        if (rawJson == null) {
            throw new IllegalArgumentException("Invalid or expired OTP");
        }

        PendingRegistration pending;
        try {
            pending = objectMapper.readValue(rawJson, PendingRegistration.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read pending registration data", e);
        }

        // If email is provided in verifyOtpDto, verify it matches the pending registration
        if (dto.getEmail() != null && !dto.getEmail().isBlank()) {
            String requestedEmail = dto.getEmail().trim().toLowerCase();
            if (!pending.email().equalsIgnoreCase(requestedEmail)) {
                throw new IllegalArgumentException("OTP does not match the provided email");
            }
        }

        if (userRepository.existsByUsername(pending.username()) || userRepository.existsByEmailIgnoreCase(pending.email())) {
            stringRedisTemplate.delete(redisKey);
            throw new UserAlreadyExistsException("User already exists");
        }

        UserEntity user = new UserEntity();
        user.setUsername(pending.username());
        user.setEmail(pending.email());
        user.setPassword(pending.encodedPassword());

        ProfileEntity profile = new ProfileEntity();
        profile.setUser(user);
        user.setProfile(profile);

        UserEntity savedUser = userRepository.save(user);
        stringRedisTemplate.delete(redisKey);

        return new showuserDto(savedUser.getUsername());
    }

    private String generateUniqueOtp() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
            if (!Boolean.TRUE.equals(stringRedisTemplate.hasKey(OTP_KEY_PREFIX + candidate))) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique OTP right now. Please try again.");
    }

    private void sendOtpEmail(String toEmail, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("CalTrack Email Verification OTP");
        message.setText("Your CalTrack verification OTP is: " + otp + "\nThis OTP expires in 15 minutes.");
        mailSender.send(message);
    }

    public loginResponseDto loginUser(loginDto logindto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        logindto.getIdentifier().trim(),
                        logindto.getPassword()
                )
        );

        UserDetails principal = (UserDetails) Objects.requireNonNull(authentication.getPrincipal());
        String jwtToken = jwtService.generateJwtToken(principal);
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