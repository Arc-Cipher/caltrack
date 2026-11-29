package com.example.caltrack.controller;

import com.example.caltrack.dto.loginDto;
import com.example.caltrack.dto.loginResponseDto;
import com.example.caltrack.dto.registeruserDto;
import com.example.caltrack.dto.showuserDto;
import com.example.caltrack.services.AuthService;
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

    @PostMapping("/register")
    public ResponseEntity<showuserDto> register(@Valid @RequestBody registeruserDto registeruserdto){
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerUser(registeruserdto));
    }

    @PostMapping("/login")
    public ResponseEntity<loginResponseDto> login(@Valid @RequestBody loginDto logindto){
        return ResponseEntity.status(HttpStatus.OK).body(authService.loginUser(logindto));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(value = "Authorization", required = false) String authHeader){
        authService.logout(authHeader);
        return ResponseEntity.ok().build();
    }
}
