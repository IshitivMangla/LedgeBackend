package com.ledge.party.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.party.domain.Customer;
import com.ledge.party.domain.Supplier;
import com.ledge.party.service.PartyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/parties")
public class PartyController {
    private final PartyService partyService;

    public PartyController(PartyService partyService) {
        this.partyService = partyService;
    }

    public record CustomerRequest(
            @NotBlank String code,
            @NotBlank String name,
            String businessName,
            String contactPerson,
            String mobile,
            String email,
            String billingAddress,
            String shippingAddress,
            @NotBlank String stateName,
            @NotBlank String stateCode,
            String gstin,
            String pan,
            String category,
            BigDecimal creditLimit,
            Integer creditDays,
            BigDecimal openingBalance
    ) {}

    public record SupplierRequest(
            @NotBlank String code,
            @NotBlank String name,
            String contactPerson,
            String mobile,
            String email,
            String billingAddress,
            @NotBlank String stateName,
            @NotBlank String stateCode,
            String gstin,
            String pan,
            boolean msmeRegistered,
            String msmeUdyamNo,
            String category,
            Integer creditDays,
            BigDecimal openingBalance
    ) {}

    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('SALES_VIEW')")
    public List<Customer> listCustomers() {
        return partyService.listCustomers(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/customers")
    @PreAuthorize("hasAuthority('SALES_WRITE')")
    public Customer createCustomer(@Valid @RequestBody CustomerRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return partyService.createCustomer(cid, toCustomerCommand(req));
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('SALES_WRITE')")
    public Customer updateCustomer(@PathVariable Long id, @Valid @RequestBody CustomerRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return partyService.updateCustomer(cid, id, toCustomerCommand(req));
    }

    private PartyService.CustomerCommand toCustomerCommand(CustomerRequest req) {
        return new PartyService.CustomerCommand(
                req.code(), req.name(), req.businessName(), req.contactPerson(),
                req.mobile(), req.email(), req.billingAddress(), req.shippingAddress(),
                req.stateName(), req.stateCode(), req.gstin(), req.pan(),
                req.category(), req.creditLimit(), req.creditDays(), req.openingBalance()
        );
    }

    @GetMapping("/customers/outstanding")
    @PreAuthorize("hasAuthority('SALES_VIEW')")
    public List<PartyService.PartyOutstandingView> customerOutstanding() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return partyService.getCustomerOutstanding(ctx.companyId(), ctx.financialYearId());
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('PURCHASE_VIEW')")
    public List<Supplier> listSuppliers() {
        return partyService.listSuppliers(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasAuthority('PURCHASE_WRITE')")
    public Supplier createSupplier(@Valid @RequestBody SupplierRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return partyService.createSupplier(cid, toSupplierCommand(req));
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("hasAuthority('PURCHASE_WRITE')")
    public Supplier updateSupplier(@PathVariable Long id, @Valid @RequestBody SupplierRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return partyService.updateSupplier(cid, id, toSupplierCommand(req));
    }

    private PartyService.SupplierCommand toSupplierCommand(SupplierRequest req) {
        return new PartyService.SupplierCommand(
                req.code(), req.name(), req.contactPerson(), req.mobile(), req.email(),
                req.billingAddress(), req.stateName(), req.stateCode(), req.gstin(), req.pan(),
                req.msmeRegistered(), req.msmeUdyamNo(), req.category(),
                req.creditDays(), req.openingBalance()
        );
    }

    @GetMapping("/suppliers/outstanding")
    @PreAuthorize("hasAuthority('PURCHASE_VIEW')")
    public List<PartyService.PartyOutstandingView> supplierOutstanding() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return partyService.getSupplierOutstanding(ctx.companyId(), ctx.financialYearId());
    }
}
