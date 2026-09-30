package com.example.caltrack.controller;

import com.example.caltrack.dto.ProfileResponseDto;
import com.example.caltrack.dto.ProfileUpdateDto;
import com.example.caltrack.services.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ResponseEntity<ProfileResponseDto> getProfile(Principal principal) {
        return ResponseEntity.ok(profileService.getProfile(principal.getName()));
    }

    @PutMapping
    public ResponseEntity<ProfileResponseDto> updateProfileFull(
            Principal principal,
            @Valid @RequestBody ProfileUpdateDto dto) {
        return ResponseEntity.ok(profileService.updateProfilePut(principal.getName(), dto));
    }

    @PatchMapping
    public ResponseEntity<ProfileResponseDto> updateProfilePartial(
            Principal principal,
            @Valid @RequestBody ProfileUpdateDto dto) {
        return ResponseEntity.ok(profileService.updateProfilePatch(principal.getName(), dto));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(Principal principal) {
        profileService.deleteUser(principal.getName());
        return ResponseEntity.noContent().build();
    }
}