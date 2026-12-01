package com.ledge.transportation.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.transportation.domain.*;
import com.ledge.transportation.service.TransportationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/transport")
public class TransportationController {
    private final TransportationService service;

    public TransportationController(TransportationService service) {
        this.service = service;
    }

    public record TransporterRequest(
            @NotBlank String code,
            @NotBlank String name,
            String gstin,
            String transporterIdCode,
            String contactPerson,
            String mobile,
            String email,
            String address
    ) {}

    public record VehicleRequest(
            Long transporterId,
            @NotBlank String vehicleNumber,
            Vehicle.VehicleType vehicleType,
            String ownerName,
            String ownerContact,
            BigDecimal capacityKg,
            LocalDate insuranceExpiry,
            LocalDate fitnessExpiry,
            LocalDate permitExpiry
    ) {}

    public record DriverRequest(
            @NotBlank String name,
            @NotBlank String mobile,
            @NotBlank String licenceNumber,
            LocalDate licenceExpiry,
            String address,
            String emergencyContact,
            Long assignedVehicleId
    ) {}

    public record CreateShipmentRequest(
            @NotNull LocalDate shipmentDate,
            Shipment.ShipmentType shipmentType,
            @NotBlank String dispatchLocation,
            @NotBlank String destinationLocation,
            Long customerId,
            Long supplierId,
            Long transporterId,
            Long vehicleId,
            Long driverId,
            Shipment.TransportMode transportMode,
            Integer approximateDistanceKm,
            String lrRrNumber,
            LocalDate lrRrDate,
            Shipment.FreightTerms freightTerms,
            LocalDate expectedDelivery,
            String remarks,
            List<TransportationService.InvoiceAllocationInput> invoices,
            List<TransportationService.ShipmentItemInput> items,
            BigDecimal freightAmount,
            BigDecimal loadingCharge,
            BigDecimal unloadingCharge,
            BigDecimal insuranceCharge,
            FreightCharge.PaidBy freightPaidBy
    ) {}

    public record DeliveryRequest(
            @NotBlank String receivedBy,
            boolean partialDelivery,
            String remarks,
            String podDocumentName,
            String podDocumentRef,
            List<TransportationService.DeliveryItemOutcome> items
    ) {}

    @GetMapping("/transporters")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<Transporter> transporters() {
        return service.listTransporters(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/transporters")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Transporter createTransporter(@Valid @RequestBody TransporterRequest req) {
        return service.createTransporter(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.code(), req.name(), req.gstin(), req.transporterIdCode(),
                req.contactPerson(), req.mobile(), req.email(), req.address()
        );
    }

    @GetMapping("/vehicles")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<Vehicle> vehicles() {
        return service.listVehicles(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/vehicles")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Vehicle createVehicle(@Valid @RequestBody VehicleRequest req) {
        return service.createVehicle(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.transporterId(), req.vehicleNumber(), req.vehicleType(),
                req.ownerName(), req.ownerContact(), req.capacityKg(),
                req.insuranceExpiry(), req.fitnessExpiry(), req.permitExpiry()
        );
    }

    @GetMapping("/drivers")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<Driver> drivers() {
        return service.listDrivers(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/drivers")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Driver createDriver(@Valid @RequestBody DriverRequest req) {
        return service.createDriver(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.name(), req.mobile(), req.licenceNumber(), req.licenceExpiry(),
                req.address(), req.emergencyContact(), req.assignedVehicleId()
        );
    }

    @GetMapping("/shipments")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<Shipment> shipments() {
        return service.listShipments(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/shipments")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Shipment createShipment(@Valid @RequestBody CreateShipmentRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.createShipment(new TransportationService.CreateShipmentCommand(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.shipmentDate(), req.shipmentType(), req.dispatchLocation(), req.destinationLocation(),
                req.customerId(), req.supplierId(), req.transporterId(), req.vehicleId(), req.driverId(),
                req.transportMode(), req.approximateDistanceKm(), req.lrRrNumber(), req.lrRrDate(),
                req.freightTerms(), req.expectedDelivery(), req.remarks(),
                req.invoices(), req.items(),
                req.freightAmount(), req.loadingCharge(), req.unloadingCharge(),
                req.insuranceCharge(), req.freightPaidBy()
        ));
    }

    @PostMapping("/shipments/{id}/status")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Shipment updateStatus(
            @PathVariable Long id,
            @RequestParam Shipment.Status status,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String remarks
    ) {
        return service.updateStatus(
                TenantContextHolder.requireCompanyContext().companyId(), id, status, location, remarks
        );
    }

    @PostMapping("/shipments/{id}/replace-vehicle")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public Shipment replaceVehicle(
            @PathVariable Long id,
            @RequestParam Long newVehicleId,
            @RequestParam(required = false) String reason
    ) {
        return service.replaceVehicle(
                TenantContextHolder.requireCompanyContext().companyId(), id, newVehicleId, reason
        );
    }

    @PostMapping("/shipments/{id}/delivery")
    @PreAuthorize("hasAuthority('TRANSPORT_WRITE')")
    public DeliveryConfirmation confirmDelivery(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryRequest req
    ) {
        return service.confirmDelivery(
                TenantContextHolder.requireCompanyContext().companyId(),
                id, req.receivedBy(), req.partialDelivery(), req.remarks(),
                req.podDocumentName(), req.podDocumentRef(), req.items()
        );
    }

    @PostMapping("/shipments/{id}/eway-bill/submit")
    @PreAuthorize("hasAuthority('TAX_MANAGE')")
    public EWayBill submitEWayBill(@PathVariable Long id) {
        return service.submitEWayBill(TenantContextHolder.requireCompanyContext().companyId(), id);
    }

    @GetMapping("/eway-bills")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<EWayBill> ewayBills() {
        return service.listEWayBills(TenantContextHolder.requireCompanyContext().companyId());
    }

    @GetMapping("/freight-charges")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public List<FreightCharge> freightCharges() {
        return service.listFreightCharges(TenantContextHolder.requireCompanyContext().companyId());
    }

    @GetMapping("/reports/summary")
    @PreAuthorize("hasAuthority('TRANSPORT_VIEW')")
    public TransportationService.TransportReportSummary summary() {
        return service.getSummary(TenantContextHolder.requireCompanyContext().companyId());
    }
}
