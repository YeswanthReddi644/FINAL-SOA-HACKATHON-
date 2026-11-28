package com.driveease.user.config;

import com.driveease.user.model.Role;
import com.driveease.user.model.User;
import com.driveease.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Seeds demo accounts so the platform is usable immediately. Disable with app.seed.enabled=false. */
@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedUsers(UserRepository repo, PasswordEncoder encoder,
                                @Value("${app.seed.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) return;
            seed(repo, encoder, "admin", "admin@driveease.com", "Admin@123", Role.ADMIN);
            seed(repo, encoder, "customer1", "customer1@example.com", "Customer@123", Role.CUSTOMER);
        };
    }

    private static void seed(UserRepository repo, PasswordEncoder encoder, String username, String email,
                             String password, Role role) {
        if (repo.existsByUsername(username)) return;
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        repo.save(u);
    }
}
