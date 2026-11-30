package com.its.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** All fields optional: only the ones that are sent (and not blank) are changed. */
public record UpdateProfileRequest(
        @Size(max = 120, message = "Name must be at most 120 characters") String name,
        @Email(message = "Email is not valid") @Size(max = 254) String email,
        @Pattern(regexp = "^$|^.{8,72}$", message = "Password must be 8 to 72 characters") String password,
        @Size(max = 30, message = "Phone must be at most 30 characters") String phone,
        String profilePicture) {
}
