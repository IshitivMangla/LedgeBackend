package com.ledge.operations.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.operations.domain.*;
import com.ledge.operations.service.OperationsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/operations")
public class OperationsController {
    private final OperationsService service;

    public OperationsController(OperationsService service) {
        this.service = service;
    }

    public record CreateEmployeeRequest(
            @NotBlank String employeeCode,
            @NotBlank String fullName,
            String department,
            String designation,
            @NotNull LocalDate joiningDate,
            @NotNull BigDecimal basicSalary,
            BigDecimal hra,
            BigDecimal allowances
    ) {}

    public record ProcessSalaryRequest(
            @NotNull Long employeeId,
            @NotBlank String salaryMonth,
            @NotNull LocalDate postingDate,
            BigDecimal tdsDeduction
    ) {}

    public record CreateAssetRequest(
            @NotBlank String assetCode,
            @NotBlank String name,
            @NotBlank String category,
            @NotNull LocalDate acquisitionDate,
            @NotNull BigDecimal cost,
            BigDecimal salvageValue,
            int usefulLifeYears,
            Asset.DepreciationMethod method,
            BigDecimal depreciationRate
    ) {}

    public record CreateBomRequest(
            @NotNull Long finishedProductId,
            @NotBlank String bomCode,
            @NotBlank String name,
            BigDecimal outputQuantity,
            @NotEmpty List<OperationsService.BomComponentInput> components
    ) {}

    public record ProductionOrderRequest(
            @NotNull Long bomId,
            @NotNull Long warehouseId,
            @NotNull LocalDate orderDate,
            @NotNull BigDecimal plannedQty,
            BigDecimal labourCost,
            BigDecimal overheadCost
    ) {}

    public record AiQueryRequest(@NotBlank String question) {}

    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public OperationsService.DashboardSummary dashboard() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.getDashboard(ctx.companyId(), ctx.financialYearId());
    }

    @GetMapping("/exports/trial-balance.xlsx")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public ResponseEntity<byte[]> exportTrialBalance() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        byte[] bytes = service.exportTrialBalanceExcel(ctx.companyId(), ctx.financialYearId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=trial-balance.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PostMapping("/ai/query")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public OperationsService.AiQueryResponse aiQuery(@Valid @RequestBody AiQueryRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.answerReadOnlyQuery(ctx.companyId(), ctx.financialYearId(), req.question());
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public List<Employee> employees() {
        return service.listEmployees(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public Employee createEmployee(@Valid @RequestBody CreateEmployeeRequest req) {
        return service.createEmployee(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.employeeCode(), req.fullName(), req.department(), req.designation(),
                req.joiningDate(), req.basicSalary(), req.hra(), req.allowances()
        );
    }

    @GetMapping("/salaries")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public List<Salary> salaries() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.listSalaries(ctx.companyId(), ctx.financialYearId());
    }

    @PostMapping("/salaries")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public Salary processSalary(@Valid @RequestBody ProcessSalaryRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.processMonthlySalary(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.employeeId(), req.salaryMonth(), req.postingDate(), req.tdsDeduction()
        );
    }

    @GetMapping("/assets")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public List<Asset> assets() {
        return service.listAssets(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/assets")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public Asset createAsset(@Valid @RequestBody CreateAssetRequest req) {
        return service.createAsset(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.assetCode(), req.name(), req.category(), req.acquisitionDate(),
                req.cost(), req.salvageValue(), req.usefulLifeYears(), req.method(), req.depreciationRate()
        );
    }

    @PostMapping("/assets/{id}/depreciate")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public Asset depreciate(@PathVariable Long id, @RequestParam LocalDate postingDate) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.runAnnualDepreciation(ctx.companyId(), ctx.branchId(), ctx.financialYearId(), id, postingDate);
    }

    @GetMapping("/boms")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public List<BillOfMaterial> boms() {
        return service.listBoms(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/boms")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public BillOfMaterial createBom(@Valid @RequestBody CreateBomRequest req) {
        return service.createBom(
                TenantContextHolder.requireCompanyContext().companyId(),
                req.finishedProductId(), req.bomCode(), req.name(), req.outputQuantity(), req.components()
        );
    }

    @GetMapping("/production-orders")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public List<ManufacturingOrder> productionOrders() {
        return service.listProductionOrders(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/production-orders")
    @PreAuthorize("hasAuthority('OPERATIONS_MANAGE')")
    public ManufacturingOrder produce(@Valid @RequestBody ProductionOrderRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return service.executeProductionOrder(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.bomId(), req.warehouseId(), req.orderDate(), req.plannedQty(),
                req.labourCost(), req.overheadCost()
        );
    }
}
