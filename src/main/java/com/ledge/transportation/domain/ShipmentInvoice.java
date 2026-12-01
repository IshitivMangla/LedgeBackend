package com.ledge.transportation.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "shipment_invoices")
public class ShipmentInvoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

    @Column(name = "sales_invoice_id")
    private Long salesInvoiceId;

    @Column(name = "purchase_invoice_id")
    private Long purchaseInvoiceId;

    @Column(name = "allocated_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal allocatedAmount = BigDecimal.ZERO;

    @Column(name = "allocated_weight_kg", nullable = false, precision = 19, scale = 3)
    private BigDecimal allocatedWeightKg = BigDecimal.ZERO;

    @Column(name = "allocated_packages", nullable = false)
    private int allocatedPackages = 0;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Shipment getShipment() { return shipment; }
    public void setShipment(Shipment shipment) { this.shipment = shipment; }
    public Long getSalesInvoiceId() { return salesInvoiceId; }
    public void setSalesInvoiceId(Long salesInvoiceId) { this.salesInvoiceId = salesInvoiceId; }
    public Long getPurchaseInvoiceId() { return purchaseInvoiceId; }
    public void setPurchaseInvoiceId(Long purchaseInvoiceId) { this.purchaseInvoiceId = purchaseInvoiceId; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public BigDecimal getAllocatedWeightKg() { return allocatedWeightKg; }
    public void setAllocatedWeightKg(BigDecimal allocatedWeightKg) { this.allocatedWeightKg = allocatedWeightKg; }
    public int getAllocatedPackages() { return allocatedPackages; }
    public void setAllocatedPackages(int allocatedPackages) { this.allocatedPackages = allocatedPackages; }
}
