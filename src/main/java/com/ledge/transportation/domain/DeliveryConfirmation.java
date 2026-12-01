package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "delivery_confirmations")
public class DeliveryConfirmation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "shipment_id", nullable = false, unique = true)
    private Long shipmentId;

    @Column(name = "received_by", nullable = false, length = 160)
    private String receivedBy;

    @Column(name = "delivered_at", nullable = false)
    private Instant deliveredAt = Instant.now();

    @Column(name = "partial_delivery", nullable = false)
    private boolean partialDelivery = false;

    @Column(name = "shortage_noted", nullable = false)
    private boolean shortageNoted = false;

    @Column(name = "damage_noted", nullable = false)
    private boolean damageNoted = false;

    @Column(length = 600)
    private String remarks;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public String getReceivedBy() { return receivedBy; }
    public void setReceivedBy(String receivedBy) { this.receivedBy = receivedBy; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public boolean isPartialDelivery() { return partialDelivery; }
    public void setPartialDelivery(boolean partialDelivery) { this.partialDelivery = partialDelivery; }
    public boolean isShortageNoted() { return shortageNoted; }
    public void setShortageNoted(boolean shortageNoted) { this.shortageNoted = shortageNoted; }
    public boolean isDamageNoted() { return damageNoted; }
    public void setDamageNoted(boolean damageNoted) { this.damageNoted = damageNoted; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
