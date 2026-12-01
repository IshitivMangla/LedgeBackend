package com.ledge.banking.web;

import com.ledge.banking.domain.BankAccount;
import com.ledge.banking.domain.BankTransaction;
import com.ledge.banking.domain.Payment;
import com.ledge.banking.domain.Receipt;
import com.ledge.banking.service.BankingService;
import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/banking")
public class BankingController {
    private final BankingService bankingService;

    public BankingController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    public record CreateBankAccountRequest(
            @NotBlank String accountName,
            @NotBlank String bankName,
            @NotBlank String accountNumber,
            String ifscCode,
            String upiId,
            BigDecimal openingBalance
    ) {}

    public record PaymentRequest(
            Long bankAccountId,
            @NotNull Long partyLedgerId,
            @NotNull LocalDate date,
            @NotNull BigDecimal amount,
            String paymentMode,
            String referenceNo,
            String narration
    ) {}

    public record ReceiptRequest(
            Long bankAccountId,
            @NotNull Long partyLedgerId,
            Long salesInvoiceId,
            @NotNull LocalDate date,
            @NotNull BigDecimal amount,
            String paymentMode,
            String referenceNo,
            String narration
    ) {}

    public record ImportStatementRequest(
            @NotEmpty List<BankingService.StatementRowInput> rows
    ) {}

    @GetMapping("/accounts")
    @PreAuthorize("hasAuthority('BANKING_VIEW')")
    public List<BankAccount> accounts() {
        return bankingService.listAccounts(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAuthority('BANKING_WRITE')")
    public BankAccount createAccount(@Valid @RequestBody CreateBankAccountRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return bankingService.createAccount(
                cid, req.accountName(), req.bankName(), req.accountNumber(),
                req.ifscCode(), req.upiId(), req.openingBalance()
        );
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('BANKING_VIEW')")
    public List<Payment> payments() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return bankingService.listPayments(ctx.companyId(), ctx.financialYearId());
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAuthority('BANKING_WRITE')")
    public Payment recordPayment(@Valid @RequestBody PaymentRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return bankingService.recordPayment(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.bankAccountId(), req.partyLedgerId(), req.date(),
                req.amount(), req.paymentMode(), req.referenceNo(), req.narration()
        );
    }

    @GetMapping("/receipts")
    @PreAuthorize("hasAuthority('BANKING_VIEW')")
    public List<Receipt> receipts() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return bankingService.listReceipts(ctx.companyId(), ctx.financialYearId());
    }

    @PostMapping("/receipts")
    @PreAuthorize("hasAuthority('BANKING_WRITE')")
    public Receipt recordReceipt(@Valid @RequestBody ReceiptRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return bankingService.recordReceipt(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.bankAccountId(), req.partyLedgerId(), req.salesInvoiceId(), req.date(),
                req.amount(), req.paymentMode(), req.referenceNo(), req.narration()
        );
    }

    @GetMapping("/accounts/{bankAccountId}/transactions")
    @PreAuthorize("hasAuthority('BANKING_VIEW')")
    public List<BankTransaction> statementTransactions(@PathVariable Long bankAccountId) {
        return bankingService.listBankTransactions(
                TenantContextHolder.requireCompanyContext().companyId(), bankAccountId
        );
    }

    @PostMapping("/accounts/{bankAccountId}/import-statement")
    @PreAuthorize("hasAuthority('BANKING_WRITE')")
    public BankingService.ImportStatementResult importStatement(
            @PathVariable Long bankAccountId,
            @Valid @RequestBody ImportStatementRequest req
    ) {
        return bankingService.importBankStatement(
                TenantContextHolder.requireCompanyContext().companyId(), bankAccountId, req.rows()
        );
    }

    @PostMapping("/transactions/{bankTxId}/reconcile")
    @PreAuthorize("hasAuthority('BANKING_WRITE')")
    public BankTransaction reconcile(@PathVariable Long bankTxId, @RequestParam Long voucherId) {
        return bankingService.reconcileTransaction(
                TenantContextHolder.requireCompanyContext().companyId(), bankTxId, voucherId
        );
    }
}
