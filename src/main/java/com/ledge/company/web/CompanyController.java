package com.ledge.company.web;

import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.service.CompanyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/companies")
public class CompanyController {
    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    public record CompanyRequest(
            String code,
            @NotBlank String name,
            String legalName,
            String businessAddress,
            String registeredAddress,
            @NotBlank String stateName,
            @NotBlank String stateCode,
            String email,
            String phone,
            String pan,
            String gstin,
            String gstRegistrationType,
            String baseCurrency,
            Integer decimalPrecision,
            String dateFormat,
            LocalDate fyStartDate,
            LocalDate fyEndDate
    ) {}

    public record BranchRequest(
            @NotBlank String code,
            @NotBlank String name,
            String address,
            String stateName,
            String stateCode,
            String gstin
    ) {}

    public record FinancialYearRequest(
            @NotBlank String label,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate
    ) {}

    @GetMapping
    public List<Company> listMine() {
        return companyService.listMyCompanies();
    }

    @PostMapping
    public Company create(@Valid @RequestBody CompanyRequest req) {
        if (req.code() == null || req.code().isBlank()) {
            throw new BusinessException("Company code is required");
        }
        return companyService.createCompany(toCommand(req));
    }

    @GetMapping("/current")
    public Company current() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.getActiveCompany(companyId);
    }

    @PutMapping("/current")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public Company updateCurrent(@Valid @RequestBody CompanyRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.updateCompany(companyId, toCommand(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public Company update(@PathVariable Long id, @Valid @RequestBody CompanyRequest req) {
        Long activeCompanyId = TenantContextHolder.requireCompanyContext().companyId();
        if (!activeCompanyId.equals(id)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "TENANT_MISMATCH", "Cannot update a different company");
        }
        return companyService.updateCompany(id, toCommand(req));
    }

    @PostMapping("/current/lock")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public Company lockCurrent(@RequestParam(defaultValue = "true") boolean locked) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.setCompanyLock(companyId, locked);
    }

    @GetMapping("/current/branches")
    public List<Branch> branches() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.listBranches(companyId);
    }

    @PostMapping("/current/branches")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public Branch createBranch(@Valid @RequestBody BranchRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.createBranch(
                companyId, req.code(), req.name(), req.address(),
                req.stateName(), req.stateCode(), req.gstin()
        );
    }

    @GetMapping("/current/financial-years")
    public List<FinancialYear> financialYears() {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.listFinancialYears(companyId);
    }

    @PostMapping("/current/financial-years")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public FinancialYear createFinancialYear(@Valid @RequestBody FinancialYearRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.createFinancialYear(companyId, req.label(), req.startDate(), req.endDate());
    }

    @PostMapping("/current/financial-years/{fyId}/lock")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public FinancialYear lockFinancialYear(@PathVariable Long fyId, @RequestParam(defaultValue = "true") boolean locked) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return companyService.setFinancialYearLock(companyId, fyId, locked);
    }

    private CompanyService.CreateCompanyCommand toCommand(CompanyRequest req) {
        return new CompanyService.CreateCompanyCommand(
                req.code(), req.name(), req.legalName(), req.businessAddress(),
                req.registeredAddress(), req.stateName(), req.stateCode(),
                req.email(), req.phone(), req.pan(), req.gstin(),
                req.gstRegistrationType(), req.baseCurrency(),
                req.decimalPrecision(), req.dateFormat(),
                req.fyStartDate(), req.fyEndDate()
        );
    }
}
