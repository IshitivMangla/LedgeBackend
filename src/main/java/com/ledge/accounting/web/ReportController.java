package com.ledge.accounting.web;

import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.service.FinancialReportService;
import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/reports")
public class ReportController {
    private final FinancialReportService reportService;

    public ReportController(FinancialReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public FinancialReportService.TrialBalanceReport trialBalance(@RequestParam(required = false) LocalDate asOfDate) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return reportService.getTrialBalance(ctx.companyId(), ctx.financialYearId(), asOfDate);
    }

    @GetMapping("/profit-loss")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public FinancialReportService.ProfitAndLossReport profitAndLoss(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return reportService.getProfitAndLoss(ctx.companyId(), ctx.financialYearId(), fromDate, toDate);
    }

    @GetMapping("/balance-sheet")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public FinancialReportService.BalanceSheetReport balanceSheet(@RequestParam(required = false) LocalDate asOfDate) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return reportService.getBalanceSheet(ctx.companyId(), ctx.financialYearId(), asOfDate);
    }

    @GetMapping("/day-book")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public List<Voucher> dayBook(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return reportService.getDayBook(ctx.companyId(), ctx.financialYearId(), fromDate, toDate);
    }

    @GetMapping("/ledgers/{ledgerId}/statement")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public FinancialReportService.LedgerStatementReport ledgerStatement(
            @PathVariable Long ledgerId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return reportService.getLedgerStatement(ctx.companyId(), ctx.financialYearId(), ledgerId, fromDate, toDate);
    }
}
