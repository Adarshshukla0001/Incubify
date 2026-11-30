package com.its.backend.dto;

import com.its.backend.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUpdateUserRequest(
        @Size(max = 120, message = "Name must be at most 120 characters") String name,
        @Email(message = "Email is not valid") @Size(max = 254) String email,
        Role role,
        @Pattern(regexp = "^$|^.{8,72}$", message = "Password must be 8 to 72 characters") String password) {
}
