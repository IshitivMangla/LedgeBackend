package com.ledge.accounting.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "cost_centres")
public class CostCentre {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "cost_category_id")
    private Long costCategoryId;

    @Column(nullable = false, length = 48)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCostCategoryId() { return costCategoryId; }
    public void setCostCategoryId(Long costCategoryId) { this.costCategoryId = costCategoryId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
