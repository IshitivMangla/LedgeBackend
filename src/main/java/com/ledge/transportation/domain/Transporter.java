package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "transporters")
public class Transporter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "ledger_id", nullable = false)
    private Long ledgerId;

    @Column(nullable = false, length = 48)
    private String code;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(length = 15)
    private String gstin;

    @Column(name = "transporter_id_code", length = 32)
    private String transporterIdCode;

    @Column(name = "contact_person", length = 140)
    private String contactPerson;

    @Column(length = 32)
    private String mobile;

    @Column(length = 160)
    private String email;

    @Column(length = 500)
    private String address;

    @Column(name = "payment_terms", length = 120)
    private String paymentTerms;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getLedgerId() { return ledgerId; }
    public void setLedgerId(Long ledgerId) { this.ledgerId = ledgerId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getTransporterIdCode() { return transporterIdCode; }
    public void setTransporterIdCode(String transporterIdCode) { this.transporterIdCode = transporterIdCode; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
