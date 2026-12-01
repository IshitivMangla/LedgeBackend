package com.ledge.accounting.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "account_groups")
public class AccountGroup {
    public enum Nature { ASSET, LIABILITY, INCOME, EXPENSE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "parent_group_id")
    private Long parentGroupId;

    @Column(nullable = false, length = 48)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Nature nature;

    @Column(name = "affects_gross_profit", nullable = false)
    private boolean affectsGrossProfit = false;

    @Column(name = "system_group", nullable = false)
    private boolean systemGroup = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getParentGroupId() { return parentGroupId; }
    public void setParentGroupId(Long parentGroupId) { this.parentGroupId = parentGroupId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Nature getNature() { return nature; }
    public void setNature(Nature nature) { this.nature = nature; }
    public boolean isAffectsGrossProfit() { return affectsGrossProfit; }
    public void setAffectsGrossProfit(boolean affectsGrossProfit) { this.affectsGrossProfit = affectsGrossProfit; }
    public boolean isSystemGroup() { return systemGroup; }
    public void setSystemGroup(boolean systemGroup) { this.systemGroup = systemGroup; }
    public Instant getCreatedAt() { return createdAt; }
}
