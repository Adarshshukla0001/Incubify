package com.its.backend.controller;

import com.its.backend.dto.AdminUpdateUserRequest;
import com.its.backend.dto.AuthResponse;
import com.its.backend.dto.LoginRequest;
import com.its.backend.dto.RegisterRequest;
import com.its.backend.dto.UpdateProfileRequest;
import com.its.backend.dto.UserDto;
import com.its.backend.enums.Role;
import com.its.backend.security.AuthUser;
import com.its.backend.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    // ----- public: register & login -----

    @PostMapping("/client/register")
    public ResponseEntity<UserDto> registerClient(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request, Role.CLIENT));
    }

    @PostMapping("/partner/register")
    public ResponseEntity<UserDto> registerPartner(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request, Role.PARTNER));
    }

    @PostMapping("/client/login")
    public AuthResponse clientLogin(@Valid @RequestBody LoginRequest request) {
        return service.login(request, Role.CLIENT);
    }

    @PostMapping("/partner/login")
    public AuthResponse partnerLogin(@Valid @RequestBody LoginRequest request) {
        return service.login(request, Role.PARTNER);
    }

    @PostMapping("/admin/login")
    public AuthResponse adminLogin(@Valid @RequestBody LoginRequest request) {
        return service.login(request, Role.ADMIN);
    }

    // ----- any logged-in user -----

    @GetMapping("/me")
    public UserDto getCurrentUser(@AuthenticationPrincipal AuthUser me) {
        return service.getCurrentUser(me);
    }

    @PutMapping("/me")
    public UserDto updateCurrentUser(@AuthenticationPrincipal AuthUser me,
                                     @Valid @RequestBody UpdateProfileRequest request) {
        return service.updateCurrentUser(me, request);
    }

    @GetMapping("/{id}")
    public UserDto getUserById(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return service.getUserByIdAuthorized(id, me);
    }

    // ----- admin only -----

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserDto> getAllUsers() {
        return service.getAllUsers();
    }

    @GetMapping("/role/{role}")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserDto> getUsersByRole(@PathVariable Role role) {
        return service.getUsersByRole(role);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDto updateUserByAdmin(@PathVariable UUID id, @Valid @RequestBody AdminUpdateUserRequest request) {
        return service.updateUserByAdmin(id, request);
    }

    @PatchMapping("/{id}/status/{status}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDto updateUserStatus(@PathVariable UUID id, @PathVariable boolean status,
                                    @AuthenticationPrincipal AuthUser me) {
        return service.updateUserStatus(id, status, me);
    }
}
