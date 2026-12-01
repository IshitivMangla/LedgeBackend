package com.ledge.party.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "suppliers")
public class Supplier {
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

    @Column(name = "contact_person", length = 140)
    private String contactPerson;

    @Column(length = 32)
    private String mobile;

    @Column(length = 160)
    private String email;

    @Column(name = "billing_address", length = 500)
    private String billingAddress;

    @Column(name = "state_name", nullable = false, length = 80)
    private String stateName;

    @Column(name = "state_code", nullable = false, length = 4)
    private String stateCode;

    @Column(length = 15)
    private String gstin;

    @Column(length = 16)
    private String pan;

    @Column(name = "msme_registered", nullable = false)
    private boolean msmeRegistered = false;

    @Column(name = "msme_udyam_no", length = 40)
    private String msmeUdyamNo;

    @Column(length = 60)
    private String category;

    @Column(name = "credit_days")
    private Integer creditDays = 30;

    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal openingBalance = BigDecimal.ZERO;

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
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getBillingAddress() { return billingAddress; }
    public void setBillingAddress(String billingAddress) { this.billingAddress = billingAddress; }
    public String getStateName() { return stateName; }
    public void setStateName(String stateName) { this.stateName = stateName; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
    public boolean isMsmeRegistered() { return msmeRegistered; }
    public void setMsmeRegistered(boolean msmeRegistered) { this.msmeRegistered = msmeRegistered; }
    public String getMsmeUdyamNo() { return msmeUdyamNo; }
    public void setMsmeUdyamNo(String msmeUdyamNo) { this.msmeUdyamNo = msmeUdyamNo; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Integer getCreditDays() { return creditDays; }
    public void setCreditDays(Integer creditDays) { this.creditDays = creditDays; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
