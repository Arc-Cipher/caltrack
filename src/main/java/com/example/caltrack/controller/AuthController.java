package com.example.caltrack.controller;

import com.example.caltrack.dto.*;
import com.example.caltrack.services.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register/request-otp")
    public ResponseEntity<String> requestOtp(@Valid @RequestBody registeruserDto registeruserdto,
                                             HttpServletRequest request) {
        authService.requestRegistrationOtp(registeruserdto, request.getRemoteAddr());
        return ResponseEntity.ok("OTP will be sent to your email shortly. Valid for 15 minutes.");
    }

    @PostMapping("/register/verify-otp")
    public ResponseEntity<showuserDto> verifyOtp(@Valid @RequestBody verifyOtpDto verifyotpdto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.verifyRegistrationOtp(verifyotpdto));
    }

    @PostMapping("/login")
    public ResponseEntity<loginResponseDto> login(@Valid @RequestBody loginDto logindto,
                                                  HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(authService.loginUser(logindto, request.getRemoteAddr()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        authService.logout(authHeader);
        return ResponseEntity.ok().build();
    }
}