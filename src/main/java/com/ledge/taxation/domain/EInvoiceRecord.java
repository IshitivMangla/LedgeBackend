package com.ledge.taxation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "einvoice_records")
public class EInvoiceRecord {
    public enum Status { NOT_APPLICABLE, PENDING_INTEGRATION, SUBMITTED, GENERATED, CANCELLED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "sales_invoice_id", nullable = false, unique = true)
    private Long salesInvoiceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status = Status.PENDING_INTEGRATION;

    @Column(length = 128)
    private String irn;

    @Column(name = "ack_number", length = 64)
    private String ackNumber;

    @Column(name = "ack_date")
    private Instant ackDate;

    @Column(name = "signed_qr_code", columnDefinition = "TEXT")
    private String signedQrCode;

    @Column(name = "provider_name", length = 80)
    private String providerName;

    @Column(name = "error_message", length = 600)
    private String errorMessage;

    @Column(name = "raw_response", columnDefinition = "TEXT")
    private String rawResponse;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSalesInvoiceId() { return salesInvoiceId; }
    public void setSalesInvoiceId(Long salesInvoiceId) { this.salesInvoiceId = salesInvoiceId; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getIrn() { return irn; }
    public void setIrn(String irn) { this.irn = irn; }
    public String getAckNumber() { return ackNumber; }
    public void setAckNumber(String ackNumber) { this.ackNumber = ackNumber; }
    public Instant getAckDate() { return ackDate; }
    public void setAckDate(Instant ackDate) { this.ackDate = ackDate; }
    public String getSignedQrCode() { return signedQrCode; }
    public void setSignedQrCode(String signedQrCode) { this.signedQrCode = signedQrCode; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getRawResponse() { return rawResponse; }
    public void setRawResponse(String rawResponse) { this.rawResponse = rawResponse; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
