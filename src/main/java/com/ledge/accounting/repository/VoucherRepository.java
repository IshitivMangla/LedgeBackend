package com.ledge.accounting.repository;

import com.ledge.accounting.domain.Voucher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {
    Optional<Voucher> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Voucher> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);
    Page<Voucher> findByCompanyIdAndFinancialYearIdOrderByVoucherDateDescIdDesc(Long companyId, Long fyId, Pageable pageable);
    List<Voucher> findByCompanyIdAndFinancialYearIdAndVoucherDateBetweenAndStatusOrderByVoucherDateAscIdAsc(
            Long companyId, Long fyId, LocalDate fromDate, LocalDate toDate, Voucher.Status status
    );
}
