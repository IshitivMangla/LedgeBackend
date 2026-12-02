package com.ledge.sales.service;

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
import com.ledge.party.domain.Customer;
import com.ledge.party.repository.CustomerRepository;
import com.ledge.sales.domain.SalesInvoice;
import com.ledge.sales.domain.SalesInvoiceItem;
import com.ledge.sales.repository.SalesInvoiceRepository;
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
public class SalesInvoiceService {
    private final SalesInvoiceRepository invoiceRepository;
    private final CustomerRepository customerRepository;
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
    private final InvoicePdfService invoicePdfService;
    private final AuditService auditService;

    public SalesInvoiceService(
            SalesInvoiceRepository invoiceRepository,
            CustomerRepository customerRepository,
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
            InvoicePdfService invoicePdfService,
            AuditService auditService
    ) {
        this.invoiceRepository = invoiceRepository;
        this.customerRepository = customerRepository;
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
        this.invoicePdfService = invoicePdfService;
        this.auditService = auditService;
    }

    public record ItemCommand(
            Long productId,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            String description
    ) {}

    public record CreateSalesInvoiceCommand(
            Long companyId,
            Long branchId,
            Long financialYearId,
            Long customerId,
            Long warehouseId,
            SalesInvoice.DocumentType documentType,
            LocalDate invoiceDate,
            LocalDate dueDate,
            String placeOfSupplyStateCode,
            boolean reverseCharge,
            BigDecimal freightCharge,
            BigDecimal packingCharge,
            String notes,
            List<ItemCommand> items
    ) {}

    @Transactional(readOnly = true)
    public List<SalesInvoice> list(Long companyId, Long fyId) {
        FinancialYear fy = resolveFy(companyId, fyId);
        return invoiceRepository.findByCompanyIdAndFinancialYearIdOrderByInvoiceDateDescIdDesc(companyId, fy.getId());
    }

    @Transactional(readOnly = true)
    public SalesInvoice getById(Long companyId, Long invoiceId) {
        return invoiceRepository.findByIdAndCompanyId(invoiceId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Sales invoice not found"));
    }

    @Transactional(readOnly = true)
    public byte[] generatePdf(Long companyId, Long invoiceId) {
        SalesInvoice inv = getById(companyId, invoiceId);
        Company company = companyRepository.findById(companyId).orElseThrow();
        Customer customer = customerRepository.findByIdAndCompanyId(inv.getCustomerId(), companyId).orElseThrow();
        return invoicePdfService.renderTaxInvoicePdf(company, customer, inv);
    }

    /**
     * Atomically creates and posts a Sales Invoice:
     * 1) Computes line GST (CGST+SGST vs IGST)
     * 2) Deducts stock & calculates FIFO/Weighted-Average COGS
     * 3) Posts balanced double-entry accounting voucher (Customer Dr, Sales Cr, Output GST Cr, COGS Dr, Inventory Cr)
     * 4) Records TaxTransaction for GST registers
     */
    @Transactional
    public SalesInvoice createAndPost(CreateSalesInvoiceCommand cmd) {
        SalesInvoice invoice = new SalesInvoice();
        invoice.setInvoiceNumber("TEMP-" + System.nanoTime());
        return saveAndPost(invoice, cmd, false);
    }

    @Transactional
    public SalesInvoice updateAndRepost(Long invoiceId, CreateSalesInvoiceCommand cmd) {
        SalesInvoice existing = getById(cmd.companyId(), invoiceId);
        if (existing.getStatus() == SalesInvoice.Status.CANCELLED) {
            throw new BusinessException("Cancelled invoice cannot be edited");
        }
        if (existing.getStatus() == SalesInvoice.Status.PARTIALLY_PAID || existing.getStatus() == SalesInvoice.Status.PAID
                || existing.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("Cannot edit an invoice that already has payments recorded");
        }
        reversePriorPosting(existing, "Amended sales invoice " + existing.getInvoiceNumber());
        existing.getItems().clear();
        invoiceRepository.saveAndFlush(existing);
        return saveAndPost(existing, cmd, true);
    }

    @Transactional
    public SalesInvoice cancelInvoice(Long companyId, Long invoiceId) {
        SalesInvoice existing = getById(companyId, invoiceId);
        if (existing.getStatus() == SalesInvoice.Status.CANCELLED) {
            throw new BusinessException("Invoice is already cancelled");
        }
        if (existing.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("Cannot cancel an invoice with recorded receipts");
        }
        reversePriorPosting(existing, "Cancelled sales invoice " + existing.getInvoiceNumber());
        existing.setStatus(SalesInvoice.Status.CANCELLED);
        existing = invoiceRepository.save(existing);
        auditService.log(companyId, "SALES", "SalesInvoice", existing.getId(), "CANCEL",
                "Cancelled invoice #" + existing.getInvoiceNumber(), null, null);
        return existing;
    }

    private void reversePriorPosting(SalesInvoice existing, String reason) {
        if (existing.getVoucherId() == null) {
            return;
        }
        Voucher reversal = postingService.reverseVoucher(
                existing.getCompanyId(), existing.getVoucherId(), existing.getInvoiceDate(), reason
        );
        inventoryService.reverseStockMovements(
                existing.getCompanyId(), existing.getBranchId(), existing.getFinancialYearId(),
                "SALES_INVOICE", String.valueOf(existing.getId()), existing.getInvoiceDate(), reason
        );
        for (TaxTransaction origTx : taxTransactionRepository.findByCompanyIdAndVoucherId(
                existing.getCompanyId(), existing.getVoucherId())) {
            TaxTransaction contra = new TaxTransaction();
            contra.setCompanyId(origTx.getCompanyId());
            contra.setFinancialYearId(origTx.getFinancialYearId());
            contra.setVoucherId(reversal.getId());
            contra.setDirection(origTx.getDirection());
            contra.setPartyGstin(origTx.getPartyGstin());
            contra.setPlaceOfSupplyStateCode(origTx.getPlaceOfSupplyStateCode());
            contra.setSupplyType(origTx.getSupplyType());
            contra.setReverseCharge(origTx.isReverseCharge());
            contra.setItcEligible(origTx.isItcEligible());
            contra.setTransactionDate(existing.getInvoiceDate());
            contra.setDocumentNumber(existing.getInvoiceNumber() + "-REV");
            contra.setTaxableValue(origTx.getTaxableValue().negate());
            contra.setCgstAmount(origTx.getCgstAmount().negate());
            contra.setSgstAmount(origTx.getSgstAmount().negate());
            contra.setIgstAmount(origTx.getIgstAmount().negate());
            contra.setCessAmount(origTx.getCessAmount().negate());
            taxTransactionRepository.save(contra);
        }
    }

    private SalesInvoice saveAndPost(SalesInvoice invoice, CreateSalesInvoiceCommand cmd, boolean isEdit) {
        if (cmd.items() == null || cmd.items().isEmpty()) {
            throw new BusinessException("Sales invoice must contain at least one item");
        }
        Company company = companyRepository.findById(cmd.companyId())
                .orElseThrow(() -> new BusinessException("Company not found"));
        FinancialYear fy = resolveFy(cmd.companyId(), cmd.financialYearId());
        Branch branch = cmd.branchId() != null
                ? branchRepository.findByIdAndCompanyId(cmd.branchId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Branch not found"))
                : branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Head office branch missing"));

        Customer customer = customerRepository.findByIdAndCompanyId(cmd.customerId(), cmd.companyId())
                .orElseThrow(() -> new BusinessException("Customer not found"));
        Warehouse warehouse = cmd.warehouseId() != null
                ? warehouseRepository.findByIdAndCompanyId(cmd.warehouseId(), cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Warehouse not found"))
                : warehouseRepository.findFirstByCompanyIdAndIsDefaultTrue(cmd.companyId())
                        .orElseThrow(() -> new BusinessException("Default warehouse missing"));

        SalesInvoice.DocumentType docType = cmd.documentType() != null
                ? cmd.documentType()
                : SalesInvoice.DocumentType.TAX_INVOICE;

        String posState = (cmd.placeOfSupplyStateCode() != null && !cmd.placeOfSupplyStateCode().isBlank())
                ? cmd.placeOfSupplyStateCode().trim()
                : customer.getStateCode();
        String supplyType = gstService.determineSupplyType(
                company.getStateCode(),
                posState,
                docType == SalesInvoice.DocumentType.BILL_OF_SUPPLY
        );

        invoice.setCompanyId(cmd.companyId());
        invoice.setBranchId(branch.getId());
        invoice.setFinancialYearId(fy.getId());
        invoice.setCustomerId(customer.getId());
        invoice.setWarehouseId(warehouse.getId());
        invoice.setDocumentType(docType);
        invoice.setInvoiceDate(cmd.invoiceDate());
        invoice.setDueDate(cmd.dueDate() != null ? cmd.dueDate() : cmd.invoiceDate().plusDays(customer.getCreditDays() != null ? customer.getCreditDays() : 30));
        invoice.setPlaceOfSupplyStateCode(posState);
        invoice.setSupplyType(supplyType);
        invoice.setReverseCharge(cmd.reverseCharge());
        invoice.setFreightCharge(MoneyUtils.scale(cmd.freightCharge()));
        invoice.setPackingCharge(MoneyUtils.scale(cmd.packingCharge()));
        invoice.setNotes(cmd.notes());

        BigDecimal subtotal = MoneyUtils.ZERO;
        BigDecimal discountTotal = MoneyUtils.ZERO;
        BigDecimal taxableTotal = MoneyUtils.ZERO;
        BigDecimal cgstTotal = MoneyUtils.ZERO;
        BigDecimal sgstTotal = MoneyUtils.ZERO;
        BigDecimal igstTotal = MoneyUtils.ZERO;
        BigDecimal cessTotal = MoneyUtils.ZERO;

        for (ItemCommand ic : cmd.items()) {
            Product product = productRepository.findByIdAndCompanyId(ic.productId(), cmd.companyId())
                    .orElseThrow(() -> new BusinessException("Product not found: " + ic.productId()));

            BigDecimal rate = ic.unitPrice() != null ? ic.unitPrice() : product.getSellingPrice();
            BigDecimal disc = MoneyUtils.scale(ic.discountAmount());
            BigDecimal effectiveGstRate = product.getTaxability() == Product.Taxability.TAXABLE
                    ? product.getGstRate()
                    : BigDecimal.ZERO;

            var tax = gstService.computeLineTax(
                    ic.quantity(), rate, disc, effectiveGstRate, product.getCessRate(), supplyType
            );

            SalesInvoiceItem item = new SalesInvoiceItem();
            item.setSalesInvoice(invoice);
            item.setProductId(product.getId());
            item.setHsnSac(product.getHsnSac());
            item.setDescription(ic.description() != null && !ic.description().isBlank() ? ic.description() : product.getName());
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
            invoice.getItems().add(item);

            subtotal = subtotal.add(MoneyUtils.scale(ic.quantity().multiply(rate)));
            discountTotal = discountTotal.add(disc);
            taxableTotal = taxableTotal.add(tax.taxableAmount());
            cgstTotal = cgstTotal.add(tax.cgstAmount());
            sgstTotal = sgstTotal.add(tax.sgstAmount());
            igstTotal = igstTotal.add(tax.igstAmount());
            cessTotal = cessTotal.add(tax.cessAmount());
        }

        BigDecimal rawTotal = taxableTotal
                .add(cgstTotal)
                .add(sgstTotal)
                .add(igstTotal)
                .add(cessTotal)
                .add(invoice.getFreightCharge())
                .add(invoice.getPackingCharge());

        BigDecimal roundedTotal = rawTotal.setScale(0, RoundingMode.HALF_UP).setScale(MoneyUtils.SCALE, RoundingMode.HALF_UP);
        BigDecimal roundOff = roundedTotal.subtract(rawTotal);

        invoice.setSubtotal(subtotal);
        invoice.setDiscountTotal(discountTotal);
        invoice.setTaxableAmount(taxableTotal);
        invoice.setCgstAmount(cgstTotal);
        invoice.setSgstAmount(sgstTotal);
        invoice.setIgstAmount(igstTotal);
        invoice.setCessAmount(cessTotal);
        invoice.setRoundOff(roundOff);
        invoice.setGrandTotal(roundedTotal);

        boolean postsAccounting = docType == SalesInvoice.DocumentType.TAX_INVOICE
                || docType == SalesInvoice.DocumentType.BILL_OF_SUPPLY;
        invoice.setStatus(postsAccounting ? SalesInvoice.Status.POSTED : SalesInvoice.Status.DRAFT);
        invoice = invoiceRepository.save(invoice);

        if (postsAccounting) {
            List<AccountingPostingService.LineCommand> lines = new ArrayList<>();
            Ledger salesLedger = requireLedger(cmd.companyId(), "SALES");
            Ledger inventoryLedger = requireLedger(cmd.companyId(), "INVENTORY");
            Ledger cogsLedger = requireLedger(cmd.companyId(), "COGS");

            BigDecimal totalCogs = MoneyUtils.ZERO;
            for (SalesInvoiceItem item : invoice.getItems()) {
                BigDecimal cogs = inventoryService.recordStockOut(
                        cmd.companyId(), branch.getId(), fy.getId(), item.getProductId(), warehouse.getId(),
                        cmd.invoiceDate(), item.getQuantity(), null, "SALES_INVOICE",
                        String.valueOf(invoice.getId()), "Sales Invoice"
                );
                totalCogs = totalCogs.add(cogs);
            }

            lines.add(new AccountingPostingService.LineCommand(
                    customer.getLedgerId(), roundedTotal, BigDecimal.ZERO, null,
                    "Sales to " + customer.getName(),
                    BillAllocation.AllocationType.NEW_REF, "INV-" + invoice.getId(), invoice.getDueDate()
            ));
            lines.add(new AccountingPostingService.LineCommand(
                    salesLedger.getId(), BigDecimal.ZERO, taxableTotal, null,
                    "Sales revenue", null, null, null
            ));

            BigDecimal freightAndPacking = invoice.getFreightCharge().add(invoice.getPackingCharge());
            if (MoneyUtils.isPositive(freightAndPacking)) {
                Ledger freightLedger = requireLedger(cmd.companyId(), "FREIGHT_OUTWARD");
                lines.add(new AccountingPostingService.LineCommand(
                        freightLedger.getId(), BigDecimal.ZERO, freightAndPacking, null,
                        "Freight & packing recovered", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(cgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "CGST_OUTPUT").getId(),
                        BigDecimal.ZERO, cgstTotal, null, "Output CGST", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(sgstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "SGST_OUTPUT").getId(),
                        BigDecimal.ZERO, sgstTotal, null, "Output SGST", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(igstTotal)) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "IGST_OUTPUT").getId(),
                        BigDecimal.ZERO, igstTotal, null, "Output IGST", null, null, null
                ));
            }
            if (roundOff.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "ROUND_OFF").getId(),
                        BigDecimal.ZERO, roundOff, null, "Invoice round off", null, null, null
                ));
            } else if (roundOff.compareTo(BigDecimal.ZERO) < 0) {
                lines.add(new AccountingPostingService.LineCommand(
                        requireLedger(cmd.companyId(), "ROUND_OFF").getId(),
                        roundOff.abs(), BigDecimal.ZERO, null, "Invoice round off", null, null, null
                ));
            }
            if (MoneyUtils.isPositive(totalCogs)) {
                lines.add(new AccountingPostingService.LineCommand(
                        cogsLedger.getId(), totalCogs, BigDecimal.ZERO, null,
                        "Cost of Goods Sold", null, null, null
                ));
                lines.add(new AccountingPostingService.LineCommand(
                        inventoryLedger.getId(), BigDecimal.ZERO, totalCogs, null,
                        "Inventory reduction", null, null, null
                ));
            }

            String idempKey = isEdit
                    ? "SALES_INV_" + invoice.getId() + "_EDIT_" + System.nanoTime()
                    : "SALES_INV_" + invoice.getId();
            Voucher voucher = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                    cmd.companyId(), branch.getId(), fy.getId(), "SALES", null,
                    cmd.invoiceDate(), null, null,
                    (isEdit ? "Amended Sales Invoice to " : "Sales Invoice to ") + customer.getName(), true,
                    "SALES_INVOICE", String.valueOf(invoice.getId()),
                    idempKey, lines
            ));

            invoice.setVoucherId(voucher.getId());
            if (!isEdit || invoice.getInvoiceNumber().startsWith("TEMP-")
                    || invoice.getInvoiceNumber().startsWith("PRO-")
                    || invoice.getInvoiceNumber().startsWith("QUO-")) {
                invoice.setInvoiceNumber(voucher.getVoucherNumber());
            }
            invoice = invoiceRepository.save(invoice);

            TaxTransaction taxTx = new TaxTransaction();
            taxTx.setCompanyId(cmd.companyId());
            taxTx.setFinancialYearId(fy.getId());
            taxTx.setVoucherId(voucher.getId());
            taxTx.setDirection(TaxTransaction.Direction.OUTPUT);
            taxTx.setPartyGstin(customer.getGstin());
            taxTx.setPlaceOfSupplyStateCode(posState);
            taxTx.setSupplyType(supplyType);
            taxTx.setReverseCharge(cmd.reverseCharge());
            taxTx.setItcEligible(false);
            taxTx.setTransactionDate(cmd.invoiceDate());
            taxTx.setDocumentNumber(invoice.getInvoiceNumber());
            taxTx.setTaxableValue(taxableTotal);
            taxTx.setCgstAmount(cgstTotal);
            taxTx.setSgstAmount(sgstTotal);
            taxTx.setIgstAmount(igstTotal);
            taxTx.setCessAmount(cessTotal);
            taxTransactionRepository.save(taxTx);
        } else {
            invoice.setVoucherId(null);
            if (!isEdit || invoice.getInvoiceNumber().startsWith("TEMP-")) {
                invoice.setInvoiceNumber(docType.name().substring(0, 3) + "-" + invoice.getId());
            }
            invoice = invoiceRepository.save(invoice);
        }

        auditService.log(cmd.companyId(), "SALES", "SalesInvoice", invoice.getId(),
                isEdit ? "UPDATE" : "CREATE",
                (isEdit ? "Updated " : "Created ") + docType + " #" + invoice.getInvoiceNumber() + " total " + invoice.getGrandTotal(),
                null, null);
        return invoice;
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
