package com.ledge.accounting.service;

import com.ledge.accounting.domain.*;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.repository.VoucherLineRepository;
import com.ledge.accounting.repository.VoucherRepository;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.FinancialYearRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class FinancialReportService {
    private static final List<Voucher.Status> EFFECTIVE_STATUSES =
            List.of(Voucher.Status.POSTED, Voucher.Status.REVERSED);

    private final LedgerRepository ledgerRepository;
    private final VoucherLineRepository voucherLineRepository;
    private final VoucherRepository voucherRepository;
    private final FinancialYearRepository financialYearRepository;

    public FinancialReportService(
            LedgerRepository ledgerRepository,
            VoucherLineRepository voucherLineRepository,
            VoucherRepository voucherRepository,
            FinancialYearRepository financialYearRepository
    ) {
        this.ledgerRepository = ledgerRepository;
        this.voucherLineRepository = voucherLineRepository;
        this.voucherRepository = voucherRepository;
        this.financialYearRepository = financialYearRepository;
    }

    public record TrialBalanceRow(
            Long ledgerId,
            String ledgerCode,
            String ledgerName,
            String groupName,
            AccountGroup.Nature nature,
            boolean affectsGrossProfit,
            BigDecimal openingDebit,
            BigDecimal openingCredit,
            BigDecimal periodDebit,
            BigDecimal periodCredit,
            BigDecimal closingDebit,
            BigDecimal closingCredit
    ) {}

    public record TrialBalanceReport(
            LocalDate asOfDate,
            List<TrialBalanceRow> rows,
            BigDecimal totalOpeningDebit,
            BigDecimal totalOpeningCredit,
            BigDecimal totalPeriodDebit,
            BigDecimal totalPeriodCredit,
            BigDecimal totalClosingDebit,
            BigDecimal totalClosingCredit,
            boolean balanced
    ) {}

    public record StatementLineItem(String ledgerName, String groupName, BigDecimal amount) {}

    public record ProfitAndLossReport(
            LocalDate fromDate,
            LocalDate toDate,
            List<StatementLineItem> directIncomes,
            List<StatementLineItem> directExpenses,
            BigDecimal totalDirectIncome,
            BigDecimal totalDirectExpense,
            BigDecimal grossProfit,
            List<StatementLineItem> indirectIncomes,
            List<StatementLineItem> indirectExpenses,
            BigDecimal totalIndirectIncome,
            BigDecimal totalIndirectExpense,
            BigDecimal netProfit
    ) {}

    public record BalanceSheetReport(
            LocalDate asOfDate,
            List<StatementLineItem> liabilitiesAndCapital,
            List<StatementLineItem> assets,
            BigDecimal currentPeriodProfitOrLoss,
            BigDecimal totalLiabilitiesAndCapital,
            BigDecimal totalAssets,
            boolean balanced
    ) {}

    public record LedgerStatementEntry(
            Long voucherId,
            String voucherNumber,
            String voucherType,
            LocalDate voucherDate,
            String narration,
            BigDecimal debit,
            BigDecimal credit,
            BigDecimal runningBalance,
            String drCr
    ) {}

    public record LedgerStatementReport(
            Long ledgerId,
            String ledgerName,
            BigDecimal openingBalance,
            String openingType,
            List<LedgerStatementEntry> entries,
            BigDecimal closingBalance,
            String closingType
    ) {}

    @Transactional(readOnly = true)
    public TrialBalanceReport getTrialBalance(Long companyId, Long fyId, LocalDate asOfDate) {
        FinancialYear fy = resolveFy(companyId, fyId);
        LocalDate effectiveDate = asOfDate != null ? asOfDate : fy.getEndDate();
        List<Ledger> ledgers = ledgerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        List<VoucherLineRepository.PostedLedgerTotals> totals = voucherLineRepository.summarizePostedLinesUpToDate(
                companyId, fy.getId(), EFFECTIVE_STATUSES, effectiveDate
        );

        Map<Long, BigDecimal> periodDebitMap = new HashMap<>();
        Map<Long, BigDecimal> periodCreditMap = new HashMap<>();
        for (VoucherLineRepository.PostedLedgerTotals total : totals) {
            periodDebitMap.put(total.getLedgerId(), total.getDebitTotal());
            periodCreditMap.put(total.getLedgerId(), total.getCreditTotal());
        }

        List<TrialBalanceRow> rows = new ArrayList<>();
        BigDecimal totOpDr = MoneyUtils.ZERO;
        BigDecimal totOpCr = MoneyUtils.ZERO;
        BigDecimal totPerDr = MoneyUtils.ZERO;
        BigDecimal totPerCr = MoneyUtils.ZERO;
        BigDecimal totClDr = MoneyUtils.ZERO;
        BigDecimal totClCr = MoneyUtils.ZERO;

        for (Ledger l : ledgers) {
            BigDecimal opDr = l.getOpeningType() == Ledger.DrCr.DR ? MoneyUtils.scale(l.getOpeningBalance()) : MoneyUtils.ZERO;
            BigDecimal opCr = l.getOpeningType() == Ledger.DrCr.CR ? MoneyUtils.scale(l.getOpeningBalance()) : MoneyUtils.ZERO;
            BigDecimal perDr = MoneyUtils.scale(periodDebitMap.getOrDefault(l.getId(), BigDecimal.ZERO));
            BigDecimal perCr = MoneyUtils.scale(periodCreditMap.getOrDefault(l.getId(), BigDecimal.ZERO));

            BigDecimal net = opDr.add(perDr).subtract(opCr).subtract(perCr);
            BigDecimal clDr = net.compareTo(BigDecimal.ZERO) > 0 ? net : MoneyUtils.ZERO;
            BigDecimal clCr = net.compareTo(BigDecimal.ZERO) < 0 ? net.abs() : MoneyUtils.ZERO;

            if (MoneyUtils.isZero(opDr) && MoneyUtils.isZero(opCr)
                    && MoneyUtils.isZero(perDr) && MoneyUtils.isZero(perCr)) {
                continue;
            }

            rows.add(new TrialBalanceRow(
                    l.getId(), l.getCode(), l.getName(), l.getAccountGroup().getName(),
                    l.getAccountGroup().getNature(), l.getAccountGroup().isAffectsGrossProfit(),
                    opDr, opCr, perDr, perCr, clDr, clCr
            ));

            totOpDr = totOpDr.add(opDr);
            totOpCr = totOpCr.add(opCr);
            totPerDr = totPerDr.add(perDr);
            totPerCr = totPerCr.add(perCr);
            totClDr = totClDr.add(clDr);
            totClCr = totClCr.add(clCr);
        }

        boolean balanced = totClDr.compareTo(totClCr) == 0;
        return new TrialBalanceReport(
                effectiveDate, rows, totOpDr, totOpCr, totPerDr, totPerCr, totClDr, totClCr, balanced
        );
    }

    @Transactional(readOnly = true)
    public ProfitAndLossReport getProfitAndLoss(Long companyId, Long fyId, LocalDate fromDate, LocalDate toDate) {
        FinancialYear fy = resolveFy(companyId, fyId);
        LocalDate start = fromDate != null ? fromDate : fy.getStartDate();
        LocalDate end = toDate != null ? toDate : fy.getEndDate();
        TrialBalanceReport tb = getTrialBalance(companyId, fy.getId(), end);
        return getProfitAndLoss(tb, start, end);
    }

    public ProfitAndLossReport getProfitAndLoss(TrialBalanceReport tb, LocalDate fromDate, LocalDate toDate) {

        List<StatementLineItem> directInc = new ArrayList<>();
        List<StatementLineItem> directExp = new ArrayList<>();
        List<StatementLineItem> indirectInc = new ArrayList<>();
        List<StatementLineItem> indirectExp = new ArrayList<>();

        BigDecimal totDirInc = MoneyUtils.ZERO;
        BigDecimal totDirExp = MoneyUtils.ZERO;
        BigDecimal totIndInc = MoneyUtils.ZERO;
        BigDecimal totIndExp = MoneyUtils.ZERO;

        for (TrialBalanceRow row : tb.rows()) {
            if (row.nature() == AccountGroup.Nature.INCOME) {
                BigDecimal creditNet = row.closingCredit().subtract(row.closingDebit());
                if (creditNet.compareTo(BigDecimal.ZERO) == 0) continue;
                StatementLineItem item = new StatementLineItem(row.ledgerName(), row.groupName(), creditNet);
                if (row.affectsGrossProfit()) {
                    directInc.add(item);
                    totDirInc = totDirInc.add(creditNet);
                } else {
                    indirectInc.add(item);
                    totIndInc = totIndInc.add(creditNet);
                }
            } else if (row.nature() == AccountGroup.Nature.EXPENSE) {
                BigDecimal debitNet = row.closingDebit().subtract(row.closingCredit());
                if (debitNet.compareTo(BigDecimal.ZERO) == 0) continue;
                StatementLineItem item = new StatementLineItem(row.ledgerName(), row.groupName(), debitNet);
                if (row.affectsGrossProfit()) {
                    directExp.add(item);
                    totDirExp = totDirExp.add(debitNet);
                } else {
                    indirectExp.add(item);
                    totIndExp = totIndExp.add(debitNet);
                }
            }
        }

        BigDecimal grossProfit = totDirInc.subtract(totDirExp);
        BigDecimal netProfit = grossProfit.add(totIndInc).subtract(totIndExp);
        return new ProfitAndLossReport(
                fromDate, toDate, directInc, directExp, totDirInc, totDirExp, grossProfit,
                indirectInc, indirectExp, totIndInc, totIndExp, netProfit
        );
    }

    @Transactional(readOnly = true)
    public BalanceSheetReport getBalanceSheet(Long companyId, Long fyId, LocalDate asOfDate) {
        FinancialYear fy = resolveFy(companyId, fyId);
        LocalDate effectiveDate = asOfDate != null ? asOfDate : fy.getEndDate();
        TrialBalanceReport tb = getTrialBalance(companyId, fy.getId(), effectiveDate);
        ProfitAndLossReport pnl = getProfitAndLoss(tb, fy.getStartDate(), effectiveDate);

        List<StatementLineItem> liabilities = new ArrayList<>();
        List<StatementLineItem> assets = new ArrayList<>();
        BigDecimal totLiab = MoneyUtils.ZERO;
        BigDecimal totAssets = MoneyUtils.ZERO;

        for (TrialBalanceRow row : tb.rows()) {
            if (row.nature() == AccountGroup.Nature.ASSET) {
                BigDecimal amt = row.closingDebit().subtract(row.closingCredit());
                if (amt.compareTo(BigDecimal.ZERO) != 0) {
                    assets.add(new StatementLineItem(row.ledgerName(), row.groupName(), amt));
                    totAssets = totAssets.add(amt);
                }
            } else if (row.nature() == AccountGroup.Nature.LIABILITY) {
                BigDecimal amt = row.closingCredit().subtract(row.closingDebit());
                if (amt.compareTo(BigDecimal.ZERO) != 0) {
                    liabilities.add(new StatementLineItem(row.ledgerName(), row.groupName(), amt));
                    totLiab = totLiab.add(amt);
                }
            }
        }

        BigDecimal netProfit = pnl.netProfit();
        if (netProfit.compareTo(BigDecimal.ZERO) != 0) {
            liabilities.add(new StatementLineItem("Profit & Loss A/c (Current Period)", "Reserves & Surplus", netProfit));
            totLiab = totLiab.add(netProfit);
        }

        return new BalanceSheetReport(
                effectiveDate,
                liabilities,
                assets,
                netProfit,
                totLiab,
                totAssets,
                totAssets.compareTo(totLiab) == 0
        );
    }

    @Transactional(readOnly = true)
    public LedgerStatementReport getLedgerStatement(
            Long companyId, Long fyId, Long ledgerId, LocalDate fromDate, LocalDate toDate
    ) {
        FinancialYear fy = resolveFy(companyId, fyId);
        LocalDate start = fromDate != null ? fromDate : fy.getStartDate();
        LocalDate end = toDate != null ? toDate : fy.getEndDate();

        Ledger ledger = ledgerRepository.findByIdAndCompanyId(ledgerId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "Ledger not found"));

        BigDecimal runningSigned = ledger.getOpeningType() == Ledger.DrCr.DR
                ? MoneyUtils.scale(ledger.getOpeningBalance())
                : MoneyUtils.scale(ledger.getOpeningBalance()).negate();

        if (start.isAfter(fy.getStartDate())) {
            VoucherLineRepository.LedgerPeriodTotals prior = voucherLineRepository.summarizeLedgerActivity(
                    companyId, fy.getId(), ledgerId, EFFECTIVE_STATUSES, fy.getStartDate(), start.minusDays(1)
            );
            if (prior != null) {
                runningSigned = runningSigned
                        .add(MoneyUtils.scale(prior.getDebitTotal()))
                        .subtract(MoneyUtils.scale(prior.getCreditTotal()));
            }
        }

        BigDecimal periodOpening = runningSigned.abs();
        String openingType = runningSigned.compareTo(BigDecimal.ZERO) >= 0 ? "DR" : "CR";

        List<VoucherLineRepository.LedgerActivityRow> periodLines = voucherLineRepository.findLedgerActivity(
                companyId, fy.getId(), ledgerId, EFFECTIVE_STATUSES, start, end
        );
        List<LedgerStatementEntry> entries = new ArrayList<>();
        for (VoucherLineRepository.LedgerActivityRow line : periodLines) {
            runningSigned = runningSigned.add(line.getDebitAmount()).subtract(line.getCreditAmount());
            entries.add(new LedgerStatementEntry(
                    line.getVoucherId(),
                    line.getVoucherNumber(),
                    line.getVoucherTypeName(),
                    line.getVoucherDate(),
                    line.getLineNarration() != null ? line.getLineNarration() : line.getVoucherNarration(),
                    line.getDebitAmount(),
                    line.getCreditAmount(),
                    runningSigned.abs(),
                    runningSigned.compareTo(BigDecimal.ZERO) >= 0 ? "DR" : "CR"
            ));
        }

        return new LedgerStatementReport(
                ledger.getId(),
                ledger.getName(),
                periodOpening,
                openingType,
                entries,
                runningSigned.abs(),
                runningSigned.compareTo(BigDecimal.ZERO) >= 0 ? "DR" : "CR"
        );
    }

    @Transactional(readOnly = true)
    public List<Voucher> getDayBook(Long companyId, Long fyId, LocalDate fromDate, LocalDate toDate) {
        FinancialYear fy = resolveFy(companyId, fyId);
        LocalDate start = fromDate != null ? fromDate : fy.getStartDate();
        LocalDate end = toDate != null ? toDate : fy.getEndDate();
        return voucherRepository
                .findByCompanyIdAndFinancialYearIdAndVoucherDateBetweenAndStatusOrderByVoucherDateAscIdAsc(
                        companyId, fy.getId(), start, end, Voucher.Status.POSTED
                );
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> getClosingBalances(Long companyId, Long fyId) {
        FinancialYear fy = resolveFy(companyId, fyId);
        Map<Long, BigDecimal> balances = new HashMap<>();
        for (var row : ledgerRepository.closingBalances(companyId, fy.getId(), fy.getStartDate(), fy.getEndDate())) {
            balances.put(row.getLedgerId(), row.getSignedBalance());
        }
        return balances;
    }

    private FinancialYear resolveFy(Long companyId, Long fyId) {
        if (fyId != null) {
            return financialYearRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found in company"));
        }
        return financialYearRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId)
                .orElseThrow(() -> new BusinessException("No financial year configured for company"));
    }
}
