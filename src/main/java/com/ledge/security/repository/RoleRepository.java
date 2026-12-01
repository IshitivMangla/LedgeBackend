package com.ledge.security.repository;

import com.ledge.security.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByCodeAndCompanyIdIsNull(String code);
    Optional<Role> findByCodeAndCompanyId(String code, Long companyId);

    @Query("SELECT r FROM Role r WHERE r.companyId IS NULL OR r.companyId = :companyId ORDER BY r.systemRole DESC, r.name ASC")
    List<Role> findAvailableForCompany(Long companyId);
}
