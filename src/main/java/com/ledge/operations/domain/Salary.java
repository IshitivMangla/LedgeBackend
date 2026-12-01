package com.ledge.operations.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "salaries")
public class Salary {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "voucher_id")
    private Long voucherId;

    @Column(name = "salary_month", nullable = false, length = 7)
    private String salaryMonth;

    @Column(name = "gross_earnings", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossEarnings;

    @Column(name = "pf_deduction", nullable = false, precision = 19, scale = 4)
    private BigDecimal pfDeduction = BigDecimal.ZERO;

    @Column(name = "esi_deduction", nullable = false, precision = 19, scale = 4)
    private BigDecimal esiDeduction = BigDecimal.ZERO;

    @Column(name = "pt_deduction", nullable = false, precision = 19, scale = 4)
    private BigDecimal ptDeduction = BigDecimal.ZERO;

    @Column(name = "tds_deduction", nullable = false, precision = 19, scale = 4)
    private BigDecimal tdsDeduction = BigDecimal.ZERO;

    @Column(name = "net_payable", nullable = false, precision = 19, scale = 4)
    private BigDecimal netPayable;

    @Column(nullable = false, length = 24)
    private String status = "POSTED";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(Long financialYearId) { this.financialYearId = financialYearId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getVoucherId() { return voucherId; }
    public void setVoucherId(Long voucherId) { this.voucherId = voucherId; }
    public String getSalaryMonth() { return salaryMonth; }
    public void setSalaryMonth(String salaryMonth) { this.salaryMonth = salaryMonth; }
    public BigDecimal getGrossEarnings() { return grossEarnings; }
    public void setGrossEarnings(BigDecimal grossEarnings) { this.grossEarnings = grossEarnings; }
    public BigDecimal getPfDeduction() { return pfDeduction; }
    public void setPfDeduction(BigDecimal pfDeduction) { this.pfDeduction = pfDeduction; }
    public BigDecimal getEsiDeduction() { return esiDeduction; }
    public void setEsiDeduction(BigDecimal esiDeduction) { this.esiDeduction = esiDeduction; }
    public BigDecimal getPtDeduction() { return ptDeduction; }
    public void setPtDeduction(BigDecimal ptDeduction) { this.ptDeduction = ptDeduction; }
    public BigDecimal getTdsDeduction() { return tdsDeduction; }
    public void setTdsDeduction(BigDecimal tdsDeduction) { this.tdsDeduction = tdsDeduction; }
    public BigDecimal getNetPayable() { return netPayable; }
    public void setNetPayable(BigDecimal netPayable) { this.netPayable = netPayable; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
