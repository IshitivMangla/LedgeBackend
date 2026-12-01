package com.ledge.security.service;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.security.domain.LoginHistory;
import com.ledge.security.domain.RefreshToken;
import com.ledge.security.domain.User;
import com.ledge.security.domain.UserCompanyRole;
import com.ledge.security.jwt.JwtService;
import com.ledge.security.repository.LoginHistoryRepository;
import com.ledge.security.repository.RefreshTokenRepository;
import com.ledge.security.repository.UserCompanyRoleRepository;
import com.ledge.security.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final UserCompanyRoleRepository userCompanyRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            LoginHistoryRepository loginHistoryRepository,
            UserCompanyRoleRepository userCompanyRoleRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.userCompanyRoleRepository = userCompanyRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public record CompanyMembershipView(Long companyId, String roleCode, String roleName, Long branchId) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            Long userId,
            String email,
            String fullName,
            List<CompanyMembershipView> memberships
    ) {}

    @Transactional
    public AuthResponse register(String email, String fullName, String phone, String password, String ip, String ua) {
        String normalized = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalized)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email is already registered");
        }
        User user = new User();
        user.setEmail(normalized);
        user.setFullName(fullName.trim());
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(password));
        user = userRepository.save(user);

        recordLogin(user.getId(), normalized, true, ip, ua, null);
        return buildAuthResponse(user, ip, ua);
    }

    @Transactional
    public AuthResponse login(String email, String password, String ip, String ua) {
        String normalized = email.trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalized).orElse(null);
        if (user == null) {
            recordLogin(null, normalized, false, ip, ua, "Unknown user");
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        if (!user.isActive()) {
            recordLogin(user.getId(), normalized, false, ip, ua, "Account inactive");
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "Account is deactivated");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            recordLogin(user.getId(), normalized, false, ip, ua, "Account temporarily locked");
            throw new BusinessException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Too many failed attempts. Try again later.");
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(Instant.now().plus(15, ChronoUnit.MINUTES));
            }
            userRepository.save(user);
            recordLogin(user.getId(), normalized, false, ip, ua, "Wrong password");
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        recordLogin(user.getId(), normalized, true, ip, ua, null);
        return buildAuthResponse(user, ip, ua);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken, String ip, String ua) {
        String hash = jwtService.hashToken(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH", "Invalid refresh token"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "EXPIRED_REFRESH", "Refresh token expired or revoked");
        }

        String nextRaw = jwtService.generateOpaqueRefreshToken();
        String nextHash = jwtService.hashToken(nextRaw);
        existing.setRevoked(true);
        existing.setReplacedByHash(nextHash);
        refreshTokenRepository.save(existing);

        RefreshToken next = new RefreshToken();
        next.setUser(existing.getUser());
        next.setTokenHash(nextHash);
        next.setExpiresAt(jwtService.refreshExpiryInstant());
        next.setIpAddress(ip);
        next.setDeviceInfo(ua);
        refreshTokenRepository.save(next);

        User user = existing.getUser();
        return new AuthResponse(
                jwtService.issueAccessToken(user.getId(), user.getEmail()),
                nextRaw,
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                loadMemberships(user.getId())
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(jwtService.hashToken(rawRefreshToken))
                .ifPresent(rt -> {
                    rt.setRevoked(true);
                    refreshTokenRepository.save(rt);
                });
    }

    @Transactional(readOnly = true)
    public AuthResponse me() {
        TenantContext ctx = TenantContextHolder.get();
        if (ctx == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Not authenticated");
        }
        User user = userRepository.findById(ctx.userId())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User not found"));
        return new AuthResponse(
                null,
                null,
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                loadMemberships(user.getId())
        );
    }

    private AuthResponse buildAuthResponse(User user, String ip, String ua) {
        String rawRefresh = jwtService.generateOpaqueRefreshToken();
        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setTokenHash(jwtService.hashToken(rawRefresh));
        rt.setExpiresAt(jwtService.refreshExpiryInstant());
        rt.setIpAddress(ip);
        rt.setDeviceInfo(ua);
        refreshTokenRepository.save(rt);

        return new AuthResponse(
                jwtService.issueAccessToken(user.getId(), user.getEmail()),
                rawRefresh,
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                loadMemberships(user.getId())
        );
    }

    private List<CompanyMembershipView> loadMemberships(Long userId) {
        return userCompanyRoleRepository.findByUserIdAndActiveTrue(userId).stream()
                .map(ucr -> new CompanyMembershipView(
                        ucr.getCompanyId(),
                        ucr.getRole().getCode(),
                        ucr.getRole().getName(),
                        ucr.getBranchId()
                ))
                .toList();
    }

    private void recordLogin(Long userId, String email, boolean success, String ip, String ua, String reason) {
        LoginHistory history = new LoginHistory();
        history.setUserId(userId);
        history.setEmail(email);
        history.setSuccess(success);
        history.setIpAddress(ip);
        history.setUserAgent(ua != null && ua.length() > 250 ? ua.substring(0, 250) : ua);
        history.setFailureReason(reason);
        loginHistoryRepository.save(history);
    }
}
