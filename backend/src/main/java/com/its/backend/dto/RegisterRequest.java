package com.its.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Name is required") @Size(max = 120, message = "Name must be at most 120 characters") String name,
        @NotBlank(message = "Email is required") @Email(message = "Email is not valid") @Size(max = 254) String email,
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password,
        @Size(max = 30, message = "Phone must be at most 30 characters") String phone) {
}
