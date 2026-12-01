package com.ledge.accounting.repository;

import com.ledge.accounting.domain.BillAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BillAllocationRepository extends JpaRepository<BillAllocation, Long> {
    List<BillAllocation> findByCompanyIdAndLedgerIdOrderByIdAsc(Long companyId, Long ledgerId);
}
