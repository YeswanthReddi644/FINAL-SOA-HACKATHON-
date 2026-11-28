package com.driveease.user.service;

import com.driveease.user.dto.Dtos.LoginRequest;
import com.driveease.user.dto.Dtos.LoginResponse;
import com.driveease.user.dto.Dtos.RegisterRequest;
import com.driveease.user.dto.Dtos.UserResponse;
import com.driveease.user.exception.ApiException;
import com.driveease.user.model.Role;
import com.driveease.user.model.User;
import com.driveease.user.repository.UserRepository;
import com.driveease.user.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    /** Public self-registration always creates a CUSTOMER; admins are seeded or promoted out-of-band. */
    public UserResponse register(RegisterRequest req) {
        if (users.existsByUsername(req.username())) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already taken");
        }
        if (users.existsByEmail(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        User u = new User();
        u.setUsername(req.username());
        u.setEmail(req.email());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(Role.CUSTOMER);
        return UserResponse.from(users.save(u));
    }

    public LoginResponse login(LoginRequest req) {
        User u = users.findByUsername(req.username())
                .filter(found -> encoder.matches(req.password(), found.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        String token = jwt.generate(u.getId(), u.getUsername(), u.getRole().name());
        return new LoginResponse(token, "Bearer", jwt.getExpirationSeconds(), u.getId(), u.getUsername(), u.getRole().name());
    }
}
