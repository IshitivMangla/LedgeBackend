package com.ledge.banking.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.BillAllocation;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.repository.VoucherRepository;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.audit.service.AuditService;
import com.ledge.banking.domain.BankAccount;
import com.ledge.banking.domain.BankTransaction;
import com.ledge.banking.domain.Payment;
import com.ledge.banking.domain.Receipt;
import com.ledge.banking.repository.BankAccountRepository;
import com.ledge.banking.repository.BankTransactionRepository;
import com.ledge.banking.repository.PaymentRepository;
import com.ledge.banking.repository.ReceiptRepository;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.sales.domain.SalesInvoice;
import com.ledge.sales.repository.SalesInvoiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;

@Service
public class BankingService {
    private final BankAccountRepository bankAccountRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final PaymentRepository paymentRepository;
    private final ReceiptRepository receiptRepository;
    private final AccountGroupRepository accountGroupRepository;
    private final LedgerRepository ledgerRepository;
    private final VoucherRepository voucherRepository;
    private final FinancialYearRepository fyRepository;
    private final SalesInvoiceRepository salesInvoiceRepository;
    private final ChartOfAccountsService coaService;
    private final AccountingPostingService postingService;
    private final AuditService auditService;

    public BankingService(
            BankAccountRepository bankAccountRepository,
            BankTransactionRepository bankTransactionRepository,
            PaymentRepository paymentRepository,
            ReceiptRepository receiptRepository,
            AccountGroupRepository accountGroupRepository,
            LedgerRepository ledgerRepository,
            VoucherRepository voucherRepository,
            FinancialYearRepository fyRepository,
            SalesInvoiceRepository salesInvoiceRepository,
            ChartOfAccountsService coaService,
            AccountingPostingService postingService,
            AuditService auditService
    ) {
        this.bankAccountRepository = bankAccountRepository;
        this.bankTransactionRepository = bankTransactionRepository;
        this.paymentRepository = paymentRepository;
        this.receiptRepository = receiptRepository;
        this.accountGroupRepository = accountGroupRepository;
        this.ledgerRepository = ledgerRepository;
        this.voucherRepository = voucherRepository;
        this.fyRepository = fyRepository;
        this.salesInvoiceRepository = salesInvoiceRepository;
        this.coaService = coaService;
        this.postingService = postingService;
        this.auditService = auditService;
    }

    public record StatementRowInput(
            LocalDate transactionDate,
            String description,
            String referenceNo,
            BigDecimal debitAmount,
            BigDecimal creditAmount
    ) {}

    public record ImportStatementResult(int importedCount, int skippedDuplicates) {}

    @Transactional(readOnly = true)
    public List<BankAccount> listAccounts(Long companyId) {
        return bankAccountRepository.findByCompanyIdAndActiveTrueOrderByAccountNameAsc(companyId);
    }

    @Transactional
    public BankAccount createAccount(
            Long companyId, String accountName, String bankName,
            String accountNumber, String ifscCode, String upiId, BigDecimal openingBalance
    ) {
        AccountGroup bankGroup = accountGroupRepository.findByCompanyIdAndCode(companyId, "BANK_ACCOUNTS")
                .orElseThrow(() -> new BusinessException("BANK_ACCOUNTS group missing"));

        Ledger ledger = coaService.createLedger(
                companyId,
                bankGroup.getId(),
                "BANK_" + accountNumber.replaceAll("[^A-Za-z0-9]", ""),
                accountName.trim() + " (" + bankName.trim() + ")",
                accountNumber,
                "Bank account " + accountNumber,
                MoneyUtils.scale(openingBalance),
                Ledger.DrCr.DR,
                null, null, false, false
        );

        BankAccount ba = new BankAccount();
        ba.setCompanyId(companyId);
        ba.setLedgerId(ledger.getId());
        ba.setAccountName(accountName.trim());
        ba.setBankName(bankName.trim());
        ba.setAccountNumber(accountNumber.trim());
        ba.setIfscCode(ifscCode);
        ba.setUpiId(upiId);
        ba.setOpeningBalance(MoneyUtils.scale(openingBalance));
        ba = bankAccountRepository.save(ba);

        auditService.log(companyId, "BANKING", "BankAccount", ba.getId(), "CREATE",
                "Added bank account " + ba.getAccountName(), null, ba);
        return ba;
    }

    @Transactional
    public Payment recordPayment(
            Long companyId, Long branchId, Long fyId,
            Long bankAccountId, Long partyLedgerId, LocalDate date,
            BigDecimal amount, String paymentMode, String referenceNo, String narration
    ) {
        if (!MoneyUtils.isPositive(amount)) {
            throw new BusinessException("Payment amount must be positive");
        }
        FinancialYear fy = resolveFy(companyId, fyId);
        Long sourceLedgerId = resolveCashOrBankLedger(companyId, bankAccountId);

        Voucher voucher = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                companyId, branchId, fy.getId(), "PAYMENT", null, date,
                referenceNo, date, narration != null ? narration : "Payment made", true,
                "PAYMENT", null, null,
                List.of(
                        new AccountingPostingService.LineCommand(
                                partyLedgerId, amount, BigDecimal.ZERO, null, narration,
                                referenceNo != null ? BillAllocation.AllocationType.AGAINST_REF : BillAllocation.AllocationType.ON_ACCOUNT,
                                referenceNo != null ? referenceNo : "PMT", null
                        ),
                        new AccountingPostingService.LineCommand(
                                sourceLedgerId, BigDecimal.ZERO, amount, null, narration, null, null, null
                        )
                )
        ));

        Payment p = new Payment();
        p.setCompanyId(companyId);
        p.setFinancialYearId(fy.getId());
        p.setVoucherId(voucher.getId());
        p.setPaymentMode(paymentMode != null ? paymentMode : (bankAccountId != null ? "BANK_TRANSFER" : "CASH"));
        p.setBankAccountId(bankAccountId);
        p.setPartyLedgerId(partyLedgerId);
        p.setPaymentDate(date);
        p.setAmount(MoneyUtils.scale(amount));
        p.setReferenceNo(referenceNo);
        p.setNarration(narration);
        return paymentRepository.save(p);
    }

    @Transactional
    public Receipt recordReceipt(
            Long companyId, Long branchId, Long fyId,
            Long bankAccountId, Long partyLedgerId, Long salesInvoiceId, LocalDate date,
            BigDecimal amount, String paymentMode, String referenceNo, String narration
    ) {
        if (!MoneyUtils.isPositive(amount)) {
            throw new BusinessException("Receipt amount must be positive");
        }
        FinancialYear fy = resolveFy(companyId, fyId);
        Long targetLedgerId = resolveCashOrBankLedger(companyId, bankAccountId);

        Voucher voucher = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                companyId, branchId, fy.getId(), "RECEIPT", null, date,
                referenceNo, date, narration != null ? narration : "Receipt recorded", true,
                "RECEIPT", null, null,
                List.of(
                        new AccountingPostingService.LineCommand(
                                targetLedgerId, amount, BigDecimal.ZERO, null, narration, null, null, null
                        ),
                        new AccountingPostingService.LineCommand(
                                partyLedgerId, BigDecimal.ZERO, amount, null, narration,
                                salesInvoiceId != null ? BillAllocation.AllocationType.AGAINST_REF : BillAllocation.AllocationType.ON_ACCOUNT,
                                salesInvoiceId != null ? "INV-" + salesInvoiceId : (referenceNo != null ? referenceNo : "RCT"), null
                        )
                )
        ));

        if (salesInvoiceId != null) {
            SalesInvoice inv = salesInvoiceRepository.findByIdAndCompanyId(salesInvoiceId, companyId)
                    .orElseThrow(() -> new BusinessException("Sales invoice not found"));
            BigDecimal newPaid = inv.getPaidAmount().add(MoneyUtils.scale(amount));
            inv.setPaidAmount(newPaid);
            inv.setStatus(newPaid.compareTo(inv.getGrandTotal()) >= 0
                    ? SalesInvoice.Status.PAID
                    : SalesInvoice.Status.PARTIALLY_PAID);
            salesInvoiceRepository.save(inv);
        }

        Receipt r = new Receipt();
        r.setCompanyId(companyId);
        r.setFinancialYearId(fy.getId());
        r.setVoucherId(voucher.getId());
        r.setPaymentMode(paymentMode != null ? paymentMode : (bankAccountId != null ? "BANK_TRANSFER" : "CASH"));
        r.setBankAccountId(bankAccountId);
        r.setPartyLedgerId(partyLedgerId);
        r.setReceiptDate(date);
        r.setAmount(MoneyUtils.scale(amount));
        r.setReferenceNo(referenceNo);
        r.setNarration(narration);
        return receiptRepository.save(r);
    }

    /**
     * Imports bank statement rows with SHA-256 deduplication.
     * Never creates accounting entries automatically on import.
     */
    @Transactional
    public ImportStatementResult importBankStatement(
            Long companyId, Long bankAccountId, List<StatementRowInput> rows
    ) {
        bankAccountRepository.findByIdAndCompanyId(bankAccountId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "BANK_NOT_FOUND", "Bank account not found"));

        int imported = 0;
        int skipped = 0;
        for (StatementRowInput row : rows) {
            BigDecimal dr = MoneyUtils.scale(row.debitAmount());
            BigDecimal cr = MoneyUtils.scale(row.creditAmount());
            String hash = sha256(
                    row.transactionDate() + "|" + safe(row.description()) + "|"
                            + safe(row.referenceNo()) + "|" + dr + "|" + cr
            );
            if (bankTransactionRepository.existsByCompanyIdAndBankAccountIdAndDedupHash(companyId, bankAccountId, hash)) {
                skipped++;
                continue;
            }
            BankTransaction tx = new BankTransaction();
            tx.setCompanyId(companyId);
            tx.setBankAccountId(bankAccountId);
            tx.setTransactionDate(row.transactionDate());
            tx.setDescription(row.description());
            tx.setReferenceNo(row.referenceNo());
            tx.setDebitAmount(dr);
            tx.setCreditAmount(cr);
            tx.setDedupHash(hash);
            bankTransactionRepository.save(tx);
            imported++;
        }
        return new ImportStatementResult(imported, skipped);
    }

    @Transactional
    public BankTransaction reconcileTransaction(Long companyId, Long bankTxId, Long voucherId) {
        BankTransaction tx = bankTransactionRepository.findByIdAndCompanyId(bankTxId, companyId)
                .orElseThrow(() -> new BusinessException("Bank transaction not found"));
        Voucher voucher = voucherRepository.findByIdAndCompanyId(voucherId, companyId)
                .orElseThrow(() -> new BusinessException("Voucher not found in company"));
        tx.setMatchedVoucherId(voucher.getId());
        tx.setReconciled(true);
        return bankTransactionRepository.save(tx);
    }

    @Transactional(readOnly = true)
    public List<BankTransaction> listBankTransactions(Long companyId, Long bankAccountId) {
        return bankTransactionRepository.findByCompanyIdAndBankAccountIdOrderByTransactionDateDescIdDesc(
                companyId, bankAccountId
        );
    }

    @Transactional(readOnly = true)
    public List<Payment> listPayments(Long companyId, Long fyId) {
        return paymentRepository.findByCompanyIdAndFinancialYearIdOrderByPaymentDateDescIdDesc(
                companyId, resolveFy(companyId, fyId).getId()
        );
    }

    @Transactional(readOnly = true)
    public List<Receipt> listReceipts(Long companyId, Long fyId) {
        return receiptRepository.findByCompanyIdAndFinancialYearIdOrderByReceiptDateDescIdDesc(
                companyId, resolveFy(companyId, fyId).getId()
        );
    }

    private Long resolveCashOrBankLedger(Long companyId, Long bankAccountId) {
        if (bankAccountId == null) {
            return ledgerRepository.findByCompanyIdAndCode(companyId, "CASH")
                    .orElseThrow(() -> new BusinessException("CASH ledger missing"))
                    .getId();
        }
        return bankAccountRepository.findByIdAndCompanyId(bankAccountId, companyId)
                .orElseThrow(() -> new BusinessException("Bank account not found"))
                .getLedgerId();
    }

    private FinancialYear resolveFy(Long companyId, Long fyId) {
        if (fyId != null) {
            return fyRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found"));
        }
        return fyRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId)
                .orElseThrow(() -> new BusinessException("No active financial year"));
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private String sha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
