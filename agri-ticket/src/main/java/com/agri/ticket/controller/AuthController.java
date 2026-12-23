package com.agri.ticket.controller;

import com.agri.ticket.common.Result;
import com.agri.ticket.dto.LoginRequest;
import com.agri.ticket.dto.LoginResponse;
import com.agri.ticket.dto.RegisterRequest;
import com.agri.ticket.dto.UserDTO;
import com.agri.ticket.security.UserContext;
import com.agri.ticket.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<UserDTO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @GetMapping("/me")
    public Result<UserDTO> me() {
        return Result.success(authService.me(UserContext.getRequired().id()));
    }
}
