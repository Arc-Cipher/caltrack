package com.example.caltrack.services;

import com.example.caltrack.dto.*;
import com.example.caltrack.entity.ProfileEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.TooManyRequestsException;
import com.example.caltrack.exception.UserAlreadyExistsException;
import com.example.caltrack.repository.UserRepository;
import com.example.caltrack.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthService {

    // ---- OTP / registration settings ----
    private static final Duration OTP_TTL = Duration.ofMinutes(15);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final Duration IP_WINDOW = Duration.ofHours(1);
    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final int MAX_OTP_REQUESTS_PER_IP = 10; // per IP_WINDOW

    // ---- Redis key prefixes (all keyed by email, never by OTP) ----
    private static final String PENDING_PREFIX = "reg:";
    private static final String ATTEMPTS_PREFIX = "reg-attempts:";
    private static final String COOLDOWN_PREFIX = "reg-cooldown:";
    private static final String IP_PREFIX = "reg-ip:";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int MAX_LOGIN_FAILURES_PER_IP = 20;
    private static final Duration LOGIN_LOCK = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate stringRedisTemplate;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    public record PendingRegistration(String username, String email, String encodedPassword, String otp) {}

    // =====================================================================
    // STEP 1: request OTP
    // =====================================================================
    public void requestRegistrationOtp(registeruserDto dto, String clientIp) {
        enforceIpLimit(clientIp);

        String normalizedUsername = dto.getUsername().trim().toLowerCase();
        String normalizedEmail = dto.getEmail().trim();

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new UserAlreadyExistsException("Username already taken: " + normalizedUsername);
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new UserAlreadyExistsException("Email already registered: " + normalizedEmail);
        }

        // Per-email resend cooldown (atomic: only one request wins per window)
        String cooldownKey = COOLDOWN_PREFIX + normalizedEmail;
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(cooldownKey, "1", RESEND_COOLDOWN);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new TooManyRequestsException("Please wait a minute before requesting another OTP.");
        }

        String otp = generateOtp();
        PendingRegistration pending = new PendingRegistration(
                normalizedUsername,
                normalizedEmail,
                passwordEncoder.encode(dto.getPassword()),
                otp
        );

        try {
            // Keyed by email: a new request overwrites the previous pending registration
            stringRedisTemplate.opsForValue().set(
                    PENDING_PREFIX + normalizedEmail,
                    objectMapper.writeValueAsString(pending),
                    OTP_TTL
            );
            stringRedisTemplate.delete(ATTEMPTS_PREFIX + normalizedEmail);
        } catch (Exception e) {
            stringRedisTemplate.delete(cooldownKey);
            throw new IllegalStateException("Failed to store registration data", e);
        }

        // Async: returns immediately, failures are logged inside EmailService
        emailService.sendOtpEmail(normalizedEmail, otp);
    }

    // =====================================================================
    // STEP 2: verify OTP and create the user
    // =====================================================================
    @Transactional
    public showuserDto verifyRegistrationOtp(verifyOtpDto dto) {
        String email = dto.getEmail().trim().toLowerCase();
        String otp = dto.getOtp().trim();
        String pendingKey = PENDING_PREFIX + email;
        String attemptsKey = ATTEMPTS_PREFIX + email;

        String rawJson = stringRedisTemplate.opsForValue().get(pendingKey);
        if (rawJson == null) {
            throw new IllegalArgumentException("Invalid or expired OTP");
        }

        // Count this attempt BEFORE comparing, so wrong guesses are always counted
        long attempts = incrementWithTtl(attemptsKey, OTP_TTL);
        if (attempts > MAX_VERIFY_ATTEMPTS) {
            stringRedisTemplate.delete(pendingKey);
            throw new TooManyRequestsException("Too many incorrect attempts. Please request a new OTP.");
        }

        PendingRegistration pending;
        try {
            pending = objectMapper.readValue(rawJson, PendingRegistration.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read pending registration data", e);
        }

        // Constant-time comparison
        boolean otpMatches = MessageDigest.isEqual(
                pending.otp().getBytes(StandardCharsets.UTF_8),
                otp.getBytes(StandardCharsets.UTF_8)
        );
        if (!otpMatches) {
            throw new IllegalArgumentException("Invalid or expired OTP");
        }

        if (userRepository.existsByUsername(pending.username())
                || userRepository.existsByEmailIgnoreCase(pending.email())) {
            clearPending(pendingKey, attemptsKey);
            throw new UserAlreadyExistsException("User already exists");
        }

        UserEntity user = new UserEntity();
        user.setUsername(pending.username());
        user.setEmail(pending.email());
        user.setPassword(pending.encodedPassword());

        ProfileEntity profile = new ProfileEntity();
        profile.setUser(user);
        user.setProfile(profile);

        UserEntity savedUser;
        try {
            // saveAndFlush so a unique-constraint violation surfaces here, not at commit time
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Lost a race with another registration for the same username/email
            clearPending(pendingKey, attemptsKey);
            throw new UserAlreadyExistsException("User already exists");
        }

        clearPending(pendingKey, attemptsKey);
        return new showuserDto(savedUser.getUsername());
    }

    // =====================================================================
    // Login / logout (unchanged)
    // =====================================================================
    public loginResponseDto loginUser(loginDto logindto, String clientIp) {
        String identifier = logindto.getIdentifier().trim().toLowerCase();
        String pairKey = "login-fail:" + clientIp + ":" + identifier;
        String ipKey = "login-fail-ip:" + clientIp;

        if (readCount(pairKey) >= MAX_LOGIN_FAILURES || readCount(ipKey) >= MAX_LOGIN_FAILURES_PER_IP) {
            throw new TooManyRequestsException("Too many failed login attempts. Try again later.");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(logindto.getIdentifier().trim(), logindto.getPassword()));
            stringRedisTemplate.delete(pairKey);
            UserDetails principal = (UserDetails) Objects.requireNonNull(authentication.getPrincipal());
            return new loginResponseDto(jwtService.generateJwtToken(principal));
        } catch (AuthenticationException e) {
            incrementWithTtl(pairKey, LOGIN_LOCK);
            incrementWithTtl(ipKey, LOGIN_LOCK);
            throw e;
        }
    }
    //Helper in login
    private long readCount(String key) {
        String v = stringRedisTemplate.opsForValue().get(key);
        return v == null ? 0 : Long.parseLong(v);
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

    // =====================================================================
    // Helpers
    // =====================================================================
    private String generateOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    private void enforceIpLimit(String clientIp) {
        long count = incrementWithTtl(IP_PREFIX + clientIp, IP_WINDOW);
        if (count > MAX_OTP_REQUESTS_PER_IP) {
            throw new TooManyRequestsException("Too many requests. Please try again later.");
        }
    }

    /**
     * INCR a counter and make sure it always has a TTL, even if an earlier
     * expire() call was lost (prevents a counter that never resets).
     */
    private long incrementWithTtl(String key, Duration ttl) {
        Long count = stringRedisTemplate.opsForValue().increment(key);
        Long remaining = stringRedisTemplate.getExpire(key);
        if (remaining == null || remaining < 0) {
            stringRedisTemplate.expire(key, ttl);
        }
        return count == null ? 0 : count;
    }

    private void clearPending(String pendingKey, String attemptsKey) {
        stringRedisTemplate.delete(pendingKey);
        stringRedisTemplate.delete(attemptsKey);
    }
}