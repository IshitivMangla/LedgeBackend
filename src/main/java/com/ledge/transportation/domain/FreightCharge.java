package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "freight_charges")
public class FreightCharge {
    public enum PaidBy { SELLER, BUYER, THIRD_PARTY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "shipment_id", nullable = false)
    private Long shipmentId;

    @Column(name = "charge_type", nullable = false, length = 32)
    private String chargeType = "FREIGHT";

    @Enumerated(EnumType.STRING)
    @Column(name = "paid_by", nullable = false, length = 24)
    private PaidBy paidBy = PaidBy.SELLER;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "loading_charge", nullable = false, precision = 19, scale = 4)
    private BigDecimal loadingCharge = BigDecimal.ZERO;

    @Column(name = "unloading_charge", nullable = false, precision = 19, scale = 4)
    private BigDecimal unloadingCharge = BigDecimal.ZERO;

    @Column(name = "packaging_charge", nullable = false, precision = 19, scale = 4)
    private BigDecimal packagingCharge = BigDecimal.ZERO;

    @Column(name = "insurance_charge", nullable = false, precision = 19, scale = 4)
    private BigDecimal insuranceCharge = BigDecimal.ZERO;

    @Column(name = "total_freight", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalFreight = BigDecimal.ZERO;

    @Column(name = "voucher_id")
    private Long voucherId;

    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus = "UNPAID";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public String getChargeType() { return chargeType; }
    public void setChargeType(String chargeType) { this.chargeType = chargeType; }
    public PaidBy getPaidBy() { return paidBy; }
    public void setPaidBy(PaidBy paidBy) { this.paidBy = paidBy; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getLoadingCharge() { return loadingCharge; }
    public void setLoadingCharge(BigDecimal loadingCharge) { this.loadingCharge = loadingCharge; }
    public BigDecimal getUnloadingCharge() { return unloadingCharge; }
    public void setUnloadingCharge(BigDecimal unloadingCharge) { this.unloadingCharge = unloadingCharge; }
    public BigDecimal getPackagingCharge() { return packagingCharge; }
    public void setPackagingCharge(BigDecimal packagingCharge) { this.packagingCharge = packagingCharge; }
    public BigDecimal getInsuranceCharge() { return insuranceCharge; }
    public void setInsuranceCharge(BigDecimal insuranceCharge) { this.insuranceCharge = insuranceCharge; }
    public BigDecimal getTotalFreight() { return totalFreight; }
    public void setTotalFreight(BigDecimal totalFreight) { this.totalFreight = totalFreight; }
    public Long getVoucherId() { return voucherId; }
    public void setVoucherId(Long voucherId) { this.voucherId = voucherId; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public Instant getCreatedAt() { return createdAt; }
}
