package com.ledge.accounting.repository;

import com.ledge.accounting.domain.VoucherNumberSeries;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface VoucherNumberSeriesRepository extends JpaRepository<VoucherNumberSeries, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM VoucherNumberSeries s WHERE s.companyId = :companyId AND s.financialYearId = :fyId AND s.voucherTypeId = :voucherTypeId")
    Optional<VoucherNumberSeries> findForUpdate(Long companyId, Long fyId, Long voucherTypeId);
}
