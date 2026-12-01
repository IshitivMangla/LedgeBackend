package com.ledge.security.jwt;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.security.domain.Permission;
import com.ledge.security.domain.UserCompanyRole;
import com.ledge.security.repository.UserCompanyRoleRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserCompanyRoleRepository userCompanyRoleRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserCompanyRoleRepository userCompanyRoleRepository
    ) {
        this.jwtService = jwtService;
        this.userCompanyRoleRepository = userCompanyRoleRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                Claims claims = jwtService.parseAccessToken(token);
                Long userId = Long.valueOf(claims.getSubject());
                String email = claims.get("email", String.class);

                Long companyId = parseLongHeader(request.getHeader("X-Company-Id"));
                Long branchId = parseLongHeader(request.getHeader("X-Branch-Id"));
                Long fyId = parseLongHeader(request.getHeader("X-Financial-Year-Id"));

                Set<String> permissions = new HashSet<>();
                if (companyId != null) {
                    List<UserCompanyRole> memberships =
                            userCompanyRoleRepository.findByUserIdAndCompanyIdAndActiveTrue(userId, companyId);
                    if (memberships.isEmpty()) {
                        writeForbidden(response, "No access to company " + companyId);
                        return;
                    }
                    for (UserCompanyRole ucr : memberships) {
                        if (ucr.getBranchId() != null && branchId != null && !ucr.getBranchId().equals(branchId)) {
                            continue;
                        }
                        permissions.add("ROLE_" + ucr.getRole().getCode());
                        for (Permission p : ucr.getRole().getPermissions()) {
                            permissions.add(p.getCode());
                        }
                    }
                    if (permissions.isEmpty()) {
                        writeForbidden(response, "No access to selected branch");
                        return;
                    }
                }

                List<SimpleGrantedAuthority> authorities = permissions.stream()
                        .map(SimpleGrantedAuthority::new)
                        .toList();

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(email, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
                TenantContextHolder.set(new TenantContext(
                        userId, email, companyId, branchId, fyId, Set.copyOf(permissions)
                ));
            }
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            TenantContextHolder.clear();
            filterChain.doFilter(request, response);
        } finally {
            TenantContextHolder.clear();
        }
    }

    private void writeForbidden(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":403,\"code\":\"ACCESS_DENIED\",\"message\":\"" + message + "\"}");
        response.getWriter().flush();
    }

    private Long parseLongHeader(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
