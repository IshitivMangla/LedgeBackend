package com.ledge.company.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "companies")
public class Company {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "legal_name", length = 200)
    private String legalName;

    @Column(name = "business_address", length = 500)
    private String businessAddress;

    @Column(name = "registered_address", length = 500)
    private String registeredAddress;

    @Column(name = "state_name", nullable = false, length = 80)
    private String stateName;

    @Column(name = "state_code", nullable = false, length = 4)
    private String stateCode;

    @Column(nullable = false, length = 80)
    private String country = "India";

    @Column(length = 160)
    private String email;

    @Column(length = 32)
    private String phone;

    @Column(length = 16)
    private String pan;

    @Column(length = 15)
    private String gstin;

    @Column(name = "gst_registration_type", nullable = false, length = 32)
    private String gstRegistrationType = "REGULAR";

    @Column(name = "base_currency", nullable = false, length = 8)
    private String baseCurrency = "INR";

    @Column(name = "decimal_precision", nullable = false)
    private int decimalPrecision = 2;

    @Column(name = "date_format", nullable = false, length = 24)
    private String dateFormat = "dd-MM-yyyy";

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean archived = false;

    @Column(nullable = false)
    private boolean locked = false;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public String getBusinessAddress() { return businessAddress; }
    public void setBusinessAddress(String businessAddress) { this.businessAddress = businessAddress; }
    public String getRegisteredAddress() { return registeredAddress; }
    public void setRegisteredAddress(String registeredAddress) { this.registeredAddress = registeredAddress; }
    public String getStateName() { return stateName; }
    public void setStateName(String stateName) { this.stateName = stateName; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getGstRegistrationType() { return gstRegistrationType; }
    public void setGstRegistrationType(String gstRegistrationType) { this.gstRegistrationType = gstRegistrationType; }
    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }
    public int getDecimalPrecision() { return decimalPrecision; }
    public void setDecimalPrecision(int decimalPrecision) { this.decimalPrecision = decimalPrecision; }
    public String getDateFormat() { return dateFormat; }
    public void setDateFormat(String dateFormat) { this.dateFormat = dateFormat; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
