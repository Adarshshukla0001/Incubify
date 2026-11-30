package com.its.backend.config;

import com.its.backend.enums.Role;
import com.its.backend.model.User;
import com.its.backend.repository.UserRepository;
import com.its.backend.service.Texts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin account from ADMIN_EMAIL / ADMIN_PASSWORD (environment or .env).
 * The password is never hard-coded and never logged. If the variables are missing, nothing is created.
 */
@Component
@Order(1)
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private static final int MIN_PASSWORD_LENGTH = 10;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeeder(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.admin.name:Super Admin}") String adminName,
                       @Value("${app.admin.email:}") String adminEmail,
                       @Value("${app.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        String email = Texts.normalizeEmail(Texts.clean(adminEmail));
        if (email == null || Texts.clean(adminPassword) == null) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD not set: no admin account was created. "
                    + "Set them in .env and restart if you need an admin.");
            return;
        }
        if (userRepository.existsByEmail(email)) {
            log.info("Admin account {} already exists, nothing to do.", email);
            return;
        }
        if (adminPassword.length() < MIN_PASSWORD_LENGTH) {
            log.error("ADMIN_PASSWORD must be at least {} characters. Admin account was NOT created.", MIN_PASSWORD_LENGTH);
            return;
        }
        User admin = User.builder()
                .name(adminName)
                .email(email)
                .password(passwordEncoder.encode(adminPassword))
                .role(Role.ADMIN)
                .status(true)
                .build();
        userRepository.save(admin);
        log.info("Admin account created for {}", email);   // note: the password is intentionally not logged
    }
}
