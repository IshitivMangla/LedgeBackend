package com.ledge.accounting.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bill_allocations")
public class BillAllocation {
    public enum AllocationType { NEW_REF, AGAINST_REF, ADVANCE, ON_ACCOUNT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "voucher_line_id", nullable = false)
    private Long voucherLineId;

    @Column(name = "ledger_id", nullable = false)
    private Long ledgerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "allocation_type", nullable = false, length = 24)
    private AllocationType allocationType;

    @Column(name = "reference_name", nullable = false, length = 80)
    private String referenceName;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "dr_cr", nullable = false, length = 2)
    private String drCr;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVoucherLineId() { return voucherLineId; }
    public void setVoucherLineId(Long voucherLineId) { this.voucherLineId = voucherLineId; }
    public Long getLedgerId() { return ledgerId; }
    public void setLedgerId(Long ledgerId) { this.ledgerId = ledgerId; }
    public AllocationType getAllocationType() { return allocationType; }
    public void setAllocationType(AllocationType allocationType) { this.allocationType = allocationType; }
    public String getReferenceName() { return referenceName; }
    public void setReferenceName(String referenceName) { this.referenceName = referenceName; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getDrCr() { return drCr; }
    public void setDrCr(String drCr) { this.drCr = drCr; }
}
