package com.ledge.operations.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "manufacturing_orders")
public class ManufacturingOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "bom_id", nullable = false)
    private Long bomId;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "order_number", nullable = false, length = 64)
    private String orderNumber;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "planned_qty", nullable = false, precision = 19, scale = 6)
    private BigDecimal plannedQty;

    @Column(name = "produced_qty", nullable = false, precision = 19, scale = 6)
    private BigDecimal producedQty = BigDecimal.ZERO;

    @Column(name = "labour_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal labourCost = BigDecimal.ZERO;

    @Column(name = "overhead_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal overheadCost = BigDecimal.ZERO;

    @Column(name = "total_production_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalProductionCost = BigDecimal.ZERO;

    @Column(name = "voucher_id")
    private Long voucherId;

    @Column(nullable = false, length = 24)
    private String status = "COMPLETED";

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(Long financialYearId) { this.financialYearId = financialYearId; }
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public String getOrderNumber() { return orderNumber; }
    public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public BigDecimal getPlannedQty() { return plannedQty; }
    public void setPlannedQty(BigDecimal plannedQty) { this.plannedQty = plannedQty; }
    public BigDecimal getProducedQty() { return producedQty; }
    public void setProducedQty(BigDecimal producedQty) { this.producedQty = producedQty; }
    public BigDecimal getLabourCost() { return labourCost; }
    public void setLabourCost(BigDecimal labourCost) { this.labourCost = labourCost; }
    public BigDecimal getOverheadCost() { return overheadCost; }
    public void setOverheadCost(BigDecimal overheadCost) { this.overheadCost = overheadCost; }
    public BigDecimal getTotalProductionCost() { return totalProductionCost; }
    public void setTotalProductionCost(BigDecimal totalProductionCost) { this.totalProductionCost = totalProductionCost; }
    public Long getVoucherId() { return voucherId; }
    public void setVoucherId(Long voucherId) { this.voucherId = voucherId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
