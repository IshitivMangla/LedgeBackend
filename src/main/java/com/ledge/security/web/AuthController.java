package com.ledge.security.web;

import com.ledge.security.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 160) String fullName,
            String phone,
            @NotBlank @Size(min = 8, max = 100) String password
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    @PostMapping("/register")
    public AuthService.AuthResponse register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest http
    ) {
        return authService.register(
                request.email(),
                request.fullName(),
                request.phone(),
                request.password(),
                http.getRemoteAddr(),
                http.getHeader("User-Agent")
        );
    }

    @PostMapping("/login")
    public AuthService.AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest http
    ) {
        return authService.login(
                request.email(),
                request.password(),
                http.getRemoteAddr(),
                http.getHeader("User-Agent")
        );
    }

    @PostMapping("/refresh")
    public AuthService.AuthResponse refresh(
            @Valid @RequestBody RefreshRequest request,
            HttpServletRequest http
    ) {
        return authService.refresh(
                request.refreshToken(),
                http.getRemoteAddr(),
                http.getHeader("User-Agent")
        );
    }

    @PostMapping("/logout")
    public void logout(@RequestBody(required = false) RefreshRequest request) {
        authService.logout(request != null ? request.refreshToken() : null);
    }

    @GetMapping("/me")
    public AuthService.AuthResponse me() {
        return authService.me();
    }
}
