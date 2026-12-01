package com.ledge.accounting.repository;

import com.ledge.accounting.domain.VoucherType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VoucherTypeRepository extends JpaRepository<VoucherType, Long> {
    List<VoucherType> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<VoucherType> findByCompanyIdAndCode(Long companyId, String code);
    Optional<VoucherType> findByIdAndCompanyId(Long id, Long companyId);
}
