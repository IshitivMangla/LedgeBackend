package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "proof_of_delivery")
public class ProofOfDelivery {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "delivery_confirmation_id", nullable = false)
    private Long deliveryConfirmationId;

    @Column(name = "document_name", nullable = false, length = 200)
    private String documentName;

    @Column(name = "document_ref", length = 400)
    private String documentRef;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getDeliveryConfirmationId() { return deliveryConfirmationId; }
    public void setDeliveryConfirmationId(Long deliveryConfirmationId) { this.deliveryConfirmationId = deliveryConfirmationId; }
    public String getDocumentName() { return documentName; }
    public void setDocumentName(String documentName) { this.documentName = documentName; }
    public String getDocumentRef() { return documentRef; }
    public void setDocumentRef(String documentRef) { this.documentRef = documentRef; }
    public Instant getUploadedAt() { return uploadedAt; }
}
