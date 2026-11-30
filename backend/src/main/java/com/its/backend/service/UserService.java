package com.its.backend.service;

import com.its.backend.dto.AdminUpdateUserRequest;
import com.its.backend.dto.AuthResponse;
import com.its.backend.dto.LoginRequest;
import com.its.backend.dto.RegisterRequest;
import com.its.backend.dto.UpdateProfileRequest;
import com.its.backend.dto.UserDto;
import com.its.backend.enums.Role;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.exception.UnauthorizedException;
import com.its.backend.model.User;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRequestRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.security.AuthUser;
import com.its.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final CenterRequestRepository requestRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    // ---------- register / login ----------

    /** Public registration can only create CLIENT or PARTNER accounts (never ADMIN). */
    @Transactional
    public UserDto register(RegisterRequest request, Role role) {
        if (role == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be registered");
        }
        String email = Texts.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists");
        }
        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .status(true)
                .phone(Texts.clean(request.phone()))
                .build();
        return UserDto.from(userRepository.save(user));
    }

    /** Same generic error for unknown email, wrong password and wrong portal, so attackers learn nothing. */
    public AuthResponse login(LoginRequest request, Role expectedRole) {
        Optional<User> found = userRepository.findByEmail(Texts.normalizeEmail(request.email()));
        if (found.isEmpty()
                || found.get().getRole() != expectedRole
                || !passwordEncoder.matches(request.password(), found.get().getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        User user = found.get();
        if (!user.isStatus()) {
            throw new ForbiddenException("Your account has been deactivated. Please contact support.");
        }
        return new AuthResponse(jwtService.generateToken(user), "Bearer",
                jwtService.getExpirationMs() / 1000, UserDto.from(user));
    }

    // ---------- current user ----------

    public UserDto getCurrentUser(AuthUser me) {
        return UserDto.from(loadUser(me.id()));
    }

    @Transactional
    public UserDto updateCurrentUser(AuthUser me, UpdateProfileRequest request) {
        User user = loadUser(me.id());

        String name = Texts.clean(request.name());
        if (name != null) {
            user.setName(name);
        }
        applyEmail(user, request.email());
        if (Texts.clean(request.password()) != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        if (request.phone() != null) {
            user.setPhone(Texts.clean(request.phone()));
        }
        if (request.profilePicture() != null) {
            user.setProfilePicture(Texts.clean(request.profilePicture()));
        }
        return UserDto.from(userRepository.save(user));
    }

    // ---------- admin ----------

    public List<UserDto> getAllUsers() {
        return userRepository.findAll().stream().map(UserDto::from).toList();
    }

    public List<UserDto> getUsersByRole(Role role) {
        return userRepository.findByRole(role).stream().map(UserDto::from).toList();
    }

    @Transactional
    public UserDto updateUserByAdmin(UUID id, AdminUpdateUserRequest request) {
        User user = loadUser(id);

        String name = Texts.clean(request.name());
        if (name != null) {
            user.setName(name);
        }
        applyEmail(user, request.email());

        if (request.role() != null && request.role() != user.getRole()) {
            if (user.getRole() == Role.ADMIN) {
                throw new BadRequestException("The role of an admin account cannot be changed");
            }
            if (request.role() == Role.ADMIN) {
                throw new BadRequestException("Users cannot be promoted to ADMIN here");
            }
            user.setRole(request.role());
        }
        if (Texts.clean(request.password()) != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        return UserDto.from(userRepository.save(user));
    }

    @Transactional
    public UserDto updateUserStatus(UUID id, boolean status, AuthUser me) {
        if (id.equals(me.id())) {
            throw new BadRequestException("You cannot change the status of your own account");
        }
        User user = loadUser(id);
        user.setStatus(status);
        return UserDto.from(userRepository.save(user));
    }

    /**
     * Who may read another user's profile:
     * admin = anyone; yourself; a partner = only clients who applied to / booked one of the partner's centers.
     */
    public UserDto getUserByIdAuthorized(UUID id, AuthUser me) {
        User target = loadUser(id);
        boolean allowed = me.isAdmin()
                || me.id().equals(target.getId())
                || (me.isPartner() && (requestRepository.existsByClient_IdAndCenter_Owner_Id(target.getId(), me.id())
                || bookingRepository.existsByClient_IdAndCenter_Owner_Id(target.getId(), me.id())));
        if (!allowed) {
            throw new ForbiddenException("You are not allowed to view this user");
        }
        return UserDto.from(target);
    }

    // ---------- helpers ----------

    private User loadUser(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void applyEmail(User user, String rawEmail) {
        String email = Texts.normalizeEmail(Texts.clean(rawEmail));
        if (email != null && !email.equals(user.getEmail())) {
            if (userRepository.existsByEmail(email)) {
                throw new ConflictException("Email already exists");
            }
            user.setEmail(email);
        }
    }
}
