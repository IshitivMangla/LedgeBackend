package com.ledge.transportation.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.BillAllocation;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.GstinValidator;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.taxation.service.GstCalculationService;
import com.ledge.transportation.domain.*;
import com.ledge.transportation.integration.EWayBillAdapter;
import com.ledge.transportation.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class TransportationService {
    private final TransporterRepository transporterRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final ShipmentRepository shipmentRepository;
    private final FreightChargeRepository freightChargeRepository;
    private final EWayBillRepository eWayBillRepository;
    private final VehicleMovementRepository vehicleMovementRepository;
    private final DeliveryConfirmationRepository deliveryConfirmationRepository;
    private final ProofOfDeliveryRepository podRepository;
    private final AccountGroupRepository accountGroupRepository;
    private final LedgerRepository ledgerRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository fyRepository;
    private final ChartOfAccountsService coaService;
    private final AccountingPostingService postingService;
    private final GstCalculationService gstCalculationService;
    private final EWayBillAdapter eWayBillAdapter;
    private final AuditService auditService;

    public TransportationService(
            TransporterRepository transporterRepository,
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            ShipmentRepository shipmentRepository,
            FreightChargeRepository freightChargeRepository,
            EWayBillRepository eWayBillRepository,
            VehicleMovementRepository vehicleMovementRepository,
            DeliveryConfirmationRepository deliveryConfirmationRepository,
            ProofOfDeliveryRepository podRepository,
            AccountGroupRepository accountGroupRepository,
            LedgerRepository ledgerRepository,
            BranchRepository branchRepository,
            FinancialYearRepository fyRepository,
            ChartOfAccountsService coaService,
            AccountingPostingService postingService,
            GstCalculationService gstCalculationService,
            EWayBillAdapter eWayBillAdapter,
            AuditService auditService
    ) {
        this.transporterRepository = transporterRepository;
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.shipmentRepository = shipmentRepository;
        this.freightChargeRepository = freightChargeRepository;
        this.eWayBillRepository = eWayBillRepository;
        this.vehicleMovementRepository = vehicleMovementRepository;
        this.deliveryConfirmationRepository = deliveryConfirmationRepository;
        this.podRepository = podRepository;
        this.accountGroupRepository = accountGroupRepository;
        this.ledgerRepository = ledgerRepository;
        this.branchRepository = branchRepository;
        this.fyRepository = fyRepository;
        this.coaService = coaService;
        this.postingService = postingService;
        this.gstCalculationService = gstCalculationService;
        this.eWayBillAdapter = eWayBillAdapter;
        this.auditService = auditService;
    }

    public record InvoiceAllocationInput(
            Long salesInvoiceId,
            Long purchaseInvoiceId,
            BigDecimal allocatedAmount,
            BigDecimal allocatedWeightKg,
            int allocatedPackages
    ) {}

    public record ShipmentItemInput(
            Long productId,
            String hsnSac,
            String description,
            BigDecimal quantity,
            BigDecimal grossWeightKg,
            BigDecimal netWeightKg,
            Integer packageCount,
            BigDecimal declaredValue
    ) {}

    public record CreateShipmentCommand(
            Long companyId,
            Long branchId,
            Long financialYearId,
            LocalDate shipmentDate,
            Shipment.ShipmentType shipmentType,
            String dispatchLocation,
            String destinationLocation,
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
            List<InvoiceAllocationInput> invoices,
            List<ShipmentItemInput> items,
            BigDecimal freightAmount,
            BigDecimal loadingCharge,
            BigDecimal unloadingCharge,
            BigDecimal insuranceCharge,
            FreightCharge.PaidBy freightPaidBy
    ) {}

    public record DeliveryItemOutcome(
            Long shipmentItemId,
            BigDecimal deliveredQuantity,
            BigDecimal damagedQuantity,
            BigDecimal shortageQuantity
    ) {}

    public record TransportReportSummary(
            long totalShipments,
            long inTransitCount,
            long deliveredCount,
            long pendingEwayBillCount,
            BigDecimal totalFreightSpend
    ) {}

    @Transactional(readOnly = true)
    public List<Transporter> listTransporters(Long companyId) {
        return transporterRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional
    public Transporter createTransporter(
            Long companyId, String code, String name, String gstin,
            String transporterIdCode, String contactPerson, String mobile, String email, String address
    ) {
        if (gstin != null && !gstin.isBlank() && !GstinValidator.isValidGstin(gstin)) {
            throw new BusinessException("Invalid transporter GSTIN");
        }
        String normCode = code.trim().toUpperCase();
        AccountGroup creditors = accountGroupRepository.findByCompanyIdAndCode(companyId, "SUNDRY_CREDITORS")
                .orElseThrow(() -> new BusinessException("SUNDRY_CREDITORS group missing"));

        Ledger ledger = coaService.createLedger(
                companyId, creditors.getId(), "TRNS_" + normCode, name.trim() + " (Transporter)",
                normCode, "Transporter payable ledger", MoneyUtils.ZERO, Ledger.DrCr.CR,
                null, 30, true, false
        );

        Transporter t = new Transporter();
        t.setCompanyId(companyId);
        t.setLedgerId(ledger.getId());
        t.setCode(normCode);
        t.setName(name.trim());
        t.setGstin(gstin != null ? gstin.trim().toUpperCase() : null);
        t.setTransporterIdCode(transporterIdCode);
        t.setContactPerson(contactPerson);
        t.setMobile(mobile);
        t.setEmail(email);
        t.setAddress(address);
        return transporterRepository.save(t);
    }

    @Transactional(readOnly = true)
    public List<Vehicle> listVehicles(Long companyId) {
        return vehicleRepository.findByCompanyIdAndActiveTrueOrderByVehicleNumberAsc(companyId);
    }

    @Transactional
    public Vehicle createVehicle(
            Long companyId, Long transporterId, String vehicleNumber, Vehicle.VehicleType vehicleType,
            String ownerName, String ownerContact, BigDecimal capacityKg,
            LocalDate insuranceExpiry, LocalDate fitnessExpiry, LocalDate permitExpiry
    ) {
        Vehicle v = new Vehicle();
        v.setCompanyId(companyId);
        v.setTransporterId(transporterId);
        v.setVehicleNumber(vehicleNumber.trim().toUpperCase());
        v.setVehicleType(vehicleType != null ? vehicleType : Vehicle.VehicleType.TRUCK);
        v.setOwnerName(ownerName);
        v.setOwnerContact(ownerContact);
        v.setCapacityKg(capacityKg);
        v.setInsuranceExpiry(insuranceExpiry);
        v.setFitnessExpiry(fitnessExpiry);
        v.setPermitExpiry(permitExpiry);
        return vehicleRepository.save(v);
    }

    @Transactional(readOnly = true)
    public List<Driver> listDrivers(Long companyId) {
        return driverRepository.findByCompanyIdOrderByNameAsc(companyId);
    }

    @Transactional
    public Driver createDriver(
            Long companyId, String name, String mobile, String licenceNumber,
            LocalDate licenceExpiry, String address, String emergencyContact, Long assignedVehicleId
    ) {
        Driver d = new Driver();
        d.setCompanyId(companyId);
        d.setName(name.trim());
        d.setMobile(mobile.trim());
        d.setLicenceNumber(licenceNumber.trim().toUpperCase());
        d.setLicenceExpiry(licenceExpiry);
        d.setAddress(address);
        d.setEmergencyContact(emergencyContact);
        d.setAssignedVehicleId(assignedVehicleId);
        return driverRepository.save(d);
    }

    @Transactional(readOnly = true)
    public List<Shipment> listShipments(Long companyId) {
        return shipmentRepository.findByCompanyIdOrderByShipmentDateDescIdDesc(companyId);
    }

    @Transactional
    public Shipment createShipment(CreateShipmentCommand cmd) {
        FinancialYear fy = resolveFy(cmd.companyId(), cmd.financialYearId());
        Branch branch = resolveBranch(cmd.companyId(), cmd.branchId());

        Transporter transporter = cmd.transporterId() != null
                ? transporterRepository.findByIdAndCompanyId(cmd.transporterId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Transporter not found"))
                : null;
        Vehicle vehicle = cmd.vehicleId() != null
                ? vehicleRepository.findByIdAndCompanyId(cmd.vehicleId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Vehicle not found"))
                : null;
        if (cmd.driverId() != null) {
            driverRepository.findByIdAndCompanyId(cmd.driverId(), cmd.companyId())
                    .orElseThrow(() -> new BusinessException("Driver not found"));
        }

        Shipment shipment = new Shipment();
        shipment.setCompanyId(cmd.companyId());
        shipment.setBranchId(branch.getId());
        shipment.setFinancialYearId(fy.getId());
        shipment.setShipmentNumber("SHP-" + System.currentTimeMillis());
        shipment.setShipmentDate(cmd.shipmentDate());
        shipment.setShipmentType(cmd.shipmentType() != null ? cmd.shipmentType() : Shipment.ShipmentType.OUTBOUND);
        shipment.setDispatchLocation(cmd.dispatchLocation().trim());
        shipment.setDestinationLocation(cmd.destinationLocation().trim());
        shipment.setCustomerId(cmd.customerId());
        shipment.setSupplierId(cmd.supplierId());
        shipment.setTransporterId(cmd.transporterId());
        shipment.setVehicleId(cmd.vehicleId());
        shipment.setDriverId(cmd.driverId());
        shipment.setTransportMode(cmd.transportMode() != null ? cmd.transportMode() : Shipment.TransportMode.ROAD);
        shipment.setApproximateDistanceKm(cmd.approximateDistanceKm() != null ? cmd.approximateDistanceKm() : 0);
        shipment.setLrRrNumber(cmd.lrRrNumber());
        shipment.setLrRrDate(cmd.lrRrDate());
        shipment.setFreightTerms(cmd.freightTerms() != null ? cmd.freightTerms() : Shipment.FreightTerms.PAID_BY_SELLER);
        shipment.setExpectedDelivery(cmd.expectedDelivery());
        shipment.setRemarks(cmd.remarks());

        BigDecimal totalConsignmentValue = MoneyUtils.ZERO;
        if (cmd.invoices() != null) {
            for (InvoiceAllocationInput invIn : cmd.invoices()) {
                ShipmentInvoice si = new ShipmentInvoice();
                si.setCompanyId(cmd.companyId());
                si.setShipment(shipment);
                si.setSalesInvoiceId(invIn.salesInvoiceId());
                si.setPurchaseInvoiceId(invIn.purchaseInvoiceId());
                si.setAllocatedAmount(MoneyUtils.scale(invIn.allocatedAmount()));
                si.setAllocatedWeightKg(invIn.allocatedWeightKg() != null ? invIn.allocatedWeightKg() : BigDecimal.ZERO);
                si.setAllocatedPackages(invIn.allocatedPackages());
                shipment.getInvoices().add(si);
                totalConsignmentValue = totalConsignmentValue.add(si.getAllocatedAmount());
            }
        }

        if (cmd.items() != null) {
            BigDecimal itemsDeclared = MoneyUtils.ZERO;
            for (ShipmentItemInput itemIn : cmd.items()) {
                ShipmentItem item = new ShipmentItem();
                item.setShipment(shipment);
                item.setProductId(itemIn.productId());
                item.setHsnSac(itemIn.hsnSac());
                item.setDescription(itemIn.description());
                item.setQuantity(itemIn.quantity());
                item.setGrossWeightKg(itemIn.grossWeightKg() != null ? itemIn.grossWeightKg() : BigDecimal.ZERO);
                item.setNetWeightKg(itemIn.netWeightKg() != null ? itemIn.netWeightKg() : BigDecimal.ZERO);
                item.setPackageCount(itemIn.packageCount() != null ? itemIn.packageCount() : 1);
                item.setDeclaredValue(MoneyUtils.scale(itemIn.declaredValue()));
                shipment.getItems().add(item);
                itemsDeclared = itemsDeclared.add(item.getDeclaredValue());
            }
            if (MoneyUtils.isZero(totalConsignmentValue)) {
                totalConsignmentValue = itemsDeclared;
            }
        }

        // Configurable E-Way Bill threshold check (never hardcoded permanently)
        BigDecimal ewbThreshold = gstCalculationService.getNumericRule(
                cmd.companyId(), "EWAYBILL_THRESHOLD", cmd.shipmentDate(), new BigDecimal("50000.0000")
        );
        boolean ewbRequired = totalConsignmentValue.compareTo(ewbThreshold) > 0;
        shipment.setStatus(ewbRequired ? Shipment.Status.PENDING_EWAY_BILL : Shipment.Status.READY_FOR_DISPATCH);

        ShipmentStatusHistory initHist = new ShipmentStatusHistory();
        initHist.setShipment(shipment);
        initHist.setStatus(shipment.getStatus().name());
        initHist.setLocation(shipment.getDispatchLocation());
        initHist.setRemarks("Shipment created");
        shipment.getStatusHistory().add(initHist);

        shipment = shipmentRepository.save(shipment);
        shipment.setShipmentNumber(String.format("SHP-%05d", shipment.getId()));
        shipment = shipmentRepository.save(shipment);

        // Separate E-Way Bill entity linked to shipment
        EWayBill ewb = new EWayBill();
        ewb.setCompanyId(cmd.companyId());
        ewb.setShipmentId(shipment.getId());
        if (cmd.invoices() != null && cmd.invoices().size() == 1 && cmd.invoices().get(0).salesInvoiceId() != null) {
            ewb.setSalesInvoiceId(cmd.invoices().get(0).salesInvoiceId());
        }
        ewb.setEwayBillRequired(ewbRequired);
        ewb.setExemptionReason(ewbRequired ? null : "Consignment value <= configurable threshold " + ewbThreshold);
        ewb.setTransporterIdCode(transporter != null ? transporter.getTransporterIdCode() : null);
        ewb.setVehicleNumber(vehicle != null ? vehicle.getVehicleNumber() : null);
        ewb.setTransportMode(shipment.getTransportMode().name());
        ewb.setDistanceKm(shipment.getApproximateDistanceKm());
        ewb.setStatus(ewbRequired ? EWayBill.Status.PENDING_SUBMISSION : EWayBill.Status.NOT_APPLICABLE);
        eWayBillRepository.save(ewb);

        // Optional Freight Charge + Accounting posting (Freight Expense Dr / Transporter Payable Cr)
        BigDecimal baseFreight = MoneyUtils.scale(cmd.freightAmount());
        BigDecimal loading = MoneyUtils.scale(cmd.loadingCharge());
        BigDecimal unloading = MoneyUtils.scale(cmd.unloadingCharge());
        BigDecimal insurance = MoneyUtils.scale(cmd.insuranceCharge());
        BigDecimal totalFreight = baseFreight.add(loading).add(unloading).add(insurance);

        if (MoneyUtils.isPositive(totalFreight)) {
            FreightCharge fc = new FreightCharge();
            fc.setCompanyId(cmd.companyId());
            fc.setShipmentId(shipment.getId());
            fc.setPaidBy(cmd.freightPaidBy() != null ? cmd.freightPaidBy() : FreightCharge.PaidBy.SELLER);
            fc.setAmount(baseFreight);
            fc.setLoadingCharge(loading);
            fc.setUnloadingCharge(unloading);
            fc.setInsuranceCharge(insurance);
            fc.setTotalFreight(totalFreight);

            if (transporter != null && fc.getPaidBy() == FreightCharge.PaidBy.SELLER) {
                String freightLedgerCode = shipment.getShipmentType() == Shipment.ShipmentType.INBOUND
                        ? "FREIGHT_INWARD"
                        : "FREIGHT_OUTWARD";
                Ledger freightExp = ledgerRepository.findByCompanyIdAndCode(cmd.companyId(), freightLedgerCode)
                        .orElseThrow(() -> new BusinessException("Missing freight ledger"));
                Voucher v = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                        cmd.companyId(), branch.getId(), fy.getId(), "JOURNAL", null, cmd.shipmentDate(),
                        shipment.getShipmentNumber(), cmd.shipmentDate(),
                        "Freight payable to " + transporter.getName() + " for " + shipment.getShipmentNumber(),
                        true, "FREIGHT", String.valueOf(shipment.getId()),
                        "FREIGHT_SHP_" + shipment.getId(),
                        List.of(
                                new AccountingPostingService.LineCommand(
                                        freightExp.getId(), totalFreight, BigDecimal.ZERO, null,
                                        "Freight for " + shipment.getShipmentNumber(), null, null, null
                                ),
                                new AccountingPostingService.LineCommand(
                                        transporter.getLedgerId(), BigDecimal.ZERO, totalFreight, null,
                                        "Transporter payable",
                                        BillAllocation.AllocationType.NEW_REF, shipment.getShipmentNumber(), null
                                )
                        )
                ));
                fc.setVoucherId(v.getId());
            }
            freightChargeRepository.save(fc);
        }

        auditService.log(cmd.companyId(), "TRANSPORT", "Shipment", shipment.getId(), "CREATE",
                "Created shipment " + shipment.getShipmentNumber(), null, null);
        return shipment;
    }

    @Transactional
    public Shipment updateStatus(Long companyId, Long shipmentId, Shipment.Status status, String location, String remarks) {
        Shipment s = shipmentRepository.findByIdAndCompanyId(shipmentId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SHIPMENT_NOT_FOUND", "Shipment not found"));
        s.setStatus(status);
        ShipmentStatusHistory hist = new ShipmentStatusHistory();
        hist.setShipment(s);
        hist.setStatus(status.name());
        hist.setLocation(location);
        hist.setRemarks(remarks);
        s.getStatusHistory().add(hist);
        return shipmentRepository.save(s);
    }

    @Transactional
    public Shipment replaceVehicle(Long companyId, Long shipmentId, Long newVehicleId, String reason) {
        Shipment s = shipmentRepository.findByIdAndCompanyId(shipmentId, companyId)
                .orElseThrow(() -> new BusinessException("Shipment not found"));
        Vehicle newVehicle = vehicleRepository.findByIdAndCompanyId(newVehicleId, companyId)
                .orElseThrow(() -> new BusinessException("New vehicle not found"));

        VehicleMovement mv = new VehicleMovement();
        mv.setCompanyId(companyId);
        mv.setShipmentId(shipmentId);
        mv.setPreviousVehicleId(s.getVehicleId());
        mv.setNewVehicleId(newVehicleId);
        mv.setReason(reason);
        vehicleMovementRepository.save(mv);

        s.setVehicleId(newVehicleId);
        s.setStatus(Shipment.Status.VEHICLE_CHANGED);
        ShipmentStatusHistory hist = new ShipmentStatusHistory();
        hist.setShipment(s);
        hist.setStatus(Shipment.Status.VEHICLE_CHANGED.name());
        hist.setRemarks("Vehicle changed to " + newVehicle.getVehicleNumber() + (reason != null ? ": " + reason : ""));
        s.getStatusHistory().add(hist);
        s = shipmentRepository.save(s);

        eWayBillRepository.findByCompanyIdAndShipmentId(companyId, shipmentId).ifPresent(ewb -> {
            ewb.setVehicleNumber(newVehicle.getVehicleNumber());
            ewb.setUpdatedAt(Instant.now());
            eWayBillRepository.save(ewb);
        });

        return s;
    }

    @Transactional
    public DeliveryConfirmation confirmDelivery(
            Long companyId, Long shipmentId, String receivedBy, boolean partialDelivery,
            String remarks, String podDocumentName, String podDocumentRef,
            List<DeliveryItemOutcome> itemOutcomes
    ) {
        Shipment s = shipmentRepository.findByIdAndCompanyId(shipmentId, companyId)
                .orElseThrow(() -> new BusinessException("Shipment not found"));

        boolean shortageNoted = false;
        boolean damageNoted = false;
        if (itemOutcomes != null) {
            for (DeliveryItemOutcome outcome : itemOutcomes) {
                s.getItems().stream()
                        .filter(i -> i.getId().equals(outcome.shipmentItemId()))
                        .findFirst()
                        .ifPresent(item -> {
                            item.setDeliveredQuantity(outcome.deliveredQuantity());
                            item.setDamagedQuantity(outcome.damagedQuantity());
                            item.setShortageQuantity(outcome.shortageQuantity());
                        });
                if (MoneyUtils.isPositive(outcome.shortageQuantity())) shortageNoted = true;
                if (MoneyUtils.isPositive(outcome.damagedQuantity())) damageNoted = true;
            }
        }

        DeliveryConfirmation dc = new DeliveryConfirmation();
        dc.setCompanyId(companyId);
        dc.setShipmentId(shipmentId);
        dc.setReceivedBy(receivedBy.trim());
        dc.setPartialDelivery(partialDelivery);
        dc.setShortageNoted(shortageNoted);
        dc.setDamageNoted(damageNoted);
        dc.setRemarks(remarks);
        dc = deliveryConfirmationRepository.save(dc);

        if (podDocumentName != null && !podDocumentName.isBlank()) {
            ProofOfDelivery pod = new ProofOfDelivery();
            pod.setCompanyId(companyId);
            pod.setDeliveryConfirmationId(dc.getId());
            pod.setDocumentName(podDocumentName.trim());
            pod.setDocumentRef(podDocumentRef);
            podRepository.save(pod);
        }

        Shipment.Status nextStatus = partialDelivery ? Shipment.Status.PARTIALLY_DELIVERED : Shipment.Status.DELIVERED;
        s.setStatus(nextStatus);
        s.setActualDelivery(Instant.now());
        ShipmentStatusHistory hist = new ShipmentStatusHistory();
        hist.setShipment(s);
        hist.setStatus(nextStatus.name());
        hist.setLocation(s.getDestinationLocation());
        hist.setRemarks("Received by " + receivedBy + (damageNoted || shortageNoted ? " (shortage/damage noted)" : ""));
        s.getStatusHistory().add(hist);
        shipmentRepository.save(s);

        return dc;
    }

    @Transactional
    public EWayBill submitEWayBill(Long companyId, Long shipmentId) {
        Shipment s = shipmentRepository.findByIdAndCompanyId(shipmentId, companyId)
                .orElseThrow(() -> new BusinessException("Shipment not found"));
        EWayBill ewb = eWayBillRepository.findByCompanyIdAndShipmentId(companyId, shipmentId)
                .orElseThrow(() -> new BusinessException("E-Way Bill record not found for shipment"));
        if (!ewb.isEwayBillRequired()) {
            return ewb;
        }
        var res = eWayBillAdapter.generateEWayBill(
                companyId, shipmentId, ewb.getVehicleNumber(), ewb.getTransporterIdCode(),
                s.getApproximateDistanceKm() != null ? s.getApproximateDistanceKm() : 0
        );
        ewb.setStatus(EWayBill.Status.valueOf(res.status()));
        ewb.setEwbNumber(res.ewbNumber());
        ewb.setErrorMessage(res.accepted() ? null : res.message());
        ewb.setUpdatedAt(Instant.now());
        return eWayBillRepository.save(ewb);
    }

    @Transactional(readOnly = true)
    public List<EWayBill> listEWayBills(Long companyId) {
        return eWayBillRepository.findByCompanyIdOrderByUpdatedAtDesc(companyId);
    }

    @Transactional(readOnly = true)
    public List<FreightCharge> listFreightCharges(Long companyId) {
        return freightChargeRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    @Transactional(readOnly = true)
    public TransportReportSummary getSummary(Long companyId) {
        List<Shipment> shipments = shipmentRepository.findByCompanyIdOrderByShipmentDateDescIdDesc(companyId);
        long inTransit = shipments.stream()
                .filter(s -> s.getStatus() == Shipment.Status.DISPATCHED
                        || s.getStatus() == Shipment.Status.IN_TRANSIT
                        || s.getStatus() == Shipment.Status.OUT_FOR_DELIVERY
                        || s.getStatus() == Shipment.Status.VEHICLE_CHANGED)
                .count();
        long delivered = shipments.stream()
                .filter(s -> s.getStatus() == Shipment.Status.DELIVERED
                        || s.getStatus() == Shipment.Status.PARTIALLY_DELIVERED)
                .count();
        long pendingEwb = eWayBillRepository.findByCompanyIdOrderByUpdatedAtDesc(companyId).stream()
                .filter(e -> e.isEwayBillRequired() && e.getStatus() == EWayBill.Status.PENDING_SUBMISSION)
                .count();
        BigDecimal freightTotal = freightChargeRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(FreightCharge::getTotalFreight)
                .reduce(MoneyUtils.ZERO, BigDecimal::add);

        return new TransportReportSummary(shipments.size(), inTransit, delivered, pendingEwb, freightTotal);
    }

    private FinancialYear resolveFy(Long companyId, Long fyId) {
        if (fyId != null) {
            return fyRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found"));
        }
        return fyRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId)
                .orElseThrow(() -> new BusinessException("No active financial year"));
    }

    private Branch resolveBranch(Long companyId, Long branchId) {
        if (branchId != null) {
            return branchRepository.findByIdAndCompanyId(branchId, companyId)
                    .orElseThrow(() -> new BusinessException("Branch not found"));
        }
        return branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(companyId)
                .orElseThrow(() -> new BusinessException("Head office branch missing"));
    }
}
