package com.example.caltrack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class loginDto {
    @NotBlank(message = "Username or email is required")
    @Size(max=255)
    private String identifier;

    @NotBlank(message = "Password is required")
    @Size(max=72)
    private String password;
}