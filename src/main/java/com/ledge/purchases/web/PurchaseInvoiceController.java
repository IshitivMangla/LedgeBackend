package com.ledge.purchases.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.purchases.domain.PurchaseInvoice;
import com.ledge.purchases.service.PurchaseInvoiceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/purchases/invoices")
public class PurchaseInvoiceController {
    private final PurchaseInvoiceService purchaseInvoiceService;

    public PurchaseInvoiceController(PurchaseInvoiceService purchaseInvoiceService) {
        this.purchaseInvoiceService = purchaseInvoiceService;
    }

    public record ItemRequest(
            @NotNull Long productId,
            @NotNull BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            String batchNumber,
            LocalDate expiryDate
    ) {}

    public record CreatePurchaseRequest(
            @NotNull Long supplierId,
            Long warehouseId,
            @NotBlank String supplierInvoiceNo,
            @NotNull LocalDate invoiceDate,
            LocalDate dueDate,
            boolean reverseCharge,
            boolean itcEligible,
            BigDecimal freightCharge,
            String notes,
            @NotEmpty List<@Valid ItemRequest> items
    ) {}

    @GetMapping
    @PreAuthorize("hasAuthority('PURCHASE_VIEW')")
    public List<PurchaseInvoice> list() {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return purchaseInvoiceService.list(ctx.companyId(), ctx.financialYearId());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PURCHASE_WRITE')")
    public PurchaseInvoice create(@Valid @RequestBody CreatePurchaseRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return purchaseInvoiceService.createAndPost(toCommand(ctx, req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PURCHASE_WRITE')")
    public PurchaseInvoice update(@PathVariable Long id, @Valid @RequestBody CreatePurchaseRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return purchaseInvoiceService.updateAndRepost(id, toCommand(ctx, req));
    }

    private PurchaseInvoiceService.CreatePurchaseCommand toCommand(TenantContext ctx, CreatePurchaseRequest req) {
        List<PurchaseInvoiceService.ItemCommand> items = req.items().stream()
                .map(i -> new PurchaseInvoiceService.ItemCommand(
                        i.productId(), i.quantity(), i.unitPrice(), i.discountAmount(),
                        i.batchNumber(), i.expiryDate()
                ))
                .toList();
        return new PurchaseInvoiceService.CreatePurchaseCommand(
                ctx.companyId(), ctx.branchId(), ctx.financialYearId(),
                req.supplierId(), req.warehouseId(), req.supplierInvoiceNo(),
                req.invoiceDate(), req.dueDate(), req.reverseCharge(),
                req.itcEligible(), req.freightCharge(), req.notes(), items
        );
    }
}
