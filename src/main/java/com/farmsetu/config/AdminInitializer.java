package com.farmsetu.config;

import com.farmsetu.entity.User;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Creates the first administrator when the database has none. There is no public admin
 * registration. If farmsetu.admin.password (ADMIN_PASSWORD) is empty, a random password is
 * generated and printed once in the console.
 */
@Component
public class AdminInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Value("${farmsetu.admin.mobile}")
    private String mobile;
    @Value("${farmsetu.admin.name}")
    private String name;
    @Value("${farmsetu.admin.password:}")
    private String password;

    public AdminInitializer(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (!users.findByRoleOrderByCreatedAtDesc(Role.ADMIN).isEmpty()) {
            return;
        }
        if (users.existsByMobile(mobile)) {
            log.warn("Cannot create the admin: mobile {} is already used by a non-admin account.", mobile);
            return;
        }
        boolean generated = password == null || password.isBlank();
        String raw = generated ? randomPassword() : password;
        User admin = new User();
        admin.setFullName(name);
        admin.setMobile(mobile);
        admin.setPasswordHash(encoder.encode(raw));
        admin.setRole(Role.ADMIN);
        users.save(admin);
        if (generated) {
            log.warn("""

                    ==================================================================
                      FIRST ADMIN CREATED
                      Login (mobile): {}
                      Password      : {}
                      Save this now - it will not be shown again. Change it after login.
                    ==================================================================
                    """, mobile, raw);
        } else {
            log.info("First admin created with mobile {}", mobile);
        }
    }

    private static String randomPassword() {
        SecureRandom rnd = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            sb.append(ALPHABET.charAt(rnd.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
