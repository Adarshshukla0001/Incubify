package com.its.backend.model;

import com.its.backend.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** "users" (not "user", which is a reserved word in PostgreSQL). */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "email", nullable = false, length = 254, unique = true)
    private String email;

    /** BCrypt hash. Never exposed through a DTO. */
    @Column(name = "password", nullable = false, length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    /** true = active, false = deactivated by an admin. */
    @Column(name = "status", nullable = false)
    private boolean status;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "profile_picture", columnDefinition = "text")
    private String profilePicture;
}
