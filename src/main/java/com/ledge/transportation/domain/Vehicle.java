package com.ledge.transportation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    public enum VehicleType { TRUCK, TEMPO, TRAILER, CONTAINER, OTHER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "transporter_id")
    private Long transporterId;

    @Column(name = "vehicle_number", nullable = false, length = 32)
    private String vehicleNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 32)
    private VehicleType vehicleType = VehicleType.TRUCK;

    @Column(name = "owner_name", length = 140)
    private String ownerName;

    @Column(name = "owner_contact", length = 32)
    private String ownerContact;

    @Column(name = "capacity_kg", precision = 19, scale = 3)
    private BigDecimal capacityKg;

    @Column(name = "insurance_expiry")
    private LocalDate insuranceExpiry;

    @Column(name = "fitness_expiry")
    private LocalDate fitnessExpiry;

    @Column(name = "permit_expiry")
    private LocalDate permitExpiry;

    @Column(nullable = false, length = 24)
    private String status = "AVAILABLE";

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getTransporterId() { return transporterId; }
    public void setTransporterId(Long transporterId) { this.transporterId = transporterId; }
    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }
    public VehicleType getVehicleType() { return vehicleType; }
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getOwnerContact() { return ownerContact; }
    public void setOwnerContact(String ownerContact) { this.ownerContact = ownerContact; }
    public BigDecimal getCapacityKg() { return capacityKg; }
    public void setCapacityKg(BigDecimal capacityKg) { this.capacityKg = capacityKg; }
    public LocalDate getInsuranceExpiry() { return insuranceExpiry; }
    public void setInsuranceExpiry(LocalDate insuranceExpiry) { this.insuranceExpiry = insuranceExpiry; }
    public LocalDate getFitnessExpiry() { return fitnessExpiry; }
    public void setFitnessExpiry(LocalDate fitnessExpiry) { this.fitnessExpiry = fitnessExpiry; }
    public LocalDate getPermitExpiry() { return permitExpiry; }
    public void setPermitExpiry(LocalDate permitExpiry) { this.permitExpiry = permitExpiry; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
