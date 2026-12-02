package com.ledge.accounting.repository;

import com.ledge.accounting.domain.Ledger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LedgerRepository extends JpaRepository<Ledger, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "accountGroup")
    List<Ledger> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    @Query("""
            SELECT l FROM Ledger l
            JOIN FETCH l.accountGroup g
            WHERE l.companyId = :companyId
              AND l.active = true
              AND (LOCATE(LOWER(:search), LOWER(l.name)) > 0
                   OR LOCATE(LOWER(:search), LOWER(l.code)) > 0
                   OR LOCATE(LOWER(:search), LOWER(l.alias)) > 0)
            ORDER BY l.name ASC
            """)
    List<Ledger> searchActiveByCompany(@Param("companyId") Long companyId, @Param("search") String search);
    interface ClosingBalance {
        Long getLedgerId();
        BigDecimal getSignedBalance();
    }

    @Query(value = """
            SELECT l.id AS "ledgerId",
                   (CASE WHEN l.opening_type = 'DR' THEN l.opening_balance ELSE -l.opening_balance END)
                   + COALESCE(activity.net, 0) AS "signedBalance"
            FROM ledgers l
            LEFT JOIN (
                SELECT vl.ledger_id, SUM(vl.debit_amount - vl.credit_amount) AS net
                FROM vouchers v
                JOIN voucher_lines vl ON vl.voucher_id = v.id AND vl.company_id = v.company_id
                WHERE v.company_id = :companyId AND v.financial_year_id = :fyId
                  AND v.status IN ('POSTED', 'REVERSED')
                  AND v.voucher_date BETWEEN :startDate AND :endDate
                GROUP BY vl.ledger_id
            ) activity ON activity.ledger_id = l.id
            WHERE l.company_id = :companyId
            """, nativeQuery = true)
    List<ClosingBalance> closingBalances(Long companyId, Long fyId, LocalDate startDate, LocalDate endDate);

    Optional<Ledger> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Ledger> findByCompanyIdAndCode(Long companyId, String code);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
