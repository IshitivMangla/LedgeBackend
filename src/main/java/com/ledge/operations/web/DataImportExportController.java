package com.ledge.operations.web;

import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.ledge.operations.service.DataImportExportService;
import com.ledge.operations.service.DataImportExportService.EntityType;
import com.ledge.operations.service.DataImportExportService.Format;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/data")
public class DataImportExportController {
    private final DataImportExportService dataService;

    public DataImportExportController(DataImportExportService dataService) {
        this.dataService = dataService;
    }

    public record ImportRequest(
            @NotNull EntityType entityType,
            @NotNull Format format,
            @NotBlank String content,
            Map<String, String> columnMapping
    ) {}

    @PostMapping("/import/preview")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public DataImportExportService.ImportPreviewResult preview(@Valid @RequestBody ImportRequest req) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return dataService.previewImport(companyId, req.entityType(), req.format(), req.content(), req.columnMapping());
    }

    @PostMapping("/import/commit")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public DataImportExportService.ImportCommitResult commit(@Valid @RequestBody ImportRequest req) {
        TenantContext ctx = TenantContextHolder.requireCompanyContext();
        return dataService.commitImport(
                ctx.companyId(), ctx.financialYearId(), req.entityType(), req.format(), req.content(), req.columnMapping()
        );
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('REPORTS_VIEW')")
    public ResponseEntity<byte[]> export(
            @RequestParam EntityType entity,
            @RequestParam(defaultValue = "CSV") Format format
    ) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        byte[] bytes = dataService.exportData(companyId, entity, format);
        String ext = format == Format.JSON ? "json" : "csv";
        MediaType mediaType = format == Format.JSON
                ? MediaType.APPLICATION_JSON
                : MediaType.parseMediaType("text/csv");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=" + entity.name().toLowerCase() + "." + ext)
                .contentType(mediaType)
                .body(bytes);
    }

    @GetMapping("/template")
    @PreAuthorize("hasAuthority('COMPANY_MANAGE')")
    public ResponseEntity<String> template(
            @RequestParam EntityType entity,
            @RequestParam(defaultValue = "CSV") Format format
    ) {
        String sample = dataService.getSampleTemplate(entity, format);
        MediaType mediaType = format == Format.JSON
                ? MediaType.APPLICATION_JSON
                : MediaType.parseMediaType("text/csv");
        return ResponseEntity.ok().contentType(mediaType).body(sample);
    }
}
