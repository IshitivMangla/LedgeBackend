package com.ledge.purchases.service;

import com.ledge.accounting.domain.BillAllocation;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.CompanyRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.inventory.domain.Product;
import com.ledge.inventory.domain.Warehouse;
import com.ledge.inventory.repository.ProductRepository;
import com.ledge.inventory.repository.WarehouseRepository;
import com.ledge.inventory.service.InventoryService;
import com.ledge.party.domain.Supplier;
import com.ledge.party.repository.SupplierRepository;
import com.ledge.purchases.domain.PurchaseInvoice;
import com.ledge.purchases.domain.PurchaseInvoiceItem;
import com.ledge.purchases.repository.PurchaseInvoiceRepository;
import com.ledge.taxation.domain.TaxTransaction;
import com.ledge.taxation.repository.TaxTransactionRepository;
import com.ledge.taxation.service.GstCalculationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class PurchaseInvoiceService {
    private final PurchaseInvoiceRepository purchaseInvoiceRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository fyRepository;
    private final LedgerRepository ledgerRepository;
    private final GstCalculationService gstService;
    private final AccountingPostingService postingService;
    private final InventoryService inventoryService;
    private final TaxTransactionRepository taxTransactionRepository;
    private final AuditService auditService;

    public PurchaseInvoiceService(
            PurchaseInvoiceRepository purchaseInvoiceRepository,
            SupplierRepository supplierRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            CompanyRepository companyRepository,
            BranchRepository branchRepository,
            FinancialYearRepository fyRepository,
            LedgerRepository ledgerRepository,
            GstCalculationService gstService,
            AccountingPostingService postingService,
            InventoryService inventoryService,
            TaxTransactionRepository taxTransactionRepository,
            AuditService auditService
    ) {
        this.purchaseInvoiceRepository = purchaseInvoiceRepository;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.fyRepository = fyRepository;
        this.ledgerRepository = ledgerRepository;
        this.gstService = gstService;
        this.postingService = postingService;
        this.inventoryService = inventoryService;
        this.taxTransactionRepository = taxTransactionRepository;
        this.auditService = auditService;
    }

    public record ItemCommand(
            Long productId,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            String batchNumber,
            LocalDate expiryDate
    ) {}

    public record CreatePurchaseCommand(
            Long companyId,
            Long branchId,
            Long financialYearId,
            Long supplierId,
            Long warehouseId,
            String supplierInvoiceNo,
            LocalDate invoiceDate,
            LocalDate dueDate,
            boolean reverseCharge,
            boolean itcEligible,
            BigDecimal freightCharge,
            String notes,
            List<ItemCommand> items
    ) {}

    @Transactional(readOnly = true)
    public List<PurchaseInvoice> list(Long companyId, Long fyId) {
        FinancialYear fy = resolveFy(companyId, fyId);
        return purchaseInvoiceRepository.findByCompanyIdAndFinancialYearIdOrderByInvoiceDateDescIdDesc(companyId, fy.getId());
    }

    @Transactional
    public PurchaseInvoice createAndPost(CreatePurchaseCommand cmd) {
        if (cmd.items() == null || cmd.items().isEmpty()) {
            throw new BusinessException("Purchase invoice must contain at least one item");
        }
        String suppInvNo = cmd.supplierInvoiceNo().trim();
        if (purchaseInvoiceRepository.existsByCompanyIdAndSupplierIdAndSupplierInvoiceNoIgnoreCase(
                cmd.companyId(), cmd.supplierId(), suppInvNo)) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_SUPPLIER_INVOICE",
                    "Supplier invoice number already recorded: " + suppInvNo
            );
        }

        Company company = companyRepository.findById(cmd.companyId())
                .orElseThrow(() -> new BusinessException("Company not found"));
        FinancialYear fy = resolveFy(cmd.companyId(), cmd.financialYearId());
        Branch branch = cmd.branchId() != null
                ? branchRepository.findByIdAndCompanyId(cmd.branchId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Branch not found"))
                : branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Head office branch missing"));
        Supplier supplier = supplierRepository.findByIdAndCompanyId(cmd.supplierId(), cmd.companyId())
                .orElseThrow(() -> new BusinessException("Supplier not found"));
        Warehouse warehouse = cmd.warehouseId() != null
                ? warehouseRepository.findByIdAndCompanyId(cmd.warehouseId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Warehouse not found"))
                : warehouseRepository.findFirstByCompanyIdAndIsDefaultTrue(cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Default warehouse missing"));

        String supplyType = gstService.determineSupplyType(supplier.getStateCode(), company.getStateCode(), false);

        PurchaseInvoice inv = new PurchaseInvoice();
        inv.setCompanyId(cmd.companyId());
        inv.setBranchId(branch.getId());
        inv.setFinancialYearId(fy.getId());
        inv.setSupplierId(supplier.getId());
        inv.setWarehouseId(warehouse.getId());
        inv.setSupplierInvoiceNo(suppInvNo);
        inv.setInvoiceDate(cmd.invoiceDate());
        inv.setDueDate(cmd.dueDate() != null ? cmd.dueDate() : cmd.invoiceDate().plusDays(supplier.getCreditDays() != null ? supplier.getCreditDays() : 30));
        inv.setPlaceOfSupplyStateCode(company.getStateCode());
        inv.setSupplyType(supplyType);
        inv.setReverseCharge(cmd.reverseCharge());
        inv.setItcEligible(cmd.itcEligible());
        inv.setFreightCharge(MoneyUtils.scale(cmd.freightCharge()));
        inv.setNotes(cmd.notes());

        BigDecimal subtotal = MoneyUtils.ZERO;
        BigDecimal discountTotal = MoneyUtils.ZERO;
        BigDecimal taxableTotal = MoneyUtils.ZERO;
        BigDecimal cgstTotal = MoneyUtils.ZERO;
        BigDecimal sgstTotal = MoneyUtils.ZERO;
        BigDecimal igstTotal = MoneyUtils.ZERO;
        BigDecimal cessTotal = MoneyUtils.ZERO;

        List<ItemCommand> itemCmds = cmd.items();
        for (ItemCommand ic : itemCmds) {
            Product product = productRepository.findByIdAndCompanyId(ic.productId(), cmd.companyId())
                    .orElseThrow(() -> new BusinessException("Product not found: " + ic.productId()));

            BigDecimal rate = ic.unitPrice() != null ? ic.unitPrice() : product.getPurchasePrice();
            BigDecimal disc = MoneyUtils.scale(ic.discountAmount());
            BigDecimal effectiveGstRate = product.getTaxability() == Product.Taxability.TAXABLE
                    ? product.getGstRate()
                    : BigDecimal.ZERO;

            var tax = gstService.computeLineTax(
                    ic.quantity(), rate, disc, effectiveGstRate, product.getCessRate(), supplyType
            );

            PurchaseInvoiceItem item = new PurchaseInvoiceItem();
            item.setPurchaseInvoice(inv);
            item.setProductId(product.getId());
            item.setHsnSac(product.getHsnSac());
            item.setDescription(product.getName());
            item.setQuantity(ic.quantity());
            item.setUnitPrice(MoneyUtils.scale(rate));
            item.setDiscountAmount(disc);
            item.setTaxableAmount(tax.taxableAmount());
            item.setGstRate(effectiveGstRate);
            item.setCgstAmount(tax.cgstAmount());
            item.setSgstAmount(tax.sgstAmount());
            item.setIgstAmount(tax.igstAmount());
            item.setCessAmount(tax.cessAmount());
            item.setLineTotal(tax.lineTotal());
            inv.getItems().add(item);

            subtotal = subtotal.add(MoneyUtils.scale(ic.quantity().multiply(rate)));
            discountTotal = discountTotal.add(disc);
            taxableTotal = taxableTotal.add(tax.taxableAmount());
            cgstTotal = cgstTotal.add(tax.cgstAmount());
            sgstTotal = sgstTotal.add(tax.sgstAmount());
            igstTotal = igstTotal.add(tax.igstAmount());
            cessTotal = cessTotal.add(tax.cessAmount());
        }

        BigDecimal payableTaxes = cmd.reverseCharge()
                ? MoneyUtils.ZERO
                : cgstTotal.add(sgstTotal).add(igstTotal).add(cessTotal);
        BigDecimal rawTotal = taxableTotal.add(payableTaxes).add(inv.getFreightCharge());
        BigDecimal roundedTotal = rawTotal.setScale(0, RoundingMode.HALF_UP).setScale(MoneyUtils.SCALE, RoundingMode.HALF_UP);
        BigDecimal roundOff = roundedTotal.subtract(rawTotal);

        inv.setSubtotal(subtotal);
        inv.setDiscountTotal(discountTotal);
        inv.setTaxableAmount(taxableTotal);
        inv.setCgstAmount(cgstTotal);
        inv.setSgstAmount(sgstTotal);
        inv.setIgstAmount(igstTotal);
        inv.setCessAmount(cessTotal);
        inv.setRoundOff(roundOff);
        inv.setGrandTotal(roundedTotal);
        inv.setInvoiceNumber("TEMP-" + System.nanoTime());
        inv = purchaseInvoiceRepository.save(inv);

        // Record inventory IN per line
        for (int i = 0; i < inv.getItems().size(); i++) {
            PurchaseInvoiceItem item = inv.getItems().get(i);
            ItemCommand ic = itemCmds.get(i);
            BigDecimal effectiveUnitCost = item.getTaxableAmount()
                    .divide(item.getQuantity(), MoneyUtils.SCALE, RoundingMode.HALF_UP);
            inventoryService.recordStockIn(
                    cmd.companyId(), branch.getId(), fy.getId(), item.getProductId(), warehouse.getId(),
                    cmd.invoiceDate(), item.getQuantity(), effectiveUnitCost,
                    ic.batchNumber(), ic.expiryDate(), "PURCHASE_INVOICE", String.valueOf(inv.getId()),
                    "Purchase from " + supplier.getName()
            );
        }

        // Build balanced double-entry accounting voucher
        List<AccountingPostingService.LineCommand> lines = new ArrayList<>();
        lines.add(new AccountingPostingService.LineCommand(
                requireLedger(cmd.companyId(), "INVENTORY").getId(),
                taxableTotal, BigDecimal.ZERO, null,
                "Inventory purchased from " + supplier.getName(), null, null, null
        ));
        if (MoneyUtils.isPositive(inv.getFreightCharge())) {
            lines.add(new AccountingPostingService.LineCommand(
                    requireLedger(cmd.companyId(), "FREIGHT_INWARD").getId(),
                    inv.getFreightCharge(), BigDecimal.ZERO, null,
                    "Freight inward", null, null, null
            ));
        }

        if (!cmd.reverseCharge()) {
            String cgstCode = cmd.itcEligible() ? "CGST_INPUT" : "PURCHASE";
            String sgstCode = cmd.itcEligible() ? "SGST_INPUT" : "PURCHASE";
            String igstCode = cmd.itcEligible() ? "IGST_INPUT" : "PURCHASE";
            if (MoneyUtils.isPositive(cgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), cgstCode).getId(),
                        cgstTotal, BigDecimal.ZERO, null, "Input CGST", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(sgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), sgstCode).getId(),
                        sgstTotal, BigDecimal.ZERO, null, "Input SGST", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(igstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), igstCode).getId(),
                        igstTotal, BigDecimal.ZERO, null, "Input IGST", null, null, null
                ));
            }
        } else {
            // RCM: Dr Input Credit (if eligible) and Cr Output GST Liability
            if (MoneyUtils.isPositive(cgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "CGST_INPUT").getId(),
                        cgstTotal, BigDecimal.ZERO, null, "RCM CGST Input", null, null, null
                ));
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "CGST_OUTPUT").getId(),
                        BigDecimal.ZERO, cgstTotal, null, "RCM CGST Liability", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(sgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "SGST_INPUT").getId(),
                        sgstTotal, BigDecimal.ZERO, null, "RCM SGST Input", null, null, null
                ));
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "SGST_OUTPUT").getId(),
                        BigDecimal.ZERO, sgstTotal, null, "RCM SGST Liability", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(igstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "IGST_INPUT").getId(),
                        igstTotal, BigDecimal.ZERO, null, "RCM IGST Input", null, null, null
                ));
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "IGST_OUTPUT").getId(),
                        BigDecimal.ZERO, igstTotal, null, "RCM IGST Liability", null, null, null
                ));
            }
        }

        if (roundOff.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingPostingService.LineCommand(
                    requireLedger(cmd.companyId(), "ROUND_OFF").getId(),
                    roundOff, BigDecimal.ZERO, null, "Purchase round off", null, null, null
            ));
        } else if (roundOff.compareTo(BigDecimal.ZERO) < 0) {
            lines.add(new AccountingPostingService.LineCommand(
                    requireLedger(cmd.companyId(), "ROUND_OFF").getId(),
                    BigDecimal.ZERO, roundOff.abs(), null, "Purchase round off", null, null, null
            ));
        }

        lines.add(new AccountingPostingService.LineCommand(
                supplier.getLedgerId(),
                BigDecimal.ZERO, roundedTotal, null,
                "Purchase bill " + suppInvNo,
                BillAllocation.AllocationType.NEW_REF, suppInvNo, inv.getDueDate()
        ));

        Voucher voucher = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                cmd.companyId(), branch.getId(), fy.getId(), "PURCHASE", null,
                cmd.invoiceDate(), suppInvNo, cmd.invoiceDate(),
                "Purchase Invoice " + suppInvNo + " from " + supplier.getName(), true,
                "PURCHASE_INVOICE", String.valueOf(inv.getId()),
                "PURCHASE_INV_" + inv.getId(), lines
        ));

        inv.setVoucherId(voucher.getId());
        inv.setInvoiceNumber(voucher.getVoucherNumber());
        inv = purchaseInvoiceRepository.save(inv);

        TaxTransaction taxTx = new TaxTransaction();
        taxTx.setCompanyId(cmd.companyId());
        taxTx.setFinancialYearId(fy.getId());
        taxTx.setVoucherId(voucher.getId());
        taxTx.setDirection(TaxTransaction.Direction.INPUT);
        taxTx.setPartyGstin(supplier.getGstin());
        taxTx.setPlaceOfSupplyStateCode(company.getStateCode());
        taxTx.setSupplyType(supplyType);
        taxTx.setReverseCharge(cmd.reverseCharge());
        taxTx.setItcEligible(cmd.itcEligible());
        taxTx.setTransactionDate(cmd.invoiceDate());
        taxTx.setDocumentNumber(suppInvNo);
        taxTx.setTaxableValue(taxableTotal);
        taxTx.setCgstAmount(cgstTotal);
        taxTx.setSgstAmount(sgstTotal);
        taxTx.setIgstAmount(igstTotal);
        taxTx.setCessAmount(cessTotal);
        taxTransactionRepository.save(taxTx);

        auditService.log(cmd.companyId(), "PURCHASES", "PurchaseInvoice", inv.getId(), "CREATE",
                "Recorded purchase #" + inv.getInvoiceNumber() + " (" + suppInvNo + ") total " + inv.getGrandTotal(),
                null, null);
        return inv;
    }

    private Ledger requireLedger(Long companyId, String code) {
        return ledgerRepository.findByCompanyIdAndCode(companyId, code)
                .orElseThrow(() -> new BusinessException("System ledger missing: " + code));
    }

    private FinancialYear resolveFy(Long companyId, Long fyId) {
        if (fyId != null) {
            return fyRepository.findByIdAndCompanyId(fyId, companyId)
                    .orElseThrow(() -> new BusinessException("Financial year not found"));
        }
        return fyRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(companyId)
                .orElseThrow(() -> new BusinessException("No active financial year"));
    }
}
