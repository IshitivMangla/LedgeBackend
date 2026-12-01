package com.ledge.company.repository;

import com.ledge.company.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    boolean existsByCodeIgnoreCase(String code);
    List<Company> findByIdInAndArchivedFalseOrderByNameAsc(List<Long> ids);
}
