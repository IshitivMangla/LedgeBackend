package com.ledge.operations.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "bill_of_materials")
public class BillOfMaterial {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "finished_product_id", nullable = false)
    private Long finishedProductId;

    @Column(name = "bom_code", nullable = false, length = 48)
    private String bomCode;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "output_quantity", nullable = false, precision = 19, scale = 6)
    private BigDecimal outputQuantity = BigDecimal.ONE;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<BomComponent> components = new ArrayList<>();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFinishedProductId() { return finishedProductId; }
    public void setFinishedProductId(Long finishedProductId) { this.finishedProductId = finishedProductId; }
    public String getBomCode() { return bomCode; }
    public void setBomCode(String bomCode) { this.bomCode = bomCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getOutputQuantity() { return outputQuantity; }
    public void setOutputQuantity(BigDecimal outputQuantity) { this.outputQuantity = outputQuantity; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<BomComponent> getComponents() { return components; }
}
