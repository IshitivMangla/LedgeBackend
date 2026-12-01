package com.ledge.party.repository;

import com.ledge.party.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<Customer> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
