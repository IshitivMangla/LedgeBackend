package com.ledge.accounting.repository;

import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.domain.VoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;

public interface VoucherLineRepository extends JpaRepository<VoucherLine, Long> {
    interface PostedLedgerTotals {
        Long getLedgerId();
        BigDecimal getDebitTotal();
        BigDecimal getCreditTotal();
    }

    interface LedgerPeriodTotals {
        BigDecimal getDebitTotal();
        BigDecimal getCreditTotal();
    }

    interface LedgerActivityRow {
        Long getVoucherId();
        String getVoucherNumber();
        String getVoucherTypeName();
        LocalDate getVoucherDate();
        String getLineNarration();
        String getVoucherNarration();
        BigDecimal getDebitAmount();
        BigDecimal getCreditAmount();
    }

    boolean existsByCompanyIdAndLedgerId(Long companyId, Long ledgerId);

    @Query("""
            SELECT vl.ledger.id AS ledgerId,
                   COALESCE(SUM(vl.debitAmount), 0) AS debitTotal,
                   COALESCE(SUM(vl.creditAmount), 0) AS creditTotal
            FROM VoucherLine vl
            JOIN vl.voucher v
            WHERE vl.companyId = :companyId
              AND v.financialYearId = :fyId
              AND v.status IN :statuses
              AND v.voucherDate <= :asOfDate
            GROUP BY vl.ledger.id
            """)
    List<PostedLedgerTotals> summarizePostedLinesUpToDate(
            Long companyId, Long fyId, List<Voucher.Status> statuses, LocalDate asOfDate
    );

    @Query("""
            SELECT COALESCE(SUM(vl.debitAmount), 0) AS debitTotal,
                   COALESCE(SUM(vl.creditAmount), 0) AS creditTotal
            FROM VoucherLine vl
            JOIN vl.voucher v
            WHERE vl.companyId = :companyId
              AND v.financialYearId = :fyId
              AND vl.ledger.id = :ledgerId
              AND v.status IN :statuses
              AND v.voucherDate BETWEEN :fromDate AND :toDate
            """)
    LedgerPeriodTotals summarizeLedgerActivity(
            Long companyId, Long fyId, Long ledgerId, List<Voucher.Status> statuses,
            LocalDate fromDate, LocalDate toDate
    );

    @Query("""
            SELECT v.id AS voucherId,
                   v.voucherNumber AS voucherNumber,
                   v.voucherType.name AS voucherTypeName,
                   v.voucherDate AS voucherDate,
                   vl.narration AS lineNarration,
                   v.narration AS voucherNarration,
                   vl.debitAmount AS debitAmount,
                   vl.creditAmount AS creditAmount
            FROM VoucherLine vl
            JOIN vl.voucher v
            WHERE vl.companyId = :companyId
              AND v.financialYearId = :fyId
              AND vl.ledger.id = :ledgerId
              AND v.status IN :statuses
              AND v.voucherDate BETWEEN :fromDate AND :toDate
            ORDER BY v.voucherDate ASC, v.id ASC, vl.lineNo ASC
            """)
    List<LedgerActivityRow> findLedgerActivity(
            Long companyId, Long fyId, Long ledgerId, List<Voucher.Status> statuses,
            LocalDate fromDate, LocalDate toDate
    );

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
