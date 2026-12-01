package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "vehicle_movements")
public class VehicleMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "shipment_id", nullable = false)
    private Long shipmentId;

    @Column(name = "previous_vehicle_id")
    private Long previousVehicleId;

    @Column(name = "new_vehicle_id", nullable = false)
    private Long newVehicleId;

    @Column(length = 300)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
    public Long getPreviousVehicleId() { return previousVehicleId; }
    public void setPreviousVehicleId(Long previousVehicleId) { this.previousVehicleId = previousVehicleId; }
    public Long getNewVehicleId() { return newVehicleId; }
    public void setNewVehicleId(Long newVehicleId) { this.newVehicleId = newVehicleId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getChangedAt() { return changedAt; }
}
