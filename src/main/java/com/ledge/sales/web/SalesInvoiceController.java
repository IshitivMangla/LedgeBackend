package com.ledge.sales.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.sales.domain.SalesInvoice;
import com.ledge.sales.service.SalesInvoiceService;
import com.ledge.taxation.domain.EInvoiceRecord;
import com.ledge.taxation.service.GstService;
import com.ledge.party.repository.CustomerRepository;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/sales/invoices")
public class SalesInvoiceController {
    private final SalesInvoiceService salesInvoiceService;
    private final GstService gstService;
    private final CustomerRepository customerRepository;

    public SalesInvoiceController(
            SalesInvoiceService salesInvoiceService,
            GstService gstService,
            CustomerRepository customerRepository
    ) {
        this.salesInvoiceService = salesInvoiceService;
        this.gstService = gstService;
        this.customerRepository = customerRepository;
    }

    public record InvoiceItemRequest(
            @NotNull Long productId,
            @NotNull BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            String description
    ) {}

    public record CreateInvoiceRequest(
            @NotNull Long customerId,
            Long warehouseId,
            SalesInvoice.DocumentType documentType,
            @NotNull LocalDate invoiceDate,
            LocalDate dueDate,
            String placeOfSupplyStateCode,
            boolean reverseCharge,
            BigDecimal freightCharge,
            BigDecimal packingCharge,
            String notes,
            @NotEmpty List<@Valid InvoiceItemRequest> items
    ) {}

    @GetMapping
    @PreAuthorize("hasAuthority('SALES_VIEW')")
    public List<SalesInvoice> list() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return salesInvoiceService.list(ctx.companyId(), ctx.financialYearId());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SALES_VIEW')")
    public SalesInvoice get(@PathVariable Long id) {
        return salesInvoiceService.getById(TenantContextHolder.requireCompanyContext().companyId(), id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SALES_WRITE')")
    public SalesInvoice create(@Valid @RequestBody CreateInvoiceRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return salesInvoiceService.createAndPost(toCommand(ctx, req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SALES_WRITE')")
    public SalesInvoice update(@PathVariable Long id, @Valid @RequestBody CreateInvoiceRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return salesInvoiceService.updateAndRepost(id, toCommand(ctx, req));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('SALES_WRITE')")
    public SalesInvoice cancel(@PathVariable Long id) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return salesInvoiceService.cancelInvoice(cid, id);
    }

    private SalesInvoiceService.CreateSalesInvoiceCommand toCommand(TenantContext ctx, CreateInvoiceRequest req) {
        List<SalesInvoiceService.ItemCommand> items = req.items().stream()
                .map(i -> new SalesInvoiceService.ItemCommand(
                        i.productId(), i.quantity(), i.unitPrice(), i.discountAmount(), i.description()
                ))
                .toList();
        return new SalesInvoiceService.CreateSalesInvoiceCommand(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.customerId(), req.warehouseId(), req.documentType(),
                req.invoiceDate(), req.dueDate(), req.placeOfSupplyStateCode(),
                req.reverseCharge(), req.freightCharge(), req.packingCharge(),
                req.notes(), items
        );
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAuthority('SALES_VIEW')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        byte[] bytes = salesInvoiceService.generatePdf(cid, id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=invoice-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @PostMapping("/{id}/einvoice")
    @PreAuthorize("hasAuthority('TAX_MANAGE')")
    public EInvoiceRecord submitEInvoice(@PathVariable Long id) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        SalesInvoice inv = salesInvoiceService.getById(cid, id);
        String gstin = customerRepository.findByIdAndCompanyId(inv.getCustomerId(), cid)
                .map(c -> c.getGstin())
                .orElse(null);
        return gstService.submitEInvoice(cid, inv.getId(), inv.getInvoiceNumber(), gstin);
    }
}
