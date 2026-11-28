package com.driveease.user.controller;

import com.driveease.user.dto.Dtos.LoginRequest;
import com.driveease.user.dto.Dtos.LoginResponse;
import com.driveease.user.dto.Dtos.RegisterRequest;
import com.driveease.user.dto.Dtos.UserResponse;
import com.driveease.user.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }
}
