package com.ledge.operations.repository;

import com.ledge.operations.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    List<Employee> findByCompanyIdAndActiveTrueOrderByFullNameAsc(Long companyId);
    Optional<Employee> findByIdAndCompanyId(Long id, Long companyId);
}
