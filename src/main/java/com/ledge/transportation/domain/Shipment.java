package com.ledge.transportation.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shipments")
public class Shipment {
    public enum ShipmentType { OUTBOUND, INBOUND }
    public enum TransportMode { ROAD, RAIL, AIR, SHIP }
    public enum FreightTerms { PAID_BY_SELLER, PAID_BY_BUYER, TO_PAY, THIRD_PARTY }
    public enum Status {
        DRAFT, PENDING_DOCUMENTATION, PENDING_EWAY_BILL, READY_FOR_DISPATCH,
        DISPATCHED, IN_TRANSIT, VEHICLE_CHANGED, OUT_FOR_DELIVERY,
        DELIVERED, PARTIALLY_DELIVERED, DELIVERY_FAILED, RETURNED, CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "shipment_number", nullable = false, length = 64)
    private String shipmentNumber;

    @Column(name = "shipment_date", nullable = false)
    private LocalDate shipmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipment_type", nullable = false, length = 16)
    private ShipmentType shipmentType = ShipmentType.OUTBOUND;

    @Column(name = "dispatch_location", nullable = false, length = 200)
    private String dispatchLocation;

    @Column(name = "destination_location", nullable = false, length = 200)
    private String destinationLocation;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "supplier_id")
    private Long supplierId;

    @Column(name = "transporter_id")
    private Long transporterId;

    @Column(name = "vehicle_id")
    private Long vehicleId;

    @Column(name = "driver_id")
    private Long driverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transport_mode", nullable = false, length = 16)
    private TransportMode transportMode = TransportMode.ROAD;

    @Column(name = "approximate_distance_km")
    private Integer approximateDistanceKm = 0;

    @Column(name = "lr_rr_number", length = 80)
    private String lrRrNumber;

    @Column(name = "lr_rr_date")
    private LocalDate lrRrDate;

    @Column(name = "consignment_number", length = 80)
    private String consignmentNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "freight_terms", nullable = false, length = 24)
    private FreightTerms freightTerms = FreightTerms.PAID_BY_SELLER;

    @Column(name = "expected_delivery")
    private LocalDate expectedDelivery;

    @Column(name = "actual_delivery")
    private Instant actualDelivery;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status = Status.DRAFT;

    @Column(length = 600)
    private String remarks;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ShipmentInvoice> invoices = new ArrayList<>();

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ShipmentItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("changedAt ASC, id ASC")
    private List<ShipmentStatusHistory> statusHistory = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public Long getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(Long financialYearId) { this.financialYearId = financialYearId; }
    public String getShipmentNumber() { return shipmentNumber; }
    public void setShipmentNumber(String shipmentNumber) { this.shipmentNumber = shipmentNumber; }
    public LocalDate getShipmentDate() { return shipmentDate; }
    public void setShipmentDate(LocalDate shipmentDate) { this.shipmentDate = shipmentDate; }
    public ShipmentType getShipmentType() { return shipmentType; }
    public void setShipmentType(ShipmentType shipmentType) { this.shipmentType = shipmentType; }
    public String getDispatchLocation() { return dispatchLocation; }
    public void setDispatchLocation(String dispatchLocation) { this.dispatchLocation = dispatchLocation; }
    public String getDestinationLocation() { return destinationLocation; }
    public void setDestinationLocation(String destinationLocation) { this.destinationLocation = destinationLocation; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getTransporterId() { return transporterId; }
    public void setTransporterId(Long transporterId) { this.transporterId = transporterId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public TransportMode getTransportMode() { return transportMode; }
    public void setTransportMode(TransportMode transportMode) { this.transportMode = transportMode; }
    public Integer getApproximateDistanceKm() { return approximateDistanceKm; }
    public void setApproximateDistanceKm(Integer approximateDistanceKm) { this.approximateDistanceKm = approximateDistanceKm; }
    public String getLrRrNumber() { return lrRrNumber; }
    public void setLrRrNumber(String lrRrNumber) { this.lrRrNumber = lrRrNumber; }
    public LocalDate getLrRrDate() { return lrRrDate; }
    public void setLrRrDate(LocalDate lrRrDate) { this.lrRrDate = lrRrDate; }
    public String getConsignmentNumber() { return consignmentNumber; }
    public void setConsignmentNumber(String consignmentNumber) { this.consignmentNumber = consignmentNumber; }
    public FreightTerms getFreightTerms() { return freightTerms; }
    public void setFreightTerms(FreightTerms freightTerms) { this.freightTerms = freightTerms; }
    public LocalDate getExpectedDelivery() { return expectedDelivery; }
    public void setExpectedDelivery(LocalDate expectedDelivery) { this.expectedDelivery = expectedDelivery; }
    public Instant getActualDelivery() { return actualDelivery; }
    public void setActualDelivery(Instant actualDelivery) { this.actualDelivery = actualDelivery; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<ShipmentInvoice> getInvoices() { return invoices; }
    public List<ShipmentItem> getItems() { return items; }
    public List<ShipmentStatusHistory> getStatusHistory() { return statusHistory; }
    public Instant getCreatedAt() { return createdAt; }
}
