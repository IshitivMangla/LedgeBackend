package com.ledge.accounting.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ledgers")
public class Ledger {
    public enum DrCr { DR, CR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "account_group_id", nullable = false)
    private AccountGroup accountGroup;

    @Column(nullable = false, length = 48)
    private String code;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(length = 120)
    private String alias;

    @Column(length = 500)
    private String description;

    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "opening_type", nullable = false, length = 2)
    private DrCr openingType = DrCr.DR;

    @Column(name = "credit_limit", precision = 19, scale = 4)
    private BigDecimal creditLimit;

    @Column(name = "credit_days")
    private Integer creditDays;

    @Column(name = "bill_wise_enabled", nullable = false)
    private boolean billWiseEnabled = false;

    @Column(name = "cost_centre_enabled", nullable = false)
    private boolean costCentreEnabled = false;

    @Column(name = "interest_rate", precision = 7, scale = 4)
    private BigDecimal interestRate;

    @Column(nullable = false, length = 8)
    private String currency = "INR";

    @Column(name = "system_ledger", nullable = false)
    private boolean systemLedger = false;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public AccountGroup getAccountGroup() { return accountGroup; }
    public void setAccountGroup(AccountGroup accountGroup) { this.accountGroup = accountGroup; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAlias() { return alias; }
    public void setAlias(String alias) { this.alias = alias; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public DrCr getOpeningType() { return openingType; }
    public void setOpeningType(DrCr openingType) { this.openingType = openingType; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
    public Integer getCreditDays() { return creditDays; }
    public void setCreditDays(Integer creditDays) { this.creditDays = creditDays; }
    public boolean isBillWiseEnabled() { return billWiseEnabled; }
    public void setBillWiseEnabled(boolean billWiseEnabled) { this.billWiseEnabled = billWiseEnabled; }
    public boolean isCostCentreEnabled() { return costCentreEnabled; }
    public void setCostCentreEnabled(boolean costCentreEnabled) { this.costCentreEnabled = costCentreEnabled; }
    public BigDecimal getInterestRate() { return interestRate; }
    public void setInterestRate(BigDecimal interestRate) { this.interestRate = interestRate; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public boolean isSystemLedger() { return systemLedger; }
    public void setSystemLedger(boolean systemLedger) { this.systemLedger = systemLedger; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
