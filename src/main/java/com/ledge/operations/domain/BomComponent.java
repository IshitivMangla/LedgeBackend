package com.ledge.operations.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "bom_components")
public class BomComponent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bom_id", nullable = false)
    private BillOfMaterial bom;

    @Column(name = "raw_product_id", nullable = false)
    private Long rawProductId;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal quantity;

    public Long getId() { return id; }
    public BillOfMaterial getBom() { return bom; }
    public void setBom(BillOfMaterial bom) { this.bom = bom; }
    public Long getRawProductId() { return rawProductId; }
    public void setRawProductId(Long rawProductId) { this.rawProductId = rawProductId; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
}
