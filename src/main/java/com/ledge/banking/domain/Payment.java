package com.ledge.banking.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "voucher_id", nullable = false)
    private Long voucherId;

    @Column(name = "payment_mode", nullable = false, length = 24)
    private String paymentMode;

    @Column(name = "bank_account_id")
    private Long bankAccountId;

    @Column(name = "party_ledger_id", nullable = false)
    private Long partyLedgerId;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "reference_no", length = 80)
    private String referenceNo;

    @Column(length = 400)
    private String narration;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(Long financialYearId) { this.financialYearId = financialYearId; }
    public Long getVoucherId() { return voucherId; }
    public void setVoucherId(Long voucherId) { this.voucherId = voucherId; }
    public String getPaymentMode() { return paymentMode; }
    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public Long getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(Long bankAccountId) { this.bankAccountId = bankAccountId; }
    public Long getPartyLedgerId() { return partyLedgerId; }
    public void setPartyLedgerId(Long partyLedgerId) { this.partyLedgerId = partyLedgerId; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
    public Instant getCreatedAt() { return createdAt; }
}
