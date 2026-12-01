package com.ledge.inventory.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {
    public enum ValuationMethod { FIFO, WEIGHTED_AVERAGE, STANDARD_COST }
    public enum Taxability { TAXABLE, EXEMPT, NIL_RATED, ZERO_RATED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "product_group_id")
    private Long productGroupId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "unit_id", nullable = false)
    private Unit unit;

    @Column(nullable = false, length = 64)
    private String sku;

    @Column(length = 80)
    private String barcode;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 600)
    private String description;

    @Column(name = "hsn_sac", length = 16)
    private String hsnSac;

    @Column(name = "gst_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal gstRate = new BigDecimal("18.0000");

    @Column(name = "cess_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal cessRate = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Taxability taxability = Taxability.TAXABLE;

    @Column(name = "purchase_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @Column(name = "selling_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal mrp = BigDecimal.ZERO;

    @Column(name = "reorder_level", nullable = false, precision = 19, scale = 6)
    private BigDecimal reorderLevel = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "valuation_method", nullable = false, length = 24)
    private ValuationMethod valuationMethod = ValuationMethod.WEIGHTED_AVERAGE;

    @Column(name = "allow_negative_stock", nullable = false)
    private boolean allowNegativeStock = false;

    @Column(name = "track_batches", nullable = false)
    private boolean trackBatches = false;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getProductGroupId() { return productGroupId; }
    public void setProductGroupId(Long productGroupId) { this.productGroupId = productGroupId; }
    public Unit getUnit() { return unit; }
    public void setUnit(Unit unit) { this.unit = unit; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHsnSac() { return hsnSac; }
    public void setHsnSac(String hsnSac) { this.hsnSac = hsnSac; }
    public BigDecimal getGstRate() { return gstRate; }
    public void setGstRate(BigDecimal gstRate) { this.gstRate = gstRate; }
    public BigDecimal getCessRate() { return cessRate; }
    public void setCessRate(BigDecimal cessRate) { this.cessRate = cessRate; }
    public Taxability getTaxability() { return taxability; }
    public void setTaxability(Taxability taxability) { this.taxability = taxability; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public BigDecimal getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }
    public BigDecimal getMrp() { return mrp; }
    public void setMrp(BigDecimal mrp) { this.mrp = mrp; }
    public BigDecimal getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(BigDecimal reorderLevel) { this.reorderLevel = reorderLevel; }
    public ValuationMethod getValuationMethod() { return valuationMethod; }
    public void setValuationMethod(ValuationMethod valuationMethod) { this.valuationMethod = valuationMethod; }
    public boolean isAllowNegativeStock() { return allowNegativeStock; }
    public void setAllowNegativeStock(boolean allowNegativeStock) { this.allowNegativeStock = allowNegativeStock; }
    public boolean isTrackBatches() { return trackBatches; }
    public void setTrackBatches(boolean trackBatches) { this.trackBatches = trackBatches; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
