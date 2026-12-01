package com.ledge.accounting.service;

import com.ledge.accounting.domain.*;
import com.ledge.accounting.repository.*;
import com.ledge.audit.service.AuditService;
import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.CompanyRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.security.domain.UserCompanyRole;
import com.ledge.security.repository.UserCompanyRoleRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Core Double-Entry Accounting Engine.
 * All business modules must route financial postings through this service.
 */
@Service
public class AccountingPostingService {
    private final VoucherRepository voucherRepository;
    private final VoucherTypeRepository voucherTypeRepository;
    private final VoucherNumberSeriesRepository seriesRepository;
    private final LedgerRepository ledgerRepository;
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository financialYearRepository;
    private final UserCompanyRoleRepository userCompanyRoleRepository;
    private final BillAllocationRepository billAllocationRepository;
    private final AuditService auditService;

    public AccountingPostingService(
            VoucherRepository voucherRepository,
            VoucherTypeRepository voucherTypeRepository,
            VoucherNumberSeriesRepository seriesRepository,
            LedgerRepository ledgerRepository,
            CompanyRepository companyRepository,
            BranchRepository branchRepository,
            FinancialYearRepository financialYearRepository,
            UserCompanyRoleRepository userCompanyRoleRepository,
            BillAllocationRepository billAllocationRepository,
            AuditService auditService
    ) {
        this.voucherRepository = voucherRepository;
        this.voucherTypeRepository = voucherTypeRepository;
        this.seriesRepository = seriesRepository;
        this.ledgerRepository = ledgerRepository;
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.financialYearRepository = financialYearRepository;
        this.userCompanyRoleRepository = userCompanyRoleRepository;
        this.billAllocationRepository = billAllocationRepository;
        this.auditService = auditService;
    }

    public record LineCommand(
            Long ledgerId,
            BigDecimal debitAmount,
            BigDecimal creditAmount,
            Long costCentreId,
            String narration,
            BillAllocation.AllocationType billAllocationType,
            String billReferenceName,
            LocalDate billDueDate
    ) {}

    public record PostVoucherCommand(
            Long companyId,
            Long branchId,
            Long financialYearId,
            String voucherTypeCode,
            String manualVoucherNumber,
            LocalDate voucherDate,
            String referenceNumber,
            LocalDate referenceDate,
            String narration,
            boolean postImmediately,
            String sourceModule,
            String sourceId,
            String idempotencyKey,
            List<LineCommand> lines
    ) {}

    @Transactional
    public Voucher createOrPostVoucher(PostVoucherCommand cmd) {
        if (cmd.idempotencyKey() != null && !cmd.idempotencyKey().isBlank()) {
            var existing = voucherRepository.findByCompanyIdAndIdempotencyKey(cmd.companyId(), cmd.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        Company company = companyRepository.findById(cmd.companyId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND", "Company not found"));
        if (company.isLocked() || company.isArchived()) {
            throw new BusinessException("Company is locked or archived");
        }

        FinancialYear fy = resolveFinancialYear(cmd.companyId(), cmd.financialYearId(), cmd.voucherDate());
        if (fy.isLocked() || fy.isClosed()) {
            throw new BusinessException("Financial year " + fy.getLabel() + " is locked or closed");
        }
        if (cmd.voucherDate().isBefore(fy.getStartDate()) || cmd.voucherDate().isAfter(fy.getEndDate())) {
            throw new BusinessException(
                    "Voucher date " + cmd.voucherDate() + " falls outside financial year " + fy.getLabel()
            );
        }

        Branch branch = resolveBranch(cmd.companyId(), cmd.branchId());
        VoucherType voucherType = voucherTypeRepository
                .findByCompanyIdAndCode(cmd.companyId(), cmd.voucherTypeCode().trim().toUpperCase())
                .orElseThrow(() -> new BusinessException("Unknown voucher type: " + cmd.voucherTypeCode()));

        if (cmd.lines() == null || cmd.lines().isEmpty()) {
            throw new BusinessException("Voucher must contain at least one line");
        }

        BigDecimal totalDebit = MoneyUtils.ZERO;
        BigDecimal totalCredit = MoneyUtils.ZERO;
        List<VoucherLine> builtLines = new ArrayList<>();
        List<PendingBillAlloc> pendingAllocs = new ArrayList<>();

        int lineNo = 1;
        for (LineCommand lc : cmd.lines()) {
            BigDecimal dr = MoneyUtils.scale(lc.debitAmount());
            BigDecimal cr = MoneyUtils.scale(lc.creditAmount());
            boolean drPos = MoneyUtils.isPositive(dr);
            boolean crPos = MoneyUtils.isPositive(cr);

            if ((drPos && crPos) || (!drPos && !crPos)) {
                throw new BusinessException("Each voucher line must have strictly positive debit OR credit (line " + lineNo + ")");
            }

            Ledger ledger = ledgerRepository.findByIdAndCompanyId(lc.ledgerId(), cmd.companyId())
                    .orElseThrow(() -> new BusinessException("Ledger " + lc.ledgerId() + " does not belong to this company"));

            VoucherLine line = new VoucherLine();
            line.setCompanyId(cmd.companyId());
            line.setLineNo(lineNo);
            line.setLedger(ledger);
            line.setCostCentreId(lc.costCentreId());
            line.setDebitAmount(dr);
            line.setCreditAmount(cr);
            line.setNarration(lc.narration());
            builtLines.add(line);

            if (lc.billAllocationType() != null && lc.billReferenceName() != null && !lc.billReferenceName().isBlank()) {
                pendingAllocs.add(new PendingBillAlloc(
                        line,
                        ledger.getId(),
                        lc.billAllocationType(),
                        lc.billReferenceName().trim(),
                        lc.billDueDate(),
                        drPos ? dr : cr,
                        drPos ? "DR" : "CR"
                ));
            }

            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);
            lineNo++;
        }

        if (voucherType.isAffectsAccounts()) {
            if (builtLines.size() < 2) {
                throw new BusinessException("Accounting voucher requires at least 2 balanced lines");
            }
            if (totalDebit.compareTo(totalCredit) != 0) {
                throw new BusinessException(
                        "Double-entry imbalance: total debit (" + totalDebit + ") != total credit (" + totalCredit + ")"
                );
            }
        }

        enforceUserTransactionLimit(cmd.companyId(), totalDebit);

        String voucherNumber = (cmd.manualVoucherNumber() != null && !cmd.manualVoucherNumber().isBlank())
                ? cmd.manualVoucherNumber().trim()
                : allocateVoucherNumber(cmd.companyId(), fy.getId(), voucherType);

        TenantContext ctx = TenantContextHolder.get();
        Voucher voucher = new Voucher();
        voucher.setCompanyId(cmd.companyId());
        voucher.setBranchId(branch.getId());
        voucher.setFinancialYearId(fy.getId());
        voucher.setVoucherType(voucherType);
        voucher.setVoucherNumber(voucherNumber);
        voucher.setVoucherDate(cmd.voucherDate());
        voucher.setReferenceNumber(cmd.referenceNumber());
        voucher.setReferenceDate(cmd.referenceDate());
        voucher.setNarration(cmd.narration());
        voucher.setTotalDebit(totalDebit);
        voucher.setTotalCredit(totalCredit);
        voucher.setCurrency(company.getBaseCurrency());
        voucher.setSourceModule(cmd.sourceModule());
        voucher.setSourceId(cmd.sourceId());
        voucher.setIdempotencyKey(cmd.idempotencyKey());
        voucher.setCreatedBy(ctx != null ? ctx.userId() : null);

        for (VoucherLine line : builtLines) {
            line.setVoucher(voucher);
            voucher.getLines().add(line);
        }

        if (cmd.postImmediately()) {
            voucher.setStatus(Voucher.Status.POSTED);
            voucher.setPostedBy(ctx != null ? ctx.userId() : null);
            voucher.setPostedAt(Instant.now());
        } else {
            voucher.setStatus(Voucher.Status.DRAFT);
        }

        voucher = voucherRepository.save(voucher);

        for (PendingBillAlloc p : pendingAllocs) {
            BillAllocation alloc = new BillAllocation();
            alloc.setCompanyId(cmd.companyId());
            alloc.setVoucherLineId(p.line().getId());
            alloc.setLedgerId(p.ledgerId());
            alloc.setAllocationType(p.type());
            alloc.setReferenceName(p.ref());
            alloc.setDueDate(p.dueDate());
            alloc.setAmount(p.amount());
            alloc.setDrCr(p.drCr());
            billAllocationRepository.save(alloc);
        }

        auditService.log(
                cmd.companyId(),
                "ACCOUNTING",
                "Voucher",
                voucher.getId(),
                cmd.postImmediately() ? "POST" : "DRAFT",
                voucherType.getName() + " #" + voucher.getVoucherNumber() + " (" + totalDebit + ")",
                null,
                null
        );
        return voucher;
    }

    @Transactional
    public Voucher postDraftVoucher(Long companyId, Long voucherId) {
        Voucher voucher = voucherRepository.findByIdAndCompanyId(voucherId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "VOUCHER_NOT_FOUND", "Voucher not found"));
        if (voucher.getStatus() != Voucher.Status.DRAFT && voucher.getStatus() != Voucher.Status.PENDING_APPROVAL) {
            throw new BusinessException("Only DRAFT or PENDING_APPROVAL vouchers can be posted");
        }
        if (voucher.getVoucherType().isAffectsAccounts()
                && voucher.getTotalDebit().compareTo(voucher.getTotalCredit()) != 0) {
            throw new BusinessException("Cannot post unbalanced voucher");
        }
        enforceUserTransactionLimit(companyId, voucher.getTotalDebit());
        TenantContext ctx = TenantContextHolder.get();
        voucher.setStatus(Voucher.Status.POSTED);
        voucher.setPostedBy(ctx != null ? ctx.userId() : null);
        voucher.setPostedAt(Instant.now());
        voucher = voucherRepository.save(voucher);
        auditService.log(companyId, "ACCOUNTING", "Voucher", voucher.getId(), "POST",
                "Posted voucher #" + voucher.getVoucherNumber(), null, null);
        return voucher;
    }

    @Transactional
    public Voucher reverseVoucher(Long companyId, Long voucherId, LocalDate reversalDate, String reason) {
        Voucher original = voucherRepository.findByIdAndCompanyId(voucherId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "VOUCHER_NOT_FOUND", "Voucher not found"));
        if (original.getStatus() != Voucher.Status.POSTED) {
            throw new BusinessException("Only POSTED vouchers can be reversed");
        }
        if (original.getReversalVoucherId() != null) {
            throw new BusinessException("Voucher has already been reversed");
        }

        List<LineCommand> counterLines = original.getLines().stream()
                .map(l -> new LineCommand(
                        l.getLedger().getId(),
                        l.getCreditAmount(),
                        l.getDebitAmount(),
                        l.getCostCentreId(),
                        "Reversal: " + (l.getNarration() != null ? l.getNarration() : original.getVoucherNumber()),
                        null, null, null
                ))
                .toList();

        Voucher reversal = createOrPostVoucher(new PostVoucherCommand(
                companyId,
                original.getBranchId(),
                original.getFinancialYearId(),
                original.getVoucherType().getCode(),
                null,
                reversalDate != null ? reversalDate : original.getVoucherDate(),
                original.getVoucherNumber(),
                original.getVoucherDate(),
                "Reversal of " + original.getVoucherNumber() + (reason != null ? ": " + reason : ""),
                true,
                "REVERSAL",
                String.valueOf(original.getId()),
                null,
                counterLines
        ));

        reversal.setReversedVoucherId(original.getId());
        reversal = voucherRepository.save(reversal);

        original.setStatus(Voucher.Status.REVERSED);
        original.setReversalVoucherId(reversal.getId());
        voucherRepository.save(original);

        auditService.log(companyId, "ACCOUNTING", "Voucher", original.getId(), "REVERSE",
                "Reversed voucher #" + original.getVoucherNumber() + " via #" + reversal.getVoucherNumber(),
                null, null);
        return reversal;
    }

    @Transactional
    public Voucher cancelDraftVoucher(Long companyId, Long voucherId) {
        Voucher voucher = voucherRepository.findByIdAndCompanyId(voucherId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "VOUCHER_NOT_FOUND", "Voucher not found"));
        if (voucher.getStatus() == Voucher.Status.POSTED || voucher.getStatus() == Voucher.Status.REVERSED) {
            throw new BusinessException("Posted accounting vouchers cannot be deleted or cancelled directly; create a reversal instead");
        }
        voucher.setStatus(Voucher.Status.CANCELLED);
        voucher = voucherRepository.save(voucher);
        auditService.log(companyId, "ACCOUNTING", "Voucher", voucherId, "CANCEL",
                "Cancelled draft voucher #" + voucher.getVoucherNumber(), null, null);
        return voucher;
    }

    @Transactional(readOnly = true)
    public Page<Voucher> listVouchers(Long companyId, Long fyId, Pageable pageable) {
        FinancialYear fy = resolveFinancialYear(companyId, fyId, LocalDate.now());
        return voucherRepository.findByCompanyIdAndFinancialYearIdOrderByVoucherDateDescIdDesc(
                companyId, fy.getId(), pageable
        );
    }

    @Transactional(readOnly = true)
    public List<VoucherType> listVoucherTypes(Long companyId) {
        return voucherTypeRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    private FinancialYear resolveFinancialYear(Long companyId, Long fyId, LocalDate voucherDate) {
        if (fyId != null) {
            return financialYearRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found in company"));
        }
        return financialYearRepository
                .findFirstByCompanyIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(companyId, voucherDate, voucherDate)
                .or(() -> financialYearRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId))
                .orElseThrow(() -> new BusinessException("No financial year configured for company"));
    }

    private Branch resolveBranch(Long companyId, Long branchId) {
        if (branchId != null) {
            return branchRepository.findByIdAndCompanyId(branchId, companyId)
                    .orElseThrow(() -> new BusinessException("Branch not found in company"));
        }
        return branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(companyId)
                .orElseThrow(() -> new BusinessException("No head office branch configured"));
    }

    private String allocateVoucherNumber(Long companyId, Long fyId, VoucherType vt) {
        VoucherNumberSeries series = seriesRepository.findForUpdate(companyId, fyId, vt.getId())
                .orElseGet(() -> {
                    VoucherNumberSeries created = new VoucherNumberSeries();
                    created.setCompanyId(companyId);
                    created.setFinancialYearId(fyId);
                    created.setVoucherTypeId(vt.getId());
                    created.setPrefix(vt.getCode().substring(0, Math.min(3, vt.getCode().length())) + "-");
                    created.setNextNumber(1L);
                    created.setPadding(4);
                    return seriesRepository.save(created);
                });
        long num = series.getNextNumber();
        series.setNextNumber(num + 1);
        seriesRepository.save(series);
        return series.getPrefix() + String.format("%0" + series.getPadding() + "d", num) + series.getSuffix();
    }

    private void enforceUserTransactionLimit(Long companyId, BigDecimal amount) {
        TenantContext ctx = TenantContextHolder.get();
        if (ctx == null || ctx.userId() == null) {
            return;
        }
        List<UserCompanyRole> roles = userCompanyRoleRepository
                .findByUserIdAndCompanyIdAndActiveTrue(ctx.userId(), companyId);
        if (roles.isEmpty()) {
            return;
        }
        boolean hasUnlimited = roles.stream().anyMatch(r -> r.getMaxVoucherAmount() == null);
        if (hasUnlimited) {
            return;
        }
        BigDecimal maxAllowed = roles.stream()
                .map(UserCompanyRole::getMaxVoucherAmount)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        if (amount.compareTo(maxAllowed) > 0) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "VOUCHER_LIMIT_EXCEEDED",
                    "Voucher amount " + amount + " exceeds your role limit of " + maxAllowed
            );
        }
    }

    private record PendingBillAlloc(
            VoucherLine line, Long ledgerId, BillAllocation.AllocationType type,
            String ref, LocalDate dueDate, BigDecimal amount, String drCr
    ) {}
}
