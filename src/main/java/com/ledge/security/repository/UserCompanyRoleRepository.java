package com.ledge.security.repository;

import com.ledge.security.domain.UserCompanyRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserCompanyRoleRepository extends JpaRepository<UserCompanyRole, Long> {
    List<UserCompanyRole> findByUserIdAndActiveTrue(Long userId);
    List<UserCompanyRole> findByUserIdAndCompanyIdAndActiveTrue(Long userId, Long companyId);
    List<UserCompanyRole> findByCompanyIdAndActiveTrue(Long companyId);
    boolean existsByUserIdAndCompanyIdAndActiveTrue(Long userId, Long companyId);
}
