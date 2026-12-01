package com.ledge.taxation.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.common.error.BusinessException;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.taxation.domain.EInvoiceRecord;
import com.ledge.taxation.domain.TaxRate;
import com.ledge.taxation.domain.TaxRuleConfig;
import com.ledge.taxation.service.GstService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tax")
public class TaxController {
    private final GstService gstService;
    private final FinancialYearRepository fyRepository;

    public TaxController(GstService gstService, FinancialYearRepository fyRepository) {
        this.gstService = gstService;
        this.fyRepository = fyRepository;
    }

    public record UpsertRuleRequest(
            @NotBlank String ruleCode,
            @NotBlank String ruleName,
            BigDecimal numericValue,
            String textValue,
            LocalDate effectiveFrom
    ) {}

    @GetMapping("/rates")
    @PreAuthorize("hasAuthority('TAX_VIEW')")
    public List<TaxRate> rates() {
        return gstService.listTaxRates(TenantContextHolder.requireCompanyContext().companyId());
    }

    @GetMapping("/rules")
    @PreAuthorize("hasAuthority('TAX_VIEW')")
    public List<TaxRuleConfig> rules() {
        return gstService.listRules(TenantContextHolder.requireCompanyContext().companyId());
    }

    @PostMapping("/rules")
    @PreAuthorize("hasAuthority('TAX_MANAGE')")
    public TaxRuleConfig upsertRule(@Valid @RequestBody UpsertRuleRequest req) {
        Long cid = TenantContextHolder.requireCompanyContext().companyId();
        return gstService.upsertRuleVersion(
                cid, req.ruleCode(), req.ruleName(), req.numericValue(), req.textValue(), req.effectiveFrom()
        );
    }

    @GetMapping("/gstr-summary")
    @PreAuthorize("hasAuthority('TAX_VIEW')")
    public GstService.GstSummaryReport gstrSummary(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        Long fyId = ctx.financialYearId() != null
                ? ctx.financialYearId()
                : fyRepository.findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(ctx.companyId())
                        .orElseThrow(() -> new BusinessException("No active financial year"))
                        .getId();
        return gstService.getGstSummary(ctx.companyId(), fyId, fromDate, toDate);
    }

    @GetMapping("/einvoices")
    @PreAuthorize("hasAuthority('TAX_VIEW')")
    public List<EInvoiceRecord> einvoices() {
        return gstService.listEInvoices(TenantContextHolder.requireCompanyContext().companyId());
    }
}
