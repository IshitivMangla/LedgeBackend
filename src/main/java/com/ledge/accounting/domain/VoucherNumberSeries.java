package com.ledge.accounting.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "voucher_number_series")
public class VoucherNumberSeries {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "voucher_type_id", nullable = false)
    private Long voucherTypeId;

    @Column(name = "branch_id")
    private Long branchId;

    @Column(nullable = false, length = 32)
    private String prefix = "";

    @Column(nullable = false, length = 32)
    private String suffix = "";

    @Column(name = "next_number", nullable = false)
    private long nextNumber = 1L;

    @Column(nullable = false)
    private int padding = 4;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(Long financialYearId) { this.financialYearId = financialYearId; }
    public Long getVoucherTypeId() { return voucherTypeId; }
    public void setVoucherTypeId(Long voucherTypeId) { this.voucherTypeId = voucherTypeId; }
    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public String getPrefix() { return prefix; }
    public void setPrefix(String prefix) { this.prefix = prefix; }
    public String getSuffix() { return suffix; }
    public void setSuffix(String suffix) { this.suffix = suffix; }
    public long getNextNumber() { return nextNumber; }
    public void setNextNumber(long nextNumber) { this.nextNumber = nextNumber; }
    public int getPadding() { return padding; }
    public void setPadding(int padding) { this.padding = padding; }
}
