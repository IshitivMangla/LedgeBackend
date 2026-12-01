package com.ledge.accounting.repository;

import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.domain.VoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface VoucherLineRepository extends JpaRepository<VoucherLine, Long> {
    boolean existsByCompanyIdAndLedgerId(Long companyId, Long ledgerId);

    @Query("""
            SELECT vl FROM VoucherLine vl
            JOIN FETCH vl.voucher v
            WHERE vl.companyId = :companyId
              AND v.financialYearId = :fyId
              AND v.status IN :statuses
              AND v.voucherDate <= :asOfDate
            ORDER BY v.voucherDate ASC, v.id ASC, vl.lineNo ASC
            """)
    List<VoucherLine> findPostedLinesUpToDate(
            Long companyId, Long fyId, List<Voucher.Status> statuses, LocalDate asOfDate
    );

    @Query("""
            SELECT vl FROM VoucherLine vl
            JOIN FETCH vl.voucher v
            WHERE vl.companyId = :companyId
              AND v.financialYearId = :fyId
              AND vl.ledger.id = :ledgerId
              AND v.status IN :statuses
              AND v.voucherDate BETWEEN :fromDate AND :toDate
            ORDER BY v.voucherDate ASC, v.id ASC, vl.lineNo ASC
            """)
    List<VoucherLine> findLedgerLinesInPeriod(
            Long companyId, Long fyId, Long ledgerId, List<Voucher.Status> statuses, LocalDate fromDate, LocalDate toDate
    );
}
