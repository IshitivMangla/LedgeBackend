package com.ledge.company.service;

import com.ledge.audit.service.AuditService;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.GstinValidator;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.CompanyRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.security.domain.Role;
import com.ledge.security.domain.User;
import com.ledge.security.domain.UserCompanyRole;
import com.ledge.security.repository.RoleRepository;
import com.ledge.security.repository.UserCompanyRoleRepository;
import com.ledge.security.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class CompanyService {
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository financialYearRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserCompanyRoleRepository userCompanyRoleRepository;
    private final List<CompanyInitializer> initializers;
    private final AuditService auditService;

    public CompanyService(
            CompanyRepository companyRepository,
            BranchRepository branchRepository,
            FinancialYearRepository financialYearRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserCompanyRoleRepository userCompanyRoleRepository,
            List<CompanyInitializer> initializers,
            AuditService auditService
    ) {
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.financialYearRepository = financialYearRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userCompanyRoleRepository = userCompanyRoleRepository;
        this.initializers = initializers;
        this.auditService = auditService;
    }

    public record CreateCompanyCommand(
            String code,
            String name,
            String legalName,
            String businessAddress,
            String registeredAddress,
            String stateName,
            String stateCode,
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

    @Transactional(readOnly = true)
    public List<Company> listMyCompanies() {
        Long userId = TenantContextHolder.get().userId();
        List<Long> companyIds = userCompanyRoleRepository.findByUserIdAndActiveTrue(userId).stream()
                .map(UserCompanyRole::getCompanyId)
                .distinct()
                .toList();
        if (companyIds.isEmpty()) {
            return List.of();
        }
        return companyRepository.findByIdInAndArchivedFalseOrderByNameAsc(companyIds);
    }

    @Transactional
    public Company createCompany(CreateCompanyCommand cmd) {
        Long userId = TenantContextHolder.get().userId();
        if (companyRepository.existsByCodeIgnoreCase(cmd.code().trim())) {
            throw new BusinessException(HttpStatus.CONFLICT, "COMPANY_CODE_EXISTS", "Company code already exists");
        }
        if (cmd.gstin() != null && !cmd.gstin().isBlank() && !GstinValidator.isValidGstin(cmd.gstin())) {
            throw new BusinessException("Invalid GSTIN format: " + cmd.gstin());
        }
        if (cmd.pan() != null && !cmd.pan().isBlank() && !GstinValidator.isValidPan(cmd.pan())) {
            throw new BusinessException("Invalid PAN format: " + cmd.pan());
        }

        Company company = new Company();
        company.setCode(cmd.code().trim().toUpperCase());
        company.setName(cmd.name().trim());
        company.setLegalName(cmd.legalName());
        company.setBusinessAddress(cmd.businessAddress());
        company.setRegisteredAddress(cmd.registeredAddress());
        company.setStateName(cmd.stateName().trim());
        company.setStateCode(cmd.stateCode().trim());
        company.setEmail(cmd.email());
        company.setPhone(cmd.phone());
        company.setPan(cmd.pan() != null ? cmd.pan().trim().toUpperCase() : null);
        company.setGstin(cmd.gstin() != null ? cmd.gstin().trim().toUpperCase() : null);
        if (cmd.gstRegistrationType() != null && !cmd.gstRegistrationType().isBlank()) {
            company.setGstRegistrationType(cmd.gstRegistrationType().trim().toUpperCase());
        }
        if (cmd.baseCurrency() != null && !cmd.baseCurrency().isBlank()) {
            company.setBaseCurrency(cmd.baseCurrency().trim().toUpperCase());
        }
        if (cmd.decimalPrecision() != null) {
            company.setDecimalPrecision(Math.max(0, Math.min(4, cmd.decimalPrecision())));
        }
        if (cmd.dateFormat() != null && !cmd.dateFormat().isBlank()) {
            company.setDateFormat(cmd.dateFormat().trim());
        }
        company.setOwnerUserId(userId);
        company = companyRepository.save(company);

        Branch ho = new Branch();
        ho.setCompanyId(company.getId());
        ho.setCode("HO");
        ho.setName("Head Office");
        ho.setAddress(company.getBusinessAddress());
        ho.setStateName(company.getStateName());
        ho.setStateCode(company.getStateCode());
        ho.setGstin(company.getGstin());
        ho.setHeadOffice(true);
        branchRepository.save(ho);

        LocalDate today = LocalDate.now();
        int fyStartYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        LocalDate start = cmd.fyStartDate() != null ? cmd.fyStartDate() : LocalDate.of(fyStartYear, 4, 1);
        LocalDate end = cmd.fyEndDate() != null ? cmd.fyEndDate() : LocalDate.of(fyStartYear + 1, 3, 31);
        FinancialYear fy = new FinancialYear();
        fy.setCompanyId(company.getId());
        fy.setLabel("FY " + start.getYear() + "-" + String.valueOf(end.getYear()).substring(2));
        fy.setStartDate(start);
        fy.setEndDate(end);
        fy.setActive(true);
        fy = financialYearRepository.save(fy);

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Owner user not found"));
        Role adminRole = roleRepository.findByCodeAndCompanyIdIsNull("COMPANY_ADMIN")
                .orElseThrow(() -> new IllegalStateException("System role COMPANY_ADMIN missing"));

        UserCompanyRole ucr = new UserCompanyRole();
        ucr.setUser(owner);
        ucr.setCompanyId(company.getId());
        ucr.setRole(adminRole);
        userCompanyRoleRepository.save(ucr);

        for (CompanyInitializer init : initializers) {
            init.initializeForNewCompany(company, fy);
        }

        auditService.log(
                company.getId(),
                "COMPANY",
                "Company",
                company.getId(),
                "CREATE",
                "Created company " + company.getName() + " (" + company.getCode() + ")",
                null,
                company
        );
        return company;
    }

    @Transactional(readOnly = true)
    public Company getActiveCompany(Long companyId) {
        return companyRepository.findById(companyId)
                .filter(c -> !c.isArchived())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND", "Company not found"));
    }

    @Transactional
    public Company updateCompany(Long companyId, CreateCompanyCommand cmd) {
        Company company = getActiveCompany(companyId);
        if (company.isLocked()) {
            throw new BusinessException("Company is locked and cannot be edited");
        }
        if (cmd.gstin() != null && !cmd.gstin().isBlank() && !GstinValidator.isValidGstin(cmd.gstin())) {
            throw new BusinessException("Invalid GSTIN format");
        }
        if (cmd.pan() != null && !cmd.pan().isBlank() && !GstinValidator.isValidPan(cmd.pan())) {
            throw new BusinessException("Invalid PAN format");
        }
        company.setName(cmd.name().trim());
        company.setLegalName(cmd.legalName());
        company.setBusinessAddress(cmd.businessAddress());
        company.setRegisteredAddress(cmd.registeredAddress());
        company.setStateName(cmd.stateName().trim());
        company.setStateCode(cmd.stateCode().trim());
        company.setEmail(cmd.email());
        company.setPhone(cmd.phone());
        company.setPan(cmd.pan() != null && !cmd.pan().isBlank() ? cmd.pan().trim().toUpperCase() : null);
        company.setGstin(cmd.gstin() != null && !cmd.gstin().isBlank() ? cmd.gstin().trim().toUpperCase() : null);
        if (cmd.gstRegistrationType() != null && !cmd.gstRegistrationType().isBlank()) {
            company.setGstRegistrationType(cmd.gstRegistrationType().trim().toUpperCase());
        }
        if (cmd.baseCurrency() != null && !cmd.baseCurrency().isBlank()) {
            company.setBaseCurrency(cmd.baseCurrency().trim().toUpperCase());
        }
        if (cmd.decimalPrecision() != null) {
            company.setDecimalPrecision(Math.max(0, Math.min(4, cmd.decimalPrecision())));
        }
        if (cmd.dateFormat() != null && !cmd.dateFormat().isBlank()) {
            company.setDateFormat(cmd.dateFormat().trim());
        }
        company = companyRepository.save(company);
        auditService.log(companyId, "COMPANY", "Company", companyId, "UPDATE", "Updated company profile", null, company);
        return company;
    }

    @Transactional
    public Company setCompanyLock(Long companyId, boolean locked) {
        Company company = getActiveCompany(companyId);
        company.setLocked(locked);
        company = companyRepository.save(company);
        auditService.log(companyId, "COMPANY", "Company", companyId, locked ? "LOCK" : "UNLOCK",
                (locked ? "Locked " : "Unlocked ") + company.getName(), null, null);
        return company;
    }

    @Transactional(readOnly = true)
    public List<Branch> listBranches(Long companyId) {
        return branchRepository.findByCompanyIdOrderByHeadOfficeDescNameAsc(companyId);
    }

    @Transactional
    public Branch createBranch(Long companyId, String code, String name, String address, String stateName, String stateCode, String gstin) {
        if (gstin != null && !gstin.isBlank() && !GstinValidator.isValidGstin(gstin)) {
            throw new BusinessException("Invalid branch GSTIN format");
        }
        Branch branch = new Branch();
        branch.setCompanyId(companyId);
        branch.setCode(code.trim().toUpperCase());
        branch.setName(name.trim());
        branch.setAddress(address);
        branch.setStateName(stateName);
        branch.setStateCode(stateCode);
        branch.setGstin(gstin != null ? gstin.trim().toUpperCase() : null);
        branch = branchRepository.save(branch);
        auditService.log(companyId, "COMPANY", "Branch", branch.getId(), "CREATE", "Created branch " + branch.getName(), null, branch);
        return branch;
    }

    @Transactional(readOnly = true)
    public List<FinancialYear> listFinancialYears(Long companyId) {
        return financialYearRepository.findByCompanyIdOrderByStartDateDesc(companyId);
    }

    @Transactional
    public FinancialYear createFinancialYear(Long companyId, String label, LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BusinessException("Financial year end date cannot precede start date");
        }
        FinancialYear fy = new FinancialYear();
        fy.setCompanyId(companyId);
        fy.setLabel(label.trim());
        fy.setStartDate(startDate);
        fy.setEndDate(endDate);
        fy = financialYearRepository.save(fy);
        auditService.log(companyId, "COMPANY", "FinancialYear", fy.getId(), "CREATE", "Created financial year " + fy.getLabel(), null, fy);
        return fy;
    }

    @Transactional
    public FinancialYear setFinancialYearLock(Long companyId, Long fyId, boolean locked) {
        FinancialYear fy = financialYearRepository.findByIdAndCompanyId(fyId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "FY_NOT_FOUND", "Financial year not found"));
        fy.setLocked(locked);
        fy = financialYearRepository.save(fy);
        auditService.log(companyId, "COMPANY", "FinancialYear", fyId, locked ? "LOCK" : "UNLOCK",
                (locked ? "Locked " : "Unlocked ") + fy.getLabel(), null, fy);
        return fy;
    }
}
