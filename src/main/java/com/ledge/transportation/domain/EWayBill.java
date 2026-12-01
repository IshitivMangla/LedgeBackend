package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "eway_bills")
public class EWayBill {
    public enum Status {
        NOT_APPLICABLE, PENDING_SUBMISSION, GENERATED, EXTENDED, CANCELLED, EXPIRED, REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "sales_invoice_id")
    private Long salesInvoiceId;

    @Column(name = "eway_bill_required", nullable = false)
    private boolean ewayBillRequired = true;

    @Column(name = "exemption_reason", length = 200)
    private String exemptionReason;

    @Column(name = "ewb_number", length = 32)
    private String ewbNumber;

    @Column(name = "generated_date")
    private Instant generatedDate;

    @Column(name = "valid_upto")
    private Instant validUpto;

    @Column(name = "transporter_id_code", length = 32)
    private String transporterIdCode;

    @Column(name = "vehicle_number", length = 32)
    private String vehicleNumber;

    @Column(name = "transport_mode", nullable = false, length = 16)
    private String transportMode = "ROAD";

    @Column(name = "distance_km")
    private Integer distanceKm = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status = Status.PENDING_SUBMISSION;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public Long getSalesInvoiceId() { return salesInvoiceId; }
    public void setSalesInvoiceId(Long salesInvoiceId) { this.salesInvoiceId = salesInvoiceId; }
    public boolean isEwayBillRequired() { return ewayBillRequired; }
    public void setEwayBillRequired(boolean ewayBillRequired) { this.ewayBillRequired = ewayBillRequired; }
    public String getExemptionReason() { return exemptionReason; }
    public void setExemptionReason(String exemptionReason) { this.exemptionReason = exemptionReason; }
    public String getEwbNumber() { return ewbNumber; }
    public void setEwbNumber(String ewbNumber) { this.ewbNumber = ewbNumber; }
    public Instant getGeneratedDate() { return generatedDate; }
    public void setGeneratedDate(Instant generatedDate) { this.generatedDate = generatedDate; }
    public Instant getValidUpto() { return validUpto; }
    public void setValidUpto(Instant validUpto) { this.validUpto = validUpto; }
    public String getTransporterIdCode() { return transporterIdCode; }
    public void setTransporterIdCode(String transporterIdCode) { this.transporterIdCode = transporterIdCode; }
    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }
    public String getTransportMode() { return transportMode; }
    public void setTransportMode(String transportMode) { this.transportMode = transportMode; }
    public Integer getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Integer distanceKm) { this.distanceKm = distanceKm; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
