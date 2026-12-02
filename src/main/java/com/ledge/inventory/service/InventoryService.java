package com.ledge.inventory.service;

import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.inventory.domain.*;
import com.ledge.inventory.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class InventoryService {
    private final ProductRepository productRepository;
    private final ProductGroupRepository productGroupRepository;
    private final UnitRepository unitRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockBatchRepository stockBatchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final FinancialYearRepository financialYearRepository;
    private final BranchRepository branchRepository;
    private final LedgerRepository ledgerRepository;
    private final AccountingPostingService postingService;
    private final AuditService auditService;

    public InventoryService(
            ProductRepository productRepository,
            ProductGroupRepository productGroupRepository,
            UnitRepository unitRepository,
            WarehouseRepository warehouseRepository,
            StockBatchRepository stockBatchRepository,
            StockMovementRepository stockMovementRepository,
            FinancialYearRepository financialYearRepository,
            BranchRepository branchRepository,
            LedgerRepository ledgerRepository,
            AccountingPostingService postingService,
            AuditService auditService
    ) {
        this.productRepository = productRepository;
        this.productGroupRepository = productGroupRepository;
        this.unitRepository = unitRepository;
        this.warehouseRepository = warehouseRepository;
        this.stockBatchRepository = stockBatchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.financialYearRepository = financialYearRepository;
        this.branchRepository = branchRepository;
        this.ledgerRepository = ledgerRepository;
        this.postingService = postingService;
        this.auditService = auditService;
    }

    public record CreateProductCommand(
            Long productGroupId,
            Long unitId,
            String sku,
            String barcode,
            String name,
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

    public record StockSummaryRow(
            Long productId,
            String sku,
            String name,
            String hsnSac,
            String unitCode,
            BigDecimal availableQty,
            BigDecimal reorderLevel,
            boolean lowStock,
            Product.ValuationMethod valuationMethod,
            BigDecimal totalValue,
            Long unitId,
            BigDecimal gstRate,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice
    ) {}

    @Transactional(readOnly = true)
    public List<Product> listProducts(Long companyId) {
        return productRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional(readOnly = true)
    public List<Unit> listUnits(Long companyId) {
        return unitRepository.findByCompanyIdOrderByNameAsc(companyId);
    }

    @Transactional(readOnly = true)
    public List<Warehouse> listWarehouses(Long companyId) {
        return warehouseRepository.findByCompanyIdAndActiveTrueOrderByIsDefaultDescNameAsc(companyId);
    }

    @Transactional(readOnly = true)
    public List<ProductGroup> listProductGroups(Long companyId) {
        return productGroupRepository.findByCompanyIdOrderByNameAsc(companyId);
    }

    @Transactional
    public ProductGroup createProductGroup(Long companyId, Long parentId, String code, String name) {
        ProductGroup pg = new ProductGroup();
        pg.setCompanyId(companyId);
        pg.setParentId(parentId);
        pg.setCode(code.trim().toUpperCase());
        pg.setName(name.trim());
        return productGroupRepository.save(pg);
    }

    @Transactional
    public Warehouse createWarehouse(Long companyId, Long branchId, String code, String name, String address) {
        Warehouse w = new Warehouse();
        w.setCompanyId(companyId);
        w.setBranchId(branchId);
        w.setCode(code.trim().toUpperCase());
        w.setName(name.trim());
        w.setAddress(address);
        return warehouseRepository.save(w);
    }

    @Transactional
    public Product createProduct(Long companyId, Long fyId, CreateProductCommand cmd) {
        String sku = cmd.sku().trim().toUpperCase();
        if (productRepository.existsByCompanyIdAndSku(companyId, sku)) {
            throw new BusinessException(HttpStatus.CONFLICT, "SKU_EXISTS", "Product SKU already exists: " + sku);
        }
        Unit unit = unitRepository.findByIdAndCompanyId(cmd.unitId(), companyId)
                .orElseThrow(() -> new BusinessException("Unit not found in company"));

        Product p = new Product();
        p.setCompanyId(companyId);
        p.setProductGroupId(cmd.productGroupId());
        p.setUnit(unit);
        p.setSku(sku);
        p.setBarcode(cmd.barcode());
        p.setName(cmd.name().trim());
        p.setDescription(cmd.description());
        p.setHsnSac(cmd.hsnSac());
        p.setGstRate(cmd.gstRate() != null ? cmd.gstRate() : new BigDecimal("18.0000"));
        p.setCessRate(cmd.cessRate() != null ? cmd.cessRate() : BigDecimal.ZERO);
        p.setTaxability(cmd.taxability() != null ? cmd.taxability() : Product.Taxability.TAXABLE);
        p.setPurchasePrice(MoneyUtils.scale(cmd.purchasePrice()));
        p.setSellingPrice(MoneyUtils.scale(cmd.sellingPrice()));
        p.setMrp(MoneyUtils.scale(cmd.mrp()));
        p.setReorderLevel(cmd.reorderLevel() != null ? cmd.reorderLevel() : BigDecimal.ZERO);
        p.setValuationMethod(cmd.valuationMethod() != null ? cmd.valuationMethod() : Product.ValuationMethod.WEIGHTED_AVERAGE);
        p.setAllowNegativeStock(cmd.allowNegativeStock());
        p.setTrackBatches(cmd.trackBatches());
        p = productRepository.save(p);

        if (cmd.openingQty() != null && cmd.openingQty().compareTo(BigDecimal.ZERO) > 0) {
            Long whId = cmd.warehouseId() != null
                    ? cmd.warehouseId()
                    : warehouseRepository.findFirstByCompanyIdAndIsDefaultTrue(companyId)
                            .map(Warehouse::getId)
                            .orElseThrow(() -> new BusinessException("Default warehouse missing"));
            FinancialYear fy = resolveFy(companyId, fyId);
            BigDecimal cost = cmd.openingUnitCost() != null ? cmd.openingUnitCost() : p.getPurchasePrice();
            StockMovement openingMv = recordStockIn(
                    companyId, null, fy.getId(), p.getId(), whId,
                    fy.getStartDate(), cmd.openingQty(), cost,
                    "OPENING", null, "OPENING", String.valueOf(p.getId()), "Opening Stock"
            );
            if (MoneyUtils.isPositive(openingMv.getTotalCost())) {
                Long branchId = branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(companyId)
                        .map(Branch::getId)
                        .orElse(null);
                Ledger invLedger = ledgerRepository.findByCompanyIdAndCode(companyId, "INVENTORY")
                        .orElseThrow(() -> new BusinessException("INVENTORY ledger missing"));
                Ledger capLedger = ledgerRepository.findByCompanyIdAndCode(companyId, "OWNER_CAPITAL")
                        .orElseThrow(() -> new BusinessException("OWNER_CAPITAL ledger missing"));
                postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                        companyId, branchId, fy.getId(), "JOURNAL", null, fy.getStartDate(),
                        sku, fy.getStartDate(), "Opening stock valuation for " + p.getName(), true,
                        "OPENING_STOCK", String.valueOf(p.getId()), "OPEN_STK_" + p.getId(),
                        List.of(
                                new AccountingPostingService.LineCommand(
                                        invLedger.getId(), openingMv.getTotalCost(), BigDecimal.ZERO, null,
                                        "Opening stock: " + p.getName(), null, null, null
                                ),
                                new AccountingPostingService.LineCommand(
                                        capLedger.getId(), BigDecimal.ZERO, openingMv.getTotalCost(), null,
                                        "Opening stock capital", null, null, null
                                )
                        )
                ));
            }
        }

        auditService.log(companyId, "INVENTORY", "Product", p.getId(), "CREATE",
                "Created product " + p.getName() + " (" + sku + ")", null, p);
        return p;
    }

    @Transactional
    public Product updateProduct(Long companyId, Long productId, CreateProductCommand cmd) {
        Product p = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found"));
        Unit unit = unitRepository.findByIdAndCompanyId(cmd.unitId(), companyId)
                .orElseThrow(() -> new BusinessException("Unit not found in company"));

        p.setProductGroupId(cmd.productGroupId());
        p.setUnit(unit);
        p.setBarcode(cmd.barcode());
        p.setName(cmd.name().trim());
        p.setDescription(cmd.description());
        p.setHsnSac(cmd.hsnSac());
        p.setGstRate(cmd.gstRate() != null ? cmd.gstRate() : p.getGstRate());
        p.setCessRate(cmd.cessRate() != null ? cmd.cessRate() : p.getCessRate());
        if (cmd.taxability() != null) p.setTaxability(cmd.taxability());
        p.setPurchasePrice(MoneyUtils.scale(cmd.purchasePrice()));
        p.setSellingPrice(MoneyUtils.scale(cmd.sellingPrice()));
        p.setMrp(MoneyUtils.scale(cmd.mrp()));
        p.setReorderLevel(cmd.reorderLevel() != null ? cmd.reorderLevel() : p.getReorderLevel());
        if (cmd.valuationMethod() != null) p.setValuationMethod(cmd.valuationMethod());
        p.setAllowNegativeStock(cmd.allowNegativeStock());
        p.setTrackBatches(cmd.trackBatches());
        p = productRepository.save(p);

        auditService.log(companyId, "INVENTORY", "Product", p.getId(), "UPDATE",
                "Updated product " + p.getName() + " (" + p.getSku() + ")", null, p);
        return p;
    }

    @Transactional
    public void reverseStockMovements(
            Long companyId, Long branchId, Long fyId,
            String sourceModule, String sourceId, LocalDate reversalDate, String narration
    ) {
        List<StockMovement> orig = stockMovementRepository
                .findByCompanyIdAndSourceModuleAndSourceId(companyId, sourceModule, sourceId);
        List<StockMovement> prevRev = stockMovementRepository
                .findByCompanyIdAndSourceModuleAndSourceId(companyId, sourceModule + "_REV", sourceId);

        java.util.Map<String, BigDecimal> netQtyByProdWh = new java.util.LinkedHashMap<>();
        java.util.Map<String, BigDecimal> netCostByProdWh = new java.util.LinkedHashMap<>();
        for (StockMovement mv : orig) {
            String key = mv.getProductId() + ":" + mv.getWarehouseId();
            BigDecimal sign = mv.getDirection() == StockMovement.Direction.OUT ? BigDecimal.ONE : BigDecimal.ONE.negate();
            netQtyByProdWh.merge(key, mv.getQuantity().multiply(sign), BigDecimal::add);
            netCostByProdWh.merge(key, mv.getTotalCost().multiply(sign), BigDecimal::add);
        }
        for (StockMovement mv : prevRev) {
            String key = mv.getProductId() + ":" + mv.getWarehouseId();
            BigDecimal sign = mv.getDirection() == StockMovement.Direction.OUT ? BigDecimal.ONE : BigDecimal.ONE.negate();
            netQtyByProdWh.merge(key, mv.getQuantity().multiply(sign), BigDecimal::add);
            netCostByProdWh.merge(key, mv.getTotalCost().multiply(sign), BigDecimal::add);
        }

        for (var entry : netQtyByProdWh.entrySet()) {
            BigDecimal netOutQty = entry.getValue();
            if (netOutQty.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            String[] parts = entry.getKey().split(":");
            Long productId = Long.valueOf(parts[0]);
            Long warehouseId = Long.valueOf(parts[1]);
            if (netOutQty.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal netCost = netCostByProdWh.getOrDefault(entry.getKey(), BigDecimal.ZERO).max(BigDecimal.ZERO);
                BigDecimal unitCost = netCost.divide(netOutQty, MoneyUtils.SCALE, RoundingMode.HALF_UP);
                recordStockIn(
                        companyId, branchId, fyId, productId, warehouseId,
                        reversalDate, netOutQty, unitCost,
                        "REV-" + sourceId, null, sourceModule + "_REV", sourceId, narration
                );
            } else {
                recordStockOut(
                        companyId, branchId, fyId, productId, warehouseId,
                        reversalDate, netOutQty.abs(), null,
                        sourceModule + "_REV", sourceId, narration
                );
            }
        }
    }

    @Transactional
    public StockMovement recordStockIn(
            Long companyId,
            Long branchId,
            Long fyId,
            Long productId,
            Long warehouseId,
            LocalDate date,
            BigDecimal qty,
            BigDecimal unitCost,
            String batchNumber,
            LocalDate expiryDate,
            String sourceModule,
            String sourceId,
            String narration
    ) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Stock IN quantity must be positive");
        }
        productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new BusinessException("Product not found"));
        warehouseRepository.findByIdAndCompanyId(warehouseId, companyId)
                .orElseThrow(() -> new BusinessException("Warehouse not found"));

        BigDecimal scaledCost = MoneyUtils.scale(unitCost);
        BigDecimal totalCost = MoneyUtils.scale(qty.multiply(scaledCost));

        StockBatch batch = new StockBatch();
        batch.setCompanyId(companyId);
        batch.setProductId(productId);
        batch.setWarehouseId(warehouseId);
        batch.setBatchNumber(batchNumber != null && !batchNumber.isBlank() ? batchNumber : "DEFAULT-" + date);
        batch.setExpiryDate(expiryDate);
        batch.setUnitCost(scaledCost);
        batch.setQtyReceived(qty);
        batch.setQtyRemaining(qty);
        batch = stockBatchRepository.save(batch);

        Long effectiveFyId = resolveFy(companyId, fyId).getId();

        StockMovement mv = new StockMovement();
        mv.setCompanyId(companyId);
        mv.setBranchId(branchId);
        mv.setFinancialYearId(effectiveFyId);
        mv.setProductId(productId);
        mv.setWarehouseId(warehouseId);
        mv.setBatchId(batch.getId());
        mv.setMovementDate(date);
        mv.setDirection(StockMovement.Direction.IN);
        mv.setQuantity(qty);
        mv.setUnitCost(scaledCost);
        mv.setTotalCost(totalCost);
        mv.setSourceModule(sourceModule);
        mv.setSourceId(sourceId);
        mv.setNarration(narration);
        return stockMovementRepository.save(mv);
    }

    /**
     * Deducts stock and computes cost of goods issued using FIFO or Weighted Average.
     * Enforces negative-stock guard unless the product explicitly permits negative stock.
     */
    @Transactional
    public BigDecimal recordStockOut(
            Long companyId,
            Long branchId,
            Long fyId,
            Long productId,
            Long warehouseId,
            LocalDate date,
            BigDecimal qty,
            Long voucherId,
            String sourceModule,
            String sourceId,
            String narration
    ) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Stock OUT quantity must be positive");
        }
        Product product = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new BusinessException("Product not found"));
        warehouseRepository.findByIdAndCompanyId(warehouseId, companyId)
                .orElseThrow(() -> new BusinessException("Warehouse not found"));

        BigDecimal available = stockMovementRepository.getAvailableQty(companyId, productId, warehouseId);
        if (!product.isAllowNegativeStock() && available.compareTo(qty) < 0) {
            throw new BusinessException(
                    "Insufficient stock for " + product.getName()
                            + " (available: " + available.stripTrailingZeros().toPlainString()
                            + ", requested: " + qty.stripTrailingZeros().toPlainString() + ")"
            );
        }

        BigDecimal totalCostOut;
        if (product.getValuationMethod() == Product.ValuationMethod.FIFO) {
            totalCostOut = consumeFifoBatches(companyId, product, warehouseId, qty);
        } else if (product.getValuationMethod() == Product.ValuationMethod.STANDARD_COST) {
            totalCostOut = MoneyUtils.scale(qty.multiply(product.getPurchasePrice()));
            consumeFifoBatchesQuietly(companyId, productId, warehouseId, qty);
        } else {
            BigDecimal availVal = stockMovementRepository.getAvailableValue(companyId, productId, warehouseId);
            BigDecimal unitCost = available.compareTo(BigDecimal.ZERO) > 0 && availVal.compareTo(BigDecimal.ZERO) > 0
                    ? availVal.divide(available, MoneyUtils.SCALE, RoundingMode.HALF_UP)
                    : product.getPurchasePrice();
            totalCostOut = MoneyUtils.scale(qty.multiply(unitCost));
            consumeFifoBatchesQuietly(companyId, productId, warehouseId, qty);
        }

        BigDecimal unitCostOut = qty.compareTo(BigDecimal.ZERO) > 0
                ? totalCostOut.divide(qty, MoneyUtils.SCALE, RoundingMode.HALF_UP)
                : MoneyUtils.ZERO;

        Long effectiveFyId = resolveFy(companyId, fyId).getId();

        StockMovement mv = new StockMovement();
        mv.setCompanyId(companyId);
        mv.setBranchId(branchId);
        mv.setFinancialYearId(effectiveFyId);
        mv.setProductId(productId);
        mv.setWarehouseId(warehouseId);
        mv.setVoucherId(voucherId);
        mv.setMovementDate(date);
        mv.setDirection(StockMovement.Direction.OUT);
        mv.setQuantity(qty);
        mv.setUnitCost(unitCostOut);
        mv.setTotalCost(totalCostOut);
        mv.setSourceModule(sourceModule);
        mv.setSourceId(sourceId);
        mv.setNarration(narration);
        stockMovementRepository.save(mv);
        return totalCostOut;
    }

    @Transactional
    public void transferStock(
            Long companyId,
            Long branchId,
            Long fyId,
            Long productId,
            Long fromWarehouseId,
            Long toWarehouseId,
            LocalDate date,
            BigDecimal qty,
            String narration
    ) {
        if (fromWarehouseId.equals(toWarehouseId)) {
            throw new BusinessException("Source and destination warehouses must differ");
        }
        BigDecimal costOut = recordStockOut(
                companyId, branchId, fyId, productId, fromWarehouseId, date, qty,
                null, "TRANSFER", null, narration != null ? narration : "Warehouse Transfer Out"
        );
        BigDecimal unitCost = costOut.divide(qty, MoneyUtils.SCALE, RoundingMode.HALF_UP);
        recordStockIn(
                companyId, branchId, fyId, productId, toWarehouseId, date, qty, unitCost,
                "XFER-" + date, null, "TRANSFER", null, narration != null ? narration : "Warehouse Transfer In"
        );
        auditService.log(companyId, "INVENTORY", "StockTransfer", productId, "TRANSFER",
                "Transferred " + qty + " units from WH " + fromWarehouseId + " to WH " + toWarehouseId, null, null);
    }

    @Transactional(readOnly = true)
    public List<StockSummaryRow> getStockSummary(Long companyId) {
        List<Product> products = productRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        List<Warehouse> warehouses = warehouseRepository.findByCompanyIdAndActiveTrueOrderByIsDefaultDescNameAsc(companyId);

        return products.stream().map(p -> {
            BigDecimal totalQty = BigDecimal.ZERO;
            BigDecimal totalVal = MoneyUtils.ZERO;
            for (Warehouse wh : warehouses) {
                BigDecimal q = stockMovementRepository.getAvailableQty(companyId, p.getId(), wh.getId());
                BigDecimal v = stockMovementRepository.getAvailableValue(companyId, p.getId(), wh.getId());
                totalQty = totalQty.add(q);
                totalVal = totalVal.add(v);
            }
            boolean low = p.getReorderLevel() != null && totalQty.compareTo(p.getReorderLevel()) <= 0;
            return new StockSummaryRow(
                    p.getId(),
                    p.getSku(),
                    p.getName(),
                    p.getHsnSac(),
                    p.getUnit().getCode(),
                    totalQty,
                    p.getReorderLevel(),
                    low,
                    p.getValuationMethod(),
                    totalVal,
                    p.getUnit().getId(),
                    p.getGstRate(),
                    p.getPurchasePrice(),
                    p.getSellingPrice()
            );
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<StockMovement> recentMovements(Long companyId) {
        return stockMovementRepository.findTop100ByCompanyIdOrderByMovementDateDescIdDesc(companyId);
    }

    private BigDecimal consumeFifoBatches(Long companyId, Product product, Long warehouseId, BigDecimal qtyNeeded) {
        List<StockBatch> batches = stockBatchRepository
                .findByCompanyIdAndProductIdAndWarehouseIdAndQtyRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                        companyId, product.getId(), warehouseId, BigDecimal.ZERO
                );
        BigDecimal remaining = qtyNeeded;
        BigDecimal totalCost = MoneyUtils.ZERO;

        for (StockBatch batch : batches) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal take = batch.getQtyRemaining().min(remaining);
            batch.setQtyRemaining(batch.getQtyRemaining().subtract(take));
            stockBatchRepository.save(batch);
            totalCost = totalCost.add(MoneyUtils.scale(take.multiply(batch.getUnitCost())));
            remaining = remaining.subtract(take);
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            totalCost = totalCost.add(MoneyUtils.scale(remaining.multiply(product.getPurchasePrice())));
        }
        return totalCost;
    }

    private void consumeFifoBatchesQuietly(Long companyId, Long productId, Long warehouseId, BigDecimal qtyNeeded) {
        List<StockBatch> batches = stockBatchRepository
                .findByCompanyIdAndProductIdAndWarehouseIdAndQtyRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                        companyId, productId, warehouseId, BigDecimal.ZERO
                );
        BigDecimal remaining = qtyNeeded;
        for (StockBatch batch : batches) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal take = batch.getQtyRemaining().min(remaining);
            batch.setQtyRemaining(batch.getQtyRemaining().subtract(take));
            stockBatchRepository.save(batch);
            remaining = remaining.subtract(take);
        }
    }

    private FinancialYear resolveFy(Long companyId, Long fyId) {
        if (fyId != null) {
            return financialYearRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found"));
        }
        return financialYearRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId)
                .orElseThrow(() -> new BusinessException("No active financial year"));
    }
}
