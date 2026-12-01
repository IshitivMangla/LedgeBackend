package com.ledge.security.web;

import com.ledge.audit.service.AuditService;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.security.domain.Permission;
import com.ledge.security.domain.Role;
import com.ledge.security.domain.User;
import com.ledge.security.domain.UserCompanyRole;
import com.ledge.security.repository.PermissionRepository;
import com.ledge.security.repository.RoleRepository;
import com.ledge.security.repository.UserCompanyRoleRepository;
import com.ledge.security.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class UserAdminController {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserCompanyRoleRepository userCompanyRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserAdminController(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserCompanyRoleRepository userCompanyRoleRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userCompanyRoleRepository = userCompanyRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public record CompanyUserView(
            Long membershipId,
            Long userId,
            String email,
            String fullName,
            String roleCode,
            String roleName,
            Long branchId,
            BigDecimal maxVoucherAmount,
            boolean active
    ) {}

    public record InviteUserRequest(
            @NotBlank @Email String email,
            @NotBlank String fullName,
            String temporaryPassword,
            @NotNull Long roleId,
            Long branchId,
            BigDecimal maxVoucherAmount
    ) {}

    public record CreateRoleRequest(
            @NotBlank String code,
            @NotBlank String name,
            String description,
            @NotEmpty List<String> permissionCodes
    ) {}

    @GetMapping("/users")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional(readOnly = true)
    public List<CompanyUserView> listCompanyUsers() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return userCompanyRoleRepository.findByCompanyIdAndActiveTrue(companyId).stream()
                .map(ucr -> new CompanyUserView(
                        ucr.getId(),
                        ucr.getUser().getId(),
                        ucr.getUser().getEmail(),
                        ucr.getUser().getFullName(),
                        ucr.getRole().getCode(),
                        ucr.getRole().getName(),
                        ucr.getBranchId(),
                        ucr.getMaxVoucherAmount(),
                        ucr.isActive()
                ))
                .toList();
    }

    @PostMapping("/users")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional
    public CompanyUserView addUserToCompany(@Valid @RequestBody InviteUserRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        String email = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            if (req.temporaryPassword() == null || req.temporaryPassword().length() < 8) {
                throw new BusinessException("Temporary password (>= 8 chars) required for new user");
            }
            User created = new User();
            created.setEmail(email);
            created.setFullName(req.fullName().trim());
            created.setPasswordHash(passwordEncoder.encode(req.temporaryPassword()));
            return userRepository.save(created);
        });

        Role role = roleRepository.findById(req.roleId())
                .filter(r -> r.getCompanyId() == null || r.getCompanyId().equals(companyId))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "ROLE_NOT_FOUND", "Role not found"));

        UserCompanyRole ucr = new UserCompanyRole();
        ucr.setUser(user);
        ucr.setCompanyId(companyId);
        ucr.setRole(role);
        ucr.setBranchId(req.branchId());
        ucr.setMaxVoucherAmount(req.maxVoucherAmount());
        ucr = userCompanyRoleRepository.save(ucr);

        auditService.log(companyId, "ADMIN", "UserCompanyRole", ucr.getId(), "ASSIGN_ROLE",
                "Assigned role " + role.getCode() + " to " + user.getEmail(), null, null);

        return new CompanyUserView(
                ucr.getId(), user.getId(), user.getEmail(), user.getFullName(),
                role.getCode(), role.getName(), ucr.getBranchId(), ucr.getMaxVoucherAmount(), ucr.isActive()
        );
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public List<Role> listRoles() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return roleRepository.findAvailableForCompany(companyId);
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public List<Permission> listPermissions() {
        return permissionRepository.findAll();
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional
    public Role createCustomRole(@Valid @RequestBody CreateRoleRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        String code = req.code().trim().toUpperCase();
        if (roleRepository.findByCodeAndCompanyId(code, companyId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "ROLE_EXISTS", "Role code already exists in company");
        }
        Role role = new Role();
        role.setCompanyId(companyId);
        role.setCode(code);
        role.setName(req.name().trim());
        role.setDescription(req.description());
        role.setSystemRole(false);
        role.setPermissions(new HashSet<>(permissionRepository.findByCodeIn(req.permissionCodes())));
        role = roleRepository.save(role);
        auditService.log(companyId, "ADMIN", "Role", role.getId(), "CREATE", "Created custom role " + code, null, role);
        return role;
    }
}
