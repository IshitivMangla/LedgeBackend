package com.ledge.operations.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.GstinValidator;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.CompanyRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.inventory.domain.Product;
import com.ledge.inventory.domain.Unit;
import com.ledge.inventory.repository.ProductRepository;
import com.ledge.inventory.repository.UnitRepository;
import com.ledge.inventory.service.InventoryService;
import com.ledge.party.domain.Customer;
import com.ledge.party.domain.Supplier;
import com.ledge.party.repository.CustomerRepository;
import com.ledge.party.repository.SupplierRepository;
import com.ledge.party.service.PartyService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class DataImportExportService {
    public enum EntityType { CUSTOMERS, SUPPLIERS, LEDGERS, PRODUCTS, COMPANY_BACKUP }
    public enum Format { CSV, JSON }
    public enum RowStatus { VALID, DUPLICATE, ERROR }

    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final LedgerRepository ledgerRepository;
    private final AccountGroupRepository accountGroupRepository;
    private final ProductRepository productRepository;
    private final UnitRepository unitRepository;
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository fyRepository;
    private final PartyService partyService;
    private final ChartOfAccountsService coaService;
    private final InventoryService inventoryService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public DataImportExportService(
            CustomerRepository customerRepository,
            SupplierRepository supplierRepository,
            LedgerRepository ledgerRepository,
            AccountGroupRepository accountGroupRepository,
            ProductRepository productRepository,
            UnitRepository unitRepository,
            CompanyRepository companyRepository,
            BranchRepository branchRepository,
            FinancialYearRepository fyRepository,
            PartyService partyService,
            ChartOfAccountsService coaService,
            InventoryService inventoryService,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.ledgerRepository = ledgerRepository;
        this.accountGroupRepository = accountGroupRepository;
        this.productRepository = productRepository;
        this.unitRepository = unitRepository;
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.fyRepository = fyRepository;
        this.partyService = partyService;
        this.coaService = coaService;
        this.inventoryService = inventoryService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public record PreviewRow(
            int rowNumber,
            RowStatus status,
            List<String> errors,
            Map<String, String> data
    ) {}

    public record ImportPreviewResult(
            EntityType entityType,
            Format format,
            int totalRows,
            int validCount,
            int duplicateCount,
            int errorCount,
            List<String> headers,
            List<PreviewRow> rows
    ) {}

    public record ImportCommitResult(
            EntityType entityType,
            int importedCount,
            int skippedDuplicates,
            int errorCount,
            List<String> errors
    ) {}

    @Transactional(readOnly = true)
    public ImportPreviewResult previewImport(
            Long companyId,
            EntityType entityType,
            Format format,
            String content,
            Map<String, String> columnMapping
    ) {
        if (entityType == EntityType.COMPANY_BACKUP) {
            throw new BusinessException("COMPANY_BACKUP is export-only; import individual entities (CUSTOMERS, SUPPLIERS, LEDGERS, PRODUCTS)");
        }
        List<Map<String, String>> rawRows = parseRows(format, content);
        List<Map<String, String>> mappedRows = applyColumnMapping(rawRows, columnMapping);
        Set<String> headers = new LinkedHashSet<>();
        mappedRows.forEach(r -> headers.addAll(r.keySet()));

        Set<String> seenKeys = new HashSet<>();
        List<PreviewRow> previewRows = new ArrayList<>();
        int valid = 0, duplicates = 0, errors = 0;

        for (int i = 0; i < mappedRows.size(); i++) {
            Map<String, String> row = mappedRows.get(i);
            List<String> rowErrors = new ArrayList<>();
            boolean isDup = validateRow(companyId, entityType, row, seenKeys, rowErrors);

            RowStatus status;
            if (!rowErrors.isEmpty()) {
                status = RowStatus.ERROR;
                errors++;
            } else if (isDup) {
                status = RowStatus.DUPLICATE;
                duplicates++;
            } else {
                status = RowStatus.VALID;
                valid++;
            }
            previewRows.add(new PreviewRow(i + 1, status, rowErrors, row));
        }

        return new ImportPreviewResult(
                entityType, format, mappedRows.size(), valid, duplicates, errors,
                new ArrayList<>(headers), previewRows
        );
    }

    @Transactional
    public ImportCommitResult commitImport(
            Long companyId,
            Long fyId,
            EntityType entityType,
            Format format,
            String content,
            Map<String, String> columnMapping
    ) {
        ImportPreviewResult preview = previewImport(companyId, entityType, format, content, columnMapping);
        int imported = 0;
        List<String> commitErrors = new ArrayList<>();

        for (PreviewRow row : preview.rows()) {
            if (row.status() == RowStatus.ERROR) {
                commitErrors.add("Row " + row.rowNumber() + ": " + String.join("; ", row.errors()));
                continue;
            }
            if (row.status() == RowStatus.DUPLICATE) {
                continue;
            }
            try {
                persistRow(companyId, fyId, entityType, row.data());
                imported++;
            } catch (Exception ex) {
                commitErrors.add("Row " + row.rowNumber() + ": " + ex.getMessage());
            }
        }

        auditService.log(
                companyId,
                "DATA_MIGRATION",
                entityType.name(),
                null,
                "IMPORT_" + format.name(),
                "Imported " + imported + " " + entityType.name().toLowerCase()
                        + " rows (skipped " + preview.duplicateCount() + " duplicates, errors " + commitErrors.size() + ")",
                null,
                null
        );

        return new ImportCommitResult(
                entityType, imported, preview.duplicateCount(), commitErrors.size(), commitErrors
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportData(Long companyId, EntityType entityType, Format format) {
        if (entityType == EntityType.COMPANY_BACKUP) {
            if (format != Format.JSON) {
                throw new BusinessException("Full company backup export supports JSON format");
            }
            return exportCompanyBackupJson(companyId);
        }

        List<Map<String, Object>> rows = switch (entityType) {
            case CUSTOMERS -> customerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId).stream()
                    .map(c -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("code", c.getCode());
                        m.put("name", c.getName());
                        m.put("businessName", c.getBusinessName());
                        m.put("stateName", c.getStateName());
                        m.put("stateCode", c.getStateCode());
                        m.put("gstin", c.getGstin());
                        m.put("pan", c.getPan());
                        m.put("mobile", c.getMobile());
                        m.put("email", c.getEmail());
                        m.put("billingAddress", c.getBillingAddress());
                        m.put("creditLimit", c.getCreditLimit());
                        m.put("creditDays", c.getCreditDays());
                        m.put("openingBalance", c.getOpeningBalance());
                        return m;
                    }).toList();
            case SUPPLIERS -> supplierRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId).stream()
                    .map(s -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("code", s.getCode());
                        m.put("name", s.getName());
                        m.put("stateName", s.getStateName());
                        m.put("stateCode", s.getStateCode());
                        m.put("gstin", s.getGstin());
                        m.put("pan", s.getPan());
                        m.put("mobile", s.getMobile());
                        m.put("email", s.getEmail());
                        m.put("billingAddress", s.getBillingAddress());
                        m.put("msmeRegistered", s.isMsmeRegistered());
                        m.put("creditDays", s.getCreditDays());
                        m.put("openingBalance", s.getOpeningBalance());
                        return m;
                    }).toList();
            case LEDGERS -> ledgerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId).stream()
                    .map(l -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("code", l.getCode());
                        m.put("name", l.getName());
                        m.put("accountGroupCode", l.getAccountGroup().getCode());
                        m.put("accountGroupName", l.getAccountGroup().getName());
                        m.put("alias", l.getAlias());
                        m.put("openingBalance", l.getOpeningBalance());
                        m.put("openingType", l.getOpeningType().name());
                        return m;
                    }).toList();
            case PRODUCTS -> productRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId).stream()
                    .map(p -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("sku", p.getSku());
                        m.put("name", p.getName());
                        m.put("unitCode", p.getUnit().getCode());
                        m.put("hsnSac", p.getHsnSac());
                        m.put("gstRate", p.getGstRate());
                        m.put("purchasePrice", p.getPurchasePrice());
                        m.put("sellingPrice", p.getSellingPrice());
                        m.put("mrp", p.getMrp());
                        m.put("reorderLevel", p.getReorderLevel());
                        m.put("valuationMethod", p.getValuationMethod().name());
                        return m;
                    }).toList();
            default -> List.of();
        };

        if (format == Format.JSON) {
            try {
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(rows);
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to serialize JSON export", ex);
            }
        }
        return toCsvBytes(rows, defaultHeadersFor(entityType));
    }

    public String getSampleTemplate(EntityType entityType, Format format) {
        List<Map<String, Object>> sample = switch (entityType) {
            case CUSTOMERS -> List.of(mapOf(
                    "code", "CUST101", "name", "Aarav Distributors", "stateName", "Maharashtra",
                    "stateCode", "27", "gstin", "27AABCA1234A1Z5", "mobile", "9876543210",
                    "email", "billing@aarav.in", "creditLimit", "100000", "creditDays", "30", "openingBalance", "0"
            ));
            case SUPPLIERS -> List.of(mapOf(
                    "code", "SUPP101", "name", "Kaveri Components", "stateName", "Karnataka",
                    "stateCode", "29", "gstin", "29AABCK5678B1Z2", "mobile", "9822211100",
                    "email", "accounts@kaveri.in", "msmeRegistered", "true", "creditDays", "30", "openingBalance", "0"
            ));
            case LEDGERS -> List.of(mapOf(
                    "code", "TELEPHONE_EXP", "name", "Telephone & Internet", "accountGroupCode", "INDIRECT_EXPENSES",
                    "alias", "Broadband", "openingBalance", "0", "openingType", "DR"
            ));
            case PRODUCTS -> List.of(mapOf(
                    "sku", "ITEM-001", "name", "Copper Cable 10m", "unitCode", "NOS",
                    "hsnSac", "8544", "gstRate", "18", "purchasePrice", "450",
                    "sellingPrice", "650", "mrp", "750", "reorderLevel", "10",
                    "valuationMethod", "FIFO", "openingQty", "25"
            ));
            case COMPANY_BACKUP -> List.of();
        };

        if (format == Format.JSON) {
            try {
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(sample);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
        return new String(toCsvBytes(sample, defaultHeadersFor(entityType)), StandardCharsets.UTF_8);
    }

    private byte[] exportCompanyBackupJson(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new BusinessException("Company not found"));
        List<Branch> branches = branchRepository.findByCompanyIdOrderByHeadOfficeDescNameAsc(companyId);
        List<FinancialYear> fys = fyRepository.findByCompanyIdOrderByStartDateDesc(companyId);
        List<AccountGroup> groups = accountGroupRepository.findByCompanyIdOrderByNatureAscNameAsc(companyId);
        List<Ledger> ledgers = ledgerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        List<Customer> customers = customerRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        List<Supplier> suppliers = supplierRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
        List<Product> products = productRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("exportedAt", new Date().toString());
        snapshot.put("company", company);
        snapshot.put("branches", branches);
        snapshot.put("financialYears", fys);
        snapshot.put("accountGroups", groups);
        snapshot.put("ledgers", ledgers);
        snapshot.put("customers", customers);
        snapshot.put("suppliers", suppliers);
        snapshot.put("products", products);
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(snapshot);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to create company backup JSON", ex);
        }
    }

    private boolean validateRow(
            Long companyId,
            EntityType entityType,
            Map<String, String> row,
            Set<String> seenKeys,
            List<String> errors
    ) {
        switch (entityType) {
            case CUSTOMERS -> {
                String code = upper(row.get("code"));
                String name = trim(row.get("name"));
                String stateName = trim(row.get("stateName"));
                String stateCode = trim(row.get("stateCode"));
                if (code.isEmpty()) errors.add("Missing 'code'");
                if (name.isEmpty()) errors.add("Missing 'name'");
                if (stateName.isEmpty()) errors.add("Missing 'stateName'");
                if (stateCode.isEmpty()) errors.add("Missing 'stateCode'");
                validateOptionalTax(row.get("gstin"), row.get("pan"), errors);
                validateOptionalDecimal(row.get("creditLimit"), "creditLimit", errors);
                validateOptionalDecimal(row.get("openingBalance"), "openingBalance", errors);
                if (!code.isEmpty()) {
                    boolean dup = !seenKeys.add("C:" + code) || customerRepository.existsByCompanyIdAndCode(companyId, code);
                    return dup;
                }
            }
            case SUPPLIERS -> {
                String code = upper(row.get("code"));
                String name = trim(row.get("name"));
                String stateName = trim(row.get("stateName"));
                String stateCode = trim(row.get("stateCode"));
                if (code.isEmpty()) errors.add("Missing 'code'");
                if (name.isEmpty()) errors.add("Missing 'name'");
                if (stateName.isEmpty()) errors.add("Missing 'stateName'");
                if (stateCode.isEmpty()) errors.add("Missing 'stateCode'");
                validateOptionalTax(row.get("gstin"), row.get("pan"), errors);
                validateOptionalDecimal(row.get("openingBalance"), "openingBalance", errors);
                if (!code.isEmpty()) {
                    boolean dup = !seenKeys.add("S:" + code) || supplierRepository.existsByCompanyIdAndCode(companyId, code);
                    return dup;
                }
            }
            case LEDGERS -> {
                String code = upper(row.get("code"));
                String name = trim(row.get("name"));
                String groupCode = upper(row.get("accountGroupCode"));
                if (code.isEmpty()) errors.add("Missing 'code'");
                if (name.isEmpty()) errors.add("Missing 'name'");
                if (groupCode.isEmpty()) {
                    errors.add("Missing 'accountGroupCode'");
                } else if (accountGroupRepository.findByCompanyIdAndCode(companyId, groupCode).isEmpty()) {
                    errors.add("Unknown accountGroupCode: " + groupCode);
                }
                validateOptionalDecimal(row.get("openingBalance"), "openingBalance", errors);
                if (!code.isEmpty()) {
                    boolean dup = !seenKeys.add("L:" + code) || ledgerRepository.existsByCompanyIdAndCode(companyId, code);
                    return dup;
                }
            }
            case PRODUCTS -> {
                String sku = upper(row.get("sku"));
                String name = trim(row.get("name"));
                String unitCode = upper(row.getOrDefault("unitCode", "NOS"));
                if (sku.isEmpty()) errors.add("Missing 'sku'");
                if (name.isEmpty()) errors.add("Missing 'name'");
                if (unitRepository.findByCompanyIdAndCode(companyId, unitCode).isEmpty()) {
                    errors.add("Unknown unitCode: " + unitCode);
                }
                validateOptionalDecimal(row.get("gstRate"), "gstRate", errors);
                validateOptionalDecimal(row.get("purchasePrice"), "purchasePrice", errors);
                validateOptionalDecimal(row.get("sellingPrice"), "sellingPrice", errors);
                validateOptionalDecimal(row.get("openingQty"), "openingQty", errors);
                if (!sku.isEmpty()) {
                    boolean dup = !seenKeys.add("P:" + sku) || productRepository.existsByCompanyIdAndSku(companyId, sku);
                    return dup;
                }
            }
            default -> errors.add("Unsupported entity type");
        }
        return false;
    }

    private void persistRow(Long companyId, Long fyId, EntityType entityType, Map<String, String> row) {
        switch (entityType) {
            case CUSTOMERS -> partyService.createCustomer(companyId, new PartyService.CustomerCommand(
                    row.get("code"),
                    row.get("name"),
                    row.get("businessName"),
                    row.get("contactPerson"),
                    row.get("mobile"),
                    row.get("email"),
                    row.get("billingAddress"),
                    row.get("shippingAddress"),
                    row.get("stateName"),
                    row.get("stateCode"),
                    emptyToNull(row.get("gstin")),
                    emptyToNull(row.get("pan")),
                    row.get("category"),
                    parseDecimal(row.get("creditLimit"), null),
                    parseInt(row.get("creditDays"), 30),
                    parseDecimal(row.get("openingBalance"), BigDecimal.ZERO)
            ));
            case SUPPLIERS -> partyService.createSupplier(companyId, new PartyService.SupplierCommand(
                    row.get("code"),
                    row.get("name"),
                    row.get("contactPerson"),
                    row.get("mobile"),
                    row.get("email"),
                    row.get("billingAddress"),
                    row.get("stateName"),
                    row.get("stateCode"),
                    emptyToNull(row.get("gstin")),
                    emptyToNull(row.get("pan")),
                    Boolean.parseBoolean(row.getOrDefault("msmeRegistered", "false")),
                    row.get("msmeUdyamNo"),
                    row.get("category"),
                    parseInt(row.get("creditDays"), 30),
                    parseDecimal(row.get("openingBalance"), BigDecimal.ZERO)
            ));
            case LEDGERS -> {
                AccountGroup group = accountGroupRepository
                        .findByCompanyIdAndCode(companyId, upper(row.get("accountGroupCode")))
                        .orElseThrow();
                Ledger.DrCr drCr = "CR".equalsIgnoreCase(trim(row.get("openingType")))
                        ? Ledger.DrCr.CR
                        : Ledger.DrCr.DR;
                coaService.createLedger(
                        companyId,
                        group.getId(),
                        row.get("code"),
                        row.get("name"),
                        row.get("alias"),
                        row.get("description"),
                        parseDecimal(row.get("openingBalance"), BigDecimal.ZERO),
                        drCr,
                        null, null, false, false
                );
            }
            case PRODUCTS -> {
                Unit unit = unitRepository
                        .findByCompanyIdAndCode(companyId, upper(row.getOrDefault("unitCode", "NOS")))
                        .orElseThrow();
                Product.ValuationMethod method = parseValuationMethod(row.get("valuationMethod"));
                inventoryService.createProduct(companyId, fyId, new InventoryService.CreateProductCommand(
                        null,
                        unit.getId(),
                        row.get("sku"),
                        row.get("barcode"),
                        row.get("name"),
                        row.get("description"),
                        row.get("hsnSac"),
                        parseDecimal(row.get("gstRate"), new BigDecimal("18")),
                        BigDecimal.ZERO,
                        Product.Taxability.TAXABLE,
                        parseDecimal(row.get("purchasePrice"), BigDecimal.ZERO),
                        parseDecimal(row.get("sellingPrice"), BigDecimal.ZERO),
                        parseDecimal(row.get("mrp"), BigDecimal.ZERO),
                        parseDecimal(row.get("reorderLevel"), BigDecimal.ZERO),
                        method,
                        false,
                        false,
                        parseDecimal(row.get("openingQty"), BigDecimal.ZERO),
                        parseDecimal(row.get("purchasePrice"), BigDecimal.ZERO),
                        null
                ));
            }
            default -> throw new BusinessException("Unsupported entity type");
        }
    }

    private List<Map<String, String>> parseRows(Format format, String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("Import content cannot be empty");
        }
        if (format == Format.JSON) {
            try {
                List<Map<String, Object>> parsed = objectMapper.readValue(
                        content, new TypeReference<>() {}
                );
                List<Map<String, String>> out = new ArrayList<>();
                for (Map<String, Object> item : parsed) {
                    Map<String, String> row = new LinkedHashMap<>();
                    item.forEach((k, v) -> row.put(k.trim(), v == null ? "" : String.valueOf(v).trim()));
                    out.add(row);
                }
                return out;
            } catch (Exception ex) {
                throw new BusinessException("Invalid JSON array format: " + ex.getMessage());
            }
        }
        return parseCsv(content);
    }

    private List<Map<String, String>> parseCsv(String csv) {
        List<List<String>> table = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        String normalized = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    currentRow.add(field.toString().trim());
                    field.setLength(0);
                } else if (ch == '\r' || ch == '\n') {
                    if (ch == '\r' && i + 1 < normalized.length() && normalized.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(field.toString().trim());
                    field.setLength(0);
                    if (currentRow.stream().anyMatch(s -> !s.isEmpty())) {
                        table.add(currentRow);
                    }
                    currentRow = new ArrayList<>();
                } else {
                    field.append(ch);
                }
            }
        }
        if (field.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(field.toString().trim());
            if (currentRow.stream().anyMatch(s -> !s.isEmpty())) {
                table.add(currentRow);
            }
        }

        if (table.size() < 2) {
            throw new BusinessException("CSV must contain a header row and at least one data row");
        }
        List<String> headers = table.get(0);
        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = 1; r < table.size(); r++) {
            List<String> vals = table.get(r);
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                String h = headers.get(c).trim();
                if (!h.isEmpty()) {
                    row.put(h, c < vals.size() ? vals.get(c).trim() : "");
                }
            }
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> applyColumnMapping(
            List<Map<String, String>> rawRows, Map<String, String> mapping
    ) {
        if (mapping == null || mapping.isEmpty()) {
            return rawRows;
        }
        List<Map<String, String>> mapped = new ArrayList<>();
        for (Map<String, String> r : rawRows) {
            Map<String, String> target = new LinkedHashMap<>();
            r.forEach((k, v) -> target.put(mapping.getOrDefault(k, k), v));
            mapped.add(target);
        }
        return mapped;
    }

    private byte[] toCsvBytes(List<Map<String, Object>> rows, List<String> headers) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", headers)).append('\n');
        for (Map<String, Object> row : rows) {
            List<String> cells = new ArrayList<>();
            for (String h : headers) {
                Object val = row.get(h);
                cells.add(csvEscape(val == null ? "" : String.valueOf(val)));
            }
            sb.append(String.join(",", cells)).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvEscape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private List<String> defaultHeadersFor(EntityType type) {
        return switch (type) {
            case CUSTOMERS -> List.of("code", "name", "businessName", "stateName", "stateCode",
                    "gstin", "pan", "mobile", "email", "billingAddress", "creditLimit", "creditDays", "openingBalance");
            case SUPPLIERS -> List.of("code", "name", "stateName", "stateCode", "gstin", "pan",
                    "mobile", "email", "billingAddress", "msmeRegistered", "creditDays", "openingBalance");
            case LEDGERS -> List.of("code", "name", "accountGroupCode", "alias", "openingBalance", "openingType");
            case PRODUCTS -> List.of("sku", "name", "unitCode", "hsnSac", "gstRate",
                    "purchasePrice", "sellingPrice", "mrp", "reorderLevel", "valuationMethod", "openingQty");
            case COMPANY_BACKUP -> List.of();
        };
    }

    private void validateOptionalTax(String gstin, String pan, List<String> errors) {
        if (gstin != null && !gstin.isBlank() && !GstinValidator.isValidGstin(gstin)) {
            errors.add("Invalid GSTIN: " + gstin);
        }
        if (pan != null && !pan.isBlank() && !GstinValidator.isValidPan(pan)) {
            errors.add("Invalid PAN: " + pan);
        }
    }

    private void validateOptionalDecimal(String val, String field, List<String> errors) {
        if (val == null || val.isBlank()) {
            return;
        }
        try {
            new BigDecimal(val.trim());
        } catch (NumberFormatException ex) {
            errors.add("Invalid number for " + field + ": " + val);
        }
    }

    private BigDecimal parseDecimal(String val, BigDecimal fallback) {
        if (val == null || val.isBlank()) {
            return fallback;
        }
        return new BigDecimal(val.trim());
    }

    private Integer parseInt(String val, Integer fallback) {
        if (val == null || val.isBlank()) {
            return fallback;
        }
        return Integer.valueOf(val.trim());
    }

    private Product.ValuationMethod parseValuationMethod(String val) {
        if (val == null || val.isBlank()) {
            return Product.ValuationMethod.WEIGHTED_AVERAGE;
        }
        try {
            return Product.ValuationMethod.valueOf(val.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Product.ValuationMethod.WEIGHTED_AVERAGE;
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase();
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }
}
