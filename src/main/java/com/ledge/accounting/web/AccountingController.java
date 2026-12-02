package com.ledge.accounting.web;

import com.ledge.accounting.domain.*;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting")
public class AccountingController {
    private final ChartOfAccountsService coaService;
    private final AccountingPostingService postingService;

    public AccountingController(
            ChartOfAccountsService coaService,
            AccountingPostingService postingService
    ) {
        this.coaService = coaService;
        this.postingService = postingService;
    }

    public record CreateGroupRequest(
            Long parentGroupId,
            @NotBlank String code,
            @NotBlank String name,
            @NotNull AccountGroup.Nature nature,
            boolean affectsGrossProfit
    ) {}

    public record CreateLedgerRequest(
            @NotNull Long accountGroupId,
            @NotBlank String code,
            @NotBlank String name,
            String alias,
            String description,
            BigDecimal openingBalance,
            Ledger.DrCr openingType,
            BigDecimal creditLimit,
            Integer creditDays,
            boolean billWiseEnabled,
            boolean costCentreEnabled
    ) {}

    public record UpdateLedgerRequest(
            @NotBlank String name,
            String alias,
            String description,
            BigDecimal creditLimit,
            Integer creditDays,
            BigDecimal openingBalance,
            Ledger.DrCr openingType
    ) {}

    public record VoucherLineRequest(
            @NotNull Long ledgerId,
            BigDecimal debitAmount,
            BigDecimal creditAmount,
            Long costCentreId,
            String narration,
            BillAllocation.AllocationType billAllocationType,
            String billReferenceName,
            LocalDate billDueDate
    ) {}

    public record CreateVoucherRequest(
            @NotBlank String voucherTypeCode,
            String manualVoucherNumber,
            @NotNull LocalDate voucherDate,
            String referenceNumber,
            LocalDate referenceDate,
            String narration,
            boolean postImmediately,
            String idempotencyKey,
            @NotEmpty List<@Valid VoucherLineRequest> lines
    ) {}

    @GetMapping("/groups")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public List<AccountGroup> listGroups() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.listGroups(companyId);
    }

    @PostMapping("/groups")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public AccountGroup createGroup(@Valid @RequestBody CreateGroupRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.createGroup(
                companyId, req.parentGroupId(), req.code(), req.name(), req.nature(), req.affectsGrossProfit()
        );
    }

    @GetMapping("/ledgers")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public List<Ledger> listLedgers(@RequestParam(required = false) String search) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.listLedgers(companyId, search);
    }

    @PostMapping("/ledgers")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public Ledger createLedger(@Valid @RequestBody CreateLedgerRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.createLedger(
                companyId, req.accountGroupId(), req.code(), req.name(), req.alias(),
                req.description(), req.openingBalance(), req.openingType(),
                req.creditLimit(), req.creditDays(), req.billWiseEnabled(), req.costCentreEnabled()
        );
    }

    @PutMapping("/ledgers/{id}")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public Ledger updateLedger(@PathVariable Long id, @Valid @RequestBody UpdateLedgerRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.updateLedger(
                companyId, id, req.name(), req.alias(), req.description(), req.creditLimit(), req.creditDays(),
                req.openingBalance(), req.openingType()
        );
    }

    @DeleteMapping("/ledgers/{id}")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public void deleteLedger(@PathVariable Long id) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        coaService.deleteUnusedLedger(companyId, id);
    }

    @GetMapping("/cost-centres")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public List<CostCentre> listCostCentres() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.listCostCentres(companyId);
    }

    @PostMapping("/cost-centres")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public CostCentre createCostCentre(@RequestParam String code, @RequestParam String name) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return coaService.createCostCentre(companyId, code, name);
    }

    @GetMapping("/voucher-types")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public List<VoucherType> listVoucherTypes() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return postingService.listVoucherTypes(companyId);
    }

    @GetMapping("/vouchers")
    @PreAuthorize("hasAuthority('ACCOUNTING_VIEW')")
    public Page<Voucher> listVouchers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return postingService.listVouchers(ctx.companyId(), ctx.financialYearId(), PageRequest.of(page, Math.min(size, 200)));
    }

    @PostMapping("/vouchers")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public Voucher createVoucher(@Valid @RequestBody CreateVoucherRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        if (req.postImmediately() && !ctx.hasPermission("ACCOUNTING_POST")) {
            throw new org.springframework.security.access.AccessDeniedException("ACCOUNTING_POST permission required");
        }
        List<AccountingPostingService.LineCommand> lines = req.lines().stream()
                .map(l -> new AccountingPostingService.LineCommand(
                        l.ledgerId(), l.debitAmount(), l.creditAmount(), l.costCentreId(),
                        l.narration(), l.billAllocationType(), l.billReferenceName(), l.billDueDate()
                ))
                .toList();

        return postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                ctx.companyId(),
                ctx.branchId(),
                ctx.financialYearId(),
                req.voucherTypeCode(),
                req.manualVoucherNumber(),
                req.voucherDate(),
                req.referenceNumber(),
                req.referenceDate(),
                req.narration(),
                req.postImmediately(),
                "MANUAL",
                null,
                req.idempotencyKey(),
                lines
        ));
    }

    @PostMapping("/vouchers/{id}/post")
    @PreAuthorize("hasAuthority('ACCOUNTING_POST')")
    public Voucher postDraft(@PathVariable Long id) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return postingService.postDraftVoucher(companyId, id);
    }

    @PostMapping("/vouchers/{id}/reverse")
    @PreAuthorize("hasAuthority('ACCOUNTING_POST')")
    public Voucher reverseVoucher(
            @PathVariable Long id,
            @RequestParam(required = false) LocalDate reversalDate,
            @RequestParam(required = false) String reason
    ) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return postingService.reverseVoucher(companyId, id, reversalDate, reason);
    }

    @PostMapping("/vouchers/{id}/cancel")
    @PreAuthorize("hasAuthority('ACCOUNTING_WRITE')")
    public Voucher cancelDraft(@PathVariable Long id) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return postingService.cancelDraftVoucher(companyId, id);
    }
}
