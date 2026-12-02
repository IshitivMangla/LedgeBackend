package com.ledge.inventory.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.inventory.domain.*;
import com.ledge.inventory.service.InventoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {
    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    public record CreateProductRequest(
            Long productGroupId,
            @NotNull Long unitId,
            @NotBlank String sku,
            String barcode,
            @NotBlank String name,
            String description,
            String hsnSac,
            BigDecimal gstRate,
            BigDecimal cessRate,
            Product.Taxability taxability,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            BigDecimal mrp,
            BigDecimal reorderLevel,
            Product.ValuationMethod valuationMethod,
            boolean allowNegativeStock,
            boolean trackBatches,
            BigDecimal openingQty,
            BigDecimal openingUnitCost,
            Long warehouseId
    ) {}

    public record TransferRequest(
            @NotNull Long productId,
            @NotNull Long fromWarehouseId,
            @NotNull Long toWarehouseId,
            @NotNull LocalDate transferDate,
            @NotNull BigDecimal quantity,
            String narration
    ) {}

    @GetMapping("/products")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<Product> products() {
        return inventoryService.listProducts(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/products")
    @PreAuthorize("hasAuthority('INVENTORY_WRITE')")
    public Product createProduct(@Valid @RequestBody CreateProductRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return inventoryService.createProduct(ctx.companyId(), ctx.financialYearId(), toProductCommand(req));
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasAuthority('INVENTORY_WRITE')")
    public Product updateProduct(@PathVariable Long id, @Valid @RequestBody CreateProductRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return inventoryService.updateProduct(ctx.companyId(), id, toProductCommand(req));
    }

    private InventoryService.CreateProductCommand toProductCommand(CreateProductRequest req) {
        return new InventoryService.CreateProductCommand(
                req.productGroupId(), req.unitId(), req.sku(), req.barcode(), req.name(), req.description(),
                req.hsnSac(), req.gstRate(), req.cessRate(), req.taxability(),
                req.purchasePrice(), req.sellingPrice(), req.mrp(), req.reorderLevel(),
                req.valuationMethod(), req.allowNegativeStock(), req.trackBatches(),
                req.openingQty(), req.openingUnitCost(), req.warehouseId()
        );
    }

    @GetMapping("/units")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<Unit> units() {
        return inventoryService.listUnits(TenantContextHolder.requireCompanyContext().companyId());
    }

    @GetMapping("/warehouses")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<Warehouse> warehouses() {
        return inventoryService.listWarehouses(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/warehouses")
    @PreAuthorize("hasAuthority('INVENTORY_WRITE')")
    public Warehouse createWarehouse(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam(required = false) String address
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return inventoryService.createWarehouse(ctx.companyId(), ctx.branchId(), code, name, address);
    }

    @GetMapping("/product-groups")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<ProductGroup> groups() {
        return inventoryService.listProductGroups(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/product-groups")
    @PreAuthorize("hasAuthority('INVENTORY_WRITE')")
    public ProductGroup createGroup(
            @RequestParam(required = false) Long parentId,
            @RequestParam String code,
            @RequestParam String name
    ) {
        return inventoryService.createProductGroup(
                TenantContextHolder.requireCompanyContext().companyId(), parentId, code, name
        );
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAuthority('INVENTORY_WRITE')")
    public void transfer(@Valid @RequestBody TransferRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        inventoryService.transferStock(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.productId(), req.fromWarehouseId(), req.toWarehouseId(),
                req.transferDate(), req.quantity(), req.narration()
        );
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<InventoryService.StockSummaryRow> summary() {
        return inventoryService.getStockSummary(TenantContextHolder.requireCompanyContext().companyId());
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('INVENTORY_VIEW')")
    public List<StockMovement> movements() {
        return inventoryService.recentMovements(TenantContextHolder.requireCompanyContext().companyId());
    }
}
