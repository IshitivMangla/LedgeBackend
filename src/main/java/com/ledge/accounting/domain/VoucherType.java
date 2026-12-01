package com.ledge.accounting.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "voucher_types")
public class VoucherType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(name = "affects_accounts", nullable = false)
    private boolean affectsAccounts = true;

    @Column(name = "affects_inventory", nullable = false)
    private boolean affectsInventory = false;

    @Column(name = "numbering_mode", nullable = false, length = 20)
    private String numberingMode = "AUTOMATIC";

    @Column(name = "system_type", nullable = false)
    private boolean systemType = true;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public boolean isAffectsAccounts() { return affectsAccounts; }
    public void setAffectsAccounts(boolean affectsAccounts) { this.affectsAccounts = affectsAccounts; }
    public boolean isAffectsInventory() { return affectsInventory; }
    public void setAffectsInventory(boolean affectsInventory) { this.affectsInventory = affectsInventory; }
    public String getNumberingMode() { return numberingMode; }
    public void setNumberingMode(String numberingMode) { this.numberingMode = numberingMode; }
    public boolean isSystemType() { return systemType; }
    public void setSystemType(boolean systemType) { this.systemType = systemType; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
