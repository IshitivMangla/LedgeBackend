package com.ledge.party.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.accounting.service.FinancialReportService;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.GstinValidator;
import com.ledge.common.util.MoneyUtils;
import com.ledge.party.domain.Customer;
import com.ledge.party.domain.Supplier;
import com.ledge.party.repository.CustomerRepository;
import com.ledge.party.repository.SupplierRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PartyService {
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final AccountGroupRepository accountGroupRepository;
    private final ChartOfAccountsService coaService;
    private final FinancialReportService financialReportService;
    private final AuditService auditService;

    public PartyService(
            CustomerRepository customerRepository,
            SupplierRepository supplierRepository,
            AccountGroupRepository accountGroupRepository,
            ChartOfAccountsService coaService,
            FinancialReportService financialReportService,
            AuditService auditService
    ) {
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.accountGroupRepository = accountGroupRepository;
        this.coaService = coaService;
        this.financialReportService = financialReportService;
        this.auditService = auditService;
    }

    public record CustomerCommand(
            String code, String name, String businessName, String contactPerson,
            String mobile, String email, String billingAddress, String shippingAddress,
            String stateName, String stateCode, String gstin, String pan,
            String category, BigDecimal creditLimit, Integer creditDays, BigDecimal openingBalance
    ) {}

    public record SupplierCommand(
            String code, String name, String contactPerson, String mobile, String email,
            String billingAddress, String stateName, String stateCode, String gstin, String pan,
            boolean msmeRegistered, String msmeUdyamNo, String category,
            Integer creditDays, BigDecimal openingBalance
    ) {}

    public record PartyOutstandingView(
            Long partyId, String code, String name, String gstin,
            Long ledgerId, BigDecimal balance, String drCr,
            String stateName, String stateCode, String mobile, String email,
            String billingAddress, String shippingAddress, String businessName,
            String contactPerson, String pan, BigDecimal creditLimit, Integer creditDays,
            boolean msmeRegistered
    ) {}

    @Transactional(readOnly = true)
    public List<Customer> listCustomers(Long companyId) {
        return customerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional
    public Customer createCustomer(Long companyId, CustomerCommand cmd) {
        String code = cmd.code().trim().toUpperCase();
        if (customerRepository.existsByCompanyIdAndCode(companyId, code)) {
            throw new BusinessException(HttpStatus.CONFLICT, "CUSTOMER_EXISTS", "Customer code already exists");
        }
        validateTaxIds(cmd.gstin(), cmd.pan());

        AccountGroup debtors = accountGroupRepository.findByCompanyIdAndCode(companyId, "SUNDRY_DEBTORS")
                .orElseThrow(() -> new BusinessException("SUNDRY_DEBTORS group not found"));

        Ledger ledger = coaService.createLedger(
                companyId,
                debtors.getId(),
                "CUST_" + code,
                cmd.name().trim() + " (Customer)",
                code,
                "Sundry Debtor ledger for " + cmd.name().trim(),
                MoneyUtils.scale(cmd.openingBalance()),
                Ledger.DrCr.DR,
                cmd.creditLimit(),
                cmd.creditDays(),
                true,
                false
        );

        Customer customer = new Customer();
        customer.setCompanyId(companyId);
        customer.setLedgerId(ledger.getId());
        customer.setCode(code);
        customer.setName(cmd.name().trim());
        customer.setBusinessName(cmd.businessName());
        customer.setContactPerson(cmd.contactPerson());
        customer.setMobile(cmd.mobile());
        customer.setEmail(cmd.email());
        customer.setBillingAddress(cmd.billingAddress());
        customer.setShippingAddress(cmd.shippingAddress());
        customer.setStateName(cmd.stateName().trim());
        customer.setStateCode(cmd.stateCode().trim());
        customer.setGstin(cmd.gstin() != null ? cmd.gstin().trim().toUpperCase() : null);
        customer.setPan(cmd.pan() != null ? cmd.pan().trim().toUpperCase() : null);
        customer.setCategory(cmd.category());
        customer.setCreditLimit(cmd.creditLimit() != null ? MoneyUtils.scale(cmd.creditLimit()) : null);
        customer.setCreditDays(cmd.creditDays() != null ? cmd.creditDays() : 30);
        customer.setOpeningBalance(MoneyUtils.scale(cmd.openingBalance()));
        customer = customerRepository.save(customer);

        auditService.log(companyId, "PARTY", "Customer", customer.getId(), "CREATE",
                "Created customer " + customer.getName(), null, customer);
        return customer;
    }

    @Transactional(readOnly = true)
    public List<Supplier> listSuppliers(Long companyId) {
        return supplierRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional
    public Supplier createSupplier(Long companyId, SupplierCommand cmd) {
        String code = cmd.code().trim().toUpperCase();
        if (supplierRepository.existsByCompanyIdAndCode(companyId, code)) {
            throw new BusinessException(HttpStatus.CONFLICT, "SUPPLIER_EXISTS", "Supplier code already exists");
        }
        validateTaxIds(cmd.gstin(), cmd.pan());

        AccountGroup creditors = accountGroupRepository.findByCompanyIdAndCode(companyId, "SUNDRY_CREDITORS")
                .orElseThrow(() -> new BusinessException("SUNDRY_CREDITORS group not found"));

        Ledger ledger = coaService.createLedger(
                companyId,
                creditors.getId(),
                "SUPP_" + code,
                cmd.name().trim() + " (Supplier)",
                code,
                "Sundry Creditor ledger for " + cmd.name().trim(),
                MoneyUtils.scale(cmd.openingBalance()),
                Ledger.DrCr.CR,
                null,
                cmd.creditDays(),
                true,
                false
        );

        Supplier supplier = new Supplier();
        supplier.setCompanyId(companyId);
        supplier.setLedgerId(ledger.getId());
        supplier.setCode(code);
        supplier.setName(cmd.name().trim());
        supplier.setContactPerson(cmd.contactPerson());
        supplier.setMobile(cmd.mobile());
        supplier.setEmail(cmd.email());
        supplier.setBillingAddress(cmd.billingAddress());
        supplier.setStateName(cmd.stateName().trim());
        supplier.setStateCode(cmd.stateCode().trim());
        supplier.setGstin(cmd.gstin() != null ? cmd.gstin().trim().toUpperCase() : null);
        supplier.setPan(cmd.pan() != null ? cmd.pan().trim().toUpperCase() : null);
        supplier.setMsmeRegistered(cmd.msmeRegistered());
        supplier.setMsmeUdyamNo(cmd.msmeUdyamNo());
        supplier.setCategory(cmd.category());
        supplier.setCreditDays(cmd.creditDays() != null ? cmd.creditDays() : 30);
        supplier.setOpeningBalance(MoneyUtils.scale(cmd.openingBalance()));
        supplier = supplierRepository.save(supplier);

        auditService.log(companyId, "PARTY", "Supplier", supplier.getId(), "CREATE",
                "Created supplier " + supplier.getName(), null, supplier);
        return supplier;
    }

    @Transactional
    public Customer updateCustomer(Long companyId, Long customerId, CustomerCommand cmd) {
        Customer customer = customerRepository.findByIdAndCompanyId(customerId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CUSTOMER_NOT_FOUND", "Customer not found"));
        validateTaxIds(cmd.gstin(), cmd.pan());

        customer.setName(cmd.name().trim());
        customer.setBusinessName(cmd.businessName());
        customer.setContactPerson(cmd.contactPerson());
        customer.setMobile(cmd.mobile());
        customer.setEmail(cmd.email());
        customer.setBillingAddress(cmd.billingAddress());
        customer.setShippingAddress(cmd.shippingAddress());
        customer.setStateName(cmd.stateName().trim());
        customer.setStateCode(cmd.stateCode().trim());
        customer.setGstin(cmd.gstin() != null && !cmd.gstin().isBlank() ? cmd.gstin().trim().toUpperCase() : null);
        customer.setPan(cmd.pan() != null && !cmd.pan().isBlank() ? cmd.pan().trim().toUpperCase() : null);
        customer.setCategory(cmd.category());
        customer.setCreditLimit(cmd.creditLimit() != null ? MoneyUtils.scale(cmd.creditLimit()) : null);
        customer.setCreditDays(cmd.creditDays() != null ? cmd.creditDays() : customer.getCreditDays());
        customer = customerRepository.save(customer);

        if (customer.getLedgerId() != null) {
            coaService.updateLedger(
                    companyId,
                    customer.getLedgerId(),
                    customer.getName() + " (Customer)",
                    customer.getCode(),
                    "Sundry Debtor ledger for " + customer.getName(),
                    customer.getCreditLimit(),
                    customer.getCreditDays()
            );
        }

        auditService.log(companyId, "PARTY", "Customer", customer.getId(), "UPDATE",
                "Updated customer " + customer.getName(), null, customer);
        return customer;
    }

    @Transactional
    public Supplier updateSupplier(Long companyId, Long supplierId, SupplierCommand cmd) {
        Supplier supplier = supplierRepository.findByIdAndCompanyId(supplierId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SUPPLIER_NOT_FOUND", "Supplier not found"));
        validateTaxIds(cmd.gstin(), cmd.pan());

        supplier.setName(cmd.name().trim());
        supplier.setContactPerson(cmd.contactPerson());
        supplier.setMobile(cmd.mobile());
        supplier.setEmail(cmd.email());
        supplier.setBillingAddress(cmd.billingAddress());
        supplier.setStateName(cmd.stateName().trim());
        supplier.setStateCode(cmd.stateCode().trim());
        supplier.setGstin(cmd.gstin() != null && !cmd.gstin().isBlank() ? cmd.gstin().trim().toUpperCase() : null);
        supplier.setPan(cmd.pan() != null && !cmd.pan().isBlank() ? cmd.pan().trim().toUpperCase() : null);
        supplier.setMsmeRegistered(cmd.msmeRegistered());
        supplier.setMsmeUdyamNo(cmd.msmeUdyamNo());
        supplier.setCategory(cmd.category());
        supplier.setCreditDays(cmd.creditDays() != null ? cmd.creditDays() : supplier.getCreditDays());
        supplier = supplierRepository.save(supplier);

        if (supplier.getLedgerId() != null) {
            coaService.updateLedger(
                    companyId,
                    supplier.getLedgerId(),
                    supplier.getName() + " (Supplier)",
                    supplier.getCode(),
                    "Sundry Creditor ledger for " + supplier.getName(),
                    null,
                    supplier.getCreditDays()
            );
        }

        auditService.log(companyId, "PARTY", "Supplier", supplier.getId(), "UPDATE",
                "Updated supplier " + supplier.getName(), null, supplier);
        return supplier;
    }

    @Transactional(readOnly = true)
    public List<PartyOutstandingView> getCustomerOutstanding(Long companyId, Long fyId) {
        var parties = customerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        if (parties.isEmpty()) return List.of();
        var balances = financialReportService.getClosingBalances(companyId, fyId);
        return parties.stream()
                .map(c -> {
                    BigDecimal balance = balances.get(c.getLedgerId());
                    if (balance == null) {
                        throw new BusinessException(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "Ledger not found");
                    }
                    return new PartyOutstandingView(
                            c.getId(), c.getCode(), c.getName(), c.getGstin(),
                            c.getLedgerId(), balance.abs(), balance.signum() < 0 ? "CR" : "DR",
                            c.getStateName(), c.getStateCode(), c.getMobile(), c.getEmail(),
                            c.getBillingAddress(), c.getShippingAddress(), c.getBusinessName(),
                            c.getContactPerson(), c.getPan(), c.getCreditLimit(), c.getCreditDays(),
                            false
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PartyOutstandingView> getSupplierOutstanding(Long companyId, Long fyId) {
        var parties = supplierRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        if (parties.isEmpty()) return List.of();
        var balances = financialReportService.getClosingBalances(companyId, fyId);
        return parties.stream()
                .map(s -> {
                    BigDecimal balance = balances.get(s.getLedgerId());
                    if (balance == null) {
                        throw new BusinessException(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "Ledger not found");
                    }
                    return new PartyOutstandingView(
                            s.getId(), s.getCode(), s.getName(), s.getGstin(),
                            s.getLedgerId(), balance.abs(), balance.signum() < 0 ? "CR" : "DR",
                            s.getStateName(), s.getStateCode(), s.getMobile(), s.getEmail(),
                            s.getBillingAddress(), null, null,
                            s.getContactPerson(), s.getPan(), null, s.getCreditDays(),
                            s.isMsmeRegistered()
                    );
                })
                .toList();
    }

    private void validateTaxIds(String gstin, String pan) {
        if (gstin != null && !gstin.isBlank() && !GstinValidator.isValidGstin(gstin)) {
            throw new BusinessException("Invalid GSTIN format: " + gstin);
        }
        if (pan != null && !pan.isBlank() && !GstinValidator.isValidPan(pan)) {
            throw new BusinessException("Invalid PAN format: " + pan);
        }
    }
}
