package com.its.backend.dto;

import com.its.backend.enums.Role;
import com.its.backend.model.User;

import java.time.LocalDateTime;
import java.util.UUID;

/** Safe view of a user: there is deliberately NO password field here. */
public record UserDto(UUID id, String name, String email, Role role, boolean status,
                      String phone, String profilePicture, LocalDateTime createdAt) {

    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isStatus(),
                u.getPhone(), u.getProfilePicture(), u.getCreatedAt());
    }
}
