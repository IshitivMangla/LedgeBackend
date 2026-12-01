package com.ledge.operations.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.domain.Voucher;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.service.AccountingPostingService;
import com.ledge.accounting.service.ChartOfAccountsService;
import com.ledge.accounting.service.FinancialReportService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.company.domain.Branch;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.repository.FinancialYearRepository;
import com.ledge.inventory.service.InventoryService;
import com.ledge.operations.domain.*;
import com.ledge.operations.repository.*;
import com.ledge.party.service.PartyService;
import com.ledge.taxation.service.GstService;
import com.ledge.transportation.service.TransportationService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class OperationsService {
    private final EmployeeRepository employeeRepository;
    private final SalaryRepository salaryRepository;
    private final AssetRepository assetRepository;
    private final BillOfMaterialRepository bomRepository;
    private final ManufacturingOrderRepository mfgOrderRepository;
    private final AccountGroupRepository accountGroupRepository;
    private final LedgerRepository ledgerRepository;
    private final BranchRepository branchRepository;
    private final FinancialYearRepository fyRepository;
    private final ChartOfAccountsService coaService;
    private final AccountingPostingService postingService;
    private final InventoryService inventoryService;
    private final FinancialReportService reportService;
    private final PartyService partyService;
    private final GstService gstService;
    private final TransportationService transportationService;

    public OperationsService(
            EmployeeRepository employeeRepository,
            SalaryRepository salaryRepository,
            AssetRepository assetRepository,
            BillOfMaterialRepository bomRepository,
            ManufacturingOrderRepository mfgOrderRepository,
            AccountGroupRepository accountGroupRepository,
            LedgerRepository ledgerRepository,
            BranchRepository branchRepository,
            FinancialYearRepository fyRepository,
            ChartOfAccountsService coaService,
            AccountingPostingService postingService,
            InventoryService inventoryService,
            FinancialReportService reportService,
            PartyService partyService,
            GstService gstService,
            TransportationService transportationService
    ) {
        this.employeeRepository = employeeRepository;
        this.salaryRepository = salaryRepository;
        this.assetRepository = assetRepository;
        this.bomRepository = bomRepository;
        this.mfgOrderRepository = mfgOrderRepository;
        this.accountGroupRepository = accountGroupRepository;
        this.ledgerRepository = ledgerRepository;
        this.branchRepository = branchRepository;
        this.fyRepository = fyRepository;
        this.coaService = coaService;
        this.postingService = postingService;
        this.inventoryService = inventoryService;
        this.reportService = reportService;
        this.partyService = partyService;
        this.gstService = gstService;
        this.transportationService = transportationService;
    }

    public record BomComponentInput(Long rawProductId, BigDecimal quantity) {}

    public record DashboardSummary(
            BigDecimal totalRevenue,
            BigDecimal grossProfit,
            BigDecimal netProfit,
            BigDecimal cashAndBankBalance,
            BigDecimal inventoryValue,
            long lowStockCount,
            BigDecimal netGstPayable,
            long activeShipments,
            long pendingEwayBills,
            BigDecimal totalFreightSpend
    ) {}

    public record AiQueryResponse(String question, String answer, List<String> sources) {}

    // --- Payroll ---
    @Transactional(readOnly = true)
    public List<Employee> listEmployees(Long companyId) {
        return employeeRepository.findByCompanyIdAndActiveTrueOrderByFullNameAsc(companyId);
    }

    @Transactional
    public Employee createEmployee(
            Long companyId, String code, String fullName, String department, String designation,
            LocalDate joiningDate, BigDecimal basicSalary, BigDecimal hra, BigDecimal allowances
    ) {
        Employee e = new Employee();
        e.setCompanyId(companyId);
        e.setEmployeeCode(code.trim().toUpperCase());
        e.setFullName(fullName.trim());
        e.setDepartment(department);
        e.setDesignation(designation);
        e.setJoiningDate(joiningDate);
        e.setBasicSalary(MoneyUtils.scale(basicSalary));
        e.setHra(MoneyUtils.scale(hra));
        e.setAllowances(MoneyUtils.scale(allowances));
        return employeeRepository.save(e);
    }

    @Transactional
    public Salary processMonthlySalary(
            Long companyId, Long branchId, Long fyId, Long employeeId,
            String salaryMonth, LocalDate postingDate, BigDecimal tdsDeduction
    ) {
        Employee emp = employeeRepository.findByIdAndCompanyId(employeeId, companyId)
                .orElseThrow(() -> new BusinessException("Employee not found"));
        FinancialYear fy = resolveFy(companyId, fyId);
        Branch branch = resolveBranch(companyId, branchId);

        BigDecimal gross = emp.getBasicSalary().add(emp.getHra()).add(emp.getAllowances());
        BigDecimal pf = MoneyUtils.percentage(emp.getBasicSalary(), emp.getPfRate());
        BigDecimal esi = gross.compareTo(new BigDecimal("21000")) <= 0
                ? MoneyUtils.percentage(gross, emp.getEsiRate())
                : MoneyUtils.ZERO;
        BigDecimal pt = MoneyUtils.scale(emp.getProfessionalTax());
        BigDecimal tds = MoneyUtils.scale(tdsDeduction);
        BigDecimal net = gross.subtract(pf).subtract(esi).subtract(pt).subtract(tds).max(MoneyUtils.ZERO);

        List<AccountingPostingService.LineCommand> lines = new ArrayList<>();
        lines.add(new AccountingPostingService.LineCommand(
                requireLedger(companyId, "SALARY_EXPENSE").getId(),
                gross, BigDecimal.ZERO, null, "Salary for " + emp.getFullName() + " (" + salaryMonth + ")",
                null, null, null
        ));
        if (MoneyUtils.isPositive(net)) {
            lines.add(new AccountingPostingService.LineCommand(
                    requireLedger(companyId, "SALARY_PAYABLE").getId(),
                    BigDecimal.ZERO, net, null, "Net salary payable", null, null, null
            ));
        }
        BigDecimal statutoryCred = pf.add(esi).add(pt).add(tds);
        if (MoneyUtils.isPositive(statutoryCred)) {
            lines.add(new AccountingPostingService.LineCommand(
                    requireLedger(companyId, "TDS_PAYABLE").getId(),
                    BigDecimal.ZERO, statutoryCred, null, "PF/ESI/PT/TDS payable", null, null, null
            ));
        }

        Voucher v = postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                companyId, branch.getId(), fy.getId(), "JOURNAL", null, postingDate,
                salaryMonth, postingDate, "Payroll " + salaryMonth + " - " + emp.getFullName(), true,
                "PAYROLL", emp.getId() + "-" + salaryMonth, "PAYROLL_" + emp.getId() + "_" + salaryMonth, lines
        ));

        Salary sal = new Salary();
        sal.setCompanyId(companyId);
        sal.setFinancialYearId(fy.getId());
        sal.setEmployeeId(emp.getId());
        sal.setVoucherId(v.getId());
        sal.setSalaryMonth(salaryMonth);
        sal.setGrossEarnings(gross);
        sal.setPfDeduction(pf);
        sal.setEsiDeduction(esi);
        sal.setPtDeduction(pt);
        sal.setTdsDeduction(tds);
        sal.setNetPayable(net);
        return salaryRepository.save(sal);
    }

    @Transactional(readOnly = true)
    public List<Salary> listSalaries(Long companyId, Long fyId) {
        return salaryRepository.findByCompanyIdAndFinancialYearIdOrderBySalaryMonthDescIdDesc(
                companyId, resolveFy(companyId, fyId).getId()
        );
    }

    // --- Fixed Assets ---
    @Transactional(readOnly = true)
    public List<Asset> listAssets(Long companyId) {
        return assetRepository.findByCompanyIdOrderByNameAsc(companyId);
    }

    @Transactional
    public Asset createAsset(
            Long companyId, String assetCode, String name, String category, LocalDate acquisitionDate,
            BigDecimal cost, BigDecimal salvageValue, int usefulLifeYears,
            Asset.DepreciationMethod method, BigDecimal depreciationRate
    ) {
        AccountGroup fixedGroup = accountGroupRepository.findByCompanyIdAndCode(companyId, "FIXED_ASSETS")
                .orElseThrow(() -> new BusinessException("FIXED_ASSETS group missing"));
        Ledger assetLedger = coaService.createLedger(
                companyId, fixedGroup.getId(), "FA_" + assetCode.trim().toUpperCase(),
                name.trim() + " (Fixed Asset)", assetCode, "Fixed asset account",
                MoneyUtils.ZERO, Ledger.DrCr.DR, null, null, false, false
        );

        Asset asset = new Asset();
        asset.setCompanyId(companyId);
        asset.setAssetLedgerId(assetLedger.getId());
        asset.setAssetCode(assetCode.trim().toUpperCase());
        asset.setName(name.trim());
        asset.setCategory(category);
        asset.setAcquisitionDate(acquisitionDate);
        asset.setCost(MoneyUtils.scale(cost));
        asset.setSalvageValue(MoneyUtils.scale(salvageValue));
        asset.setUsefulLifeYears(Math.max(1, usefulLifeYears));
        asset.setDepreciationMethod(method != null ? method : Asset.DepreciationMethod.SLM);
        asset.setDepreciationRate(depreciationRate != null ? depreciationRate : new BigDecimal("15.0000"));
        asset = assetRepository.save(asset);

        if (MoneyUtils.isPositive(asset.getCost())) {
            FinancialYear fy = resolveFy(companyId, null);
            Branch branch = resolveBranch(companyId, null);
            LocalDate postDate = acquisitionDate.isBefore(fy.getStartDate()) ? fy.getStartDate()
                    : (acquisitionDate.isAfter(fy.getEndDate()) ? fy.getEndDate() : acquisitionDate);
            postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                    companyId, branch.getId(), fy.getId(), "JOURNAL", null, postDate,
                    asset.getAssetCode(), postDate, "Asset acquisition: " + asset.getName(), true,
                    "FIXED_ASSET_ACQ", String.valueOf(asset.getId()), "FA_ACQ_" + asset.getId(),
                    List.of(
                            new AccountingPostingService.LineCommand(
                                    assetLedger.getId(), asset.getCost(), BigDecimal.ZERO, null,
                                    "Capitalize " + asset.getName(), null, null, null
                            ),
                            new AccountingPostingService.LineCommand(
                                    requireLedger(companyId, "OWNER_CAPITAL").getId(),
                                    BigDecimal.ZERO, asset.getCost(), null,
                                    "Capital / funding for " + asset.getName(), null, null, null
                            )
                    )
            ));
        }
        return asset;
    }

    @Transactional
    public Asset runAnnualDepreciation(Long companyId, Long branchId, Long fyId, Long assetId, LocalDate postingDate) {
        Asset asset = assetRepository.findByIdAndCompanyId(assetId, companyId)
                .orElseThrow(() -> new BusinessException("Asset not found"));
        FinancialYear fy = resolveFy(companyId, fyId);
        Branch branch = resolveBranch(companyId, branchId);

        BigDecimal depAmount;
        if (asset.getDepreciationMethod() == Asset.DepreciationMethod.SLM) {
            depAmount = asset.getCost().subtract(asset.getSalvageValue())
                    .divide(BigDecimal.valueOf(asset.getUsefulLifeYears()), MoneyUtils.SCALE, RoundingMode.HALF_UP);
        } else {
            BigDecimal bookValue = asset.getCost().subtract(asset.getAccumulatedDepreciation()).max(BigDecimal.ZERO);
            depAmount = MoneyUtils.percentage(bookValue, asset.getDepreciationRate());
        }

        BigDecimal maxRemaining = asset.getCost().subtract(asset.getSalvageValue()).subtract(asset.getAccumulatedDepreciation());
        depAmount = depAmount.min(maxRemaining.max(MoneyUtils.ZERO));
        if (!MoneyUtils.isPositive(depAmount)) {
            throw new BusinessException("Asset is already fully depreciated");
        }

        postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                companyId, branch.getId(), fy.getId(), "JOURNAL", null, postingDate,
                asset.getAssetCode(), postingDate, "Depreciation on " + asset.getName(), true,
                "FIXED_ASSET", String.valueOf(asset.getId()), null,
                List.of(
                        new AccountingPostingService.LineCommand(
                                requireLedger(companyId, "DEPRECIATION_EXPENSE").getId(),
                                depAmount, BigDecimal.ZERO, null, "Depreciation expense", null, null, null
                        ),
                        new AccountingPostingService.LineCommand(
                                requireLedger(companyId, "ACCUMULATED_DEPRECIATION").getId(),
                                BigDecimal.ZERO, depAmount, null, "Accumulated depreciation", null, null, null
                        )
                )
        ));

        asset.setAccumulatedDepreciation(asset.getAccumulatedDepreciation().add(depAmount));
        return assetRepository.save(asset);
    }

    // --- Manufacturing ---
    @Transactional(readOnly = true)
    public List<BillOfMaterial> listBoms(Long companyId) {
        return bomRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional
    public BillOfMaterial createBom(
            Long companyId, Long finishedProductId, String bomCode, String name,
            BigDecimal outputQuantity, List<BomComponentInput> components
    ) {
        BillOfMaterial bom = new BillOfMaterial();
        bom.setCompanyId(companyId);
        bom.setFinishedProductId(finishedProductId);
        bom.setBomCode(bomCode.trim().toUpperCase());
        bom.setName(name.trim());
        bom.setOutputQuantity(outputQuantity != null ? outputQuantity : BigDecimal.ONE);
        for (BomComponentInput c : components) {
            BomComponent comp = new BomComponent();
            comp.setBom(bom);
            comp.setRawProductId(c.rawProductId());
            comp.setQuantity(c.quantity());
            bom.getComponents().add(comp);
        }
        return bomRepository.save(bom);
    }

    @Transactional
    public ManufacturingOrder executeProductionOrder(
            Long companyId, Long branchId, Long fyId, Long bomId, Long warehouseId,
            LocalDate orderDate, BigDecimal plannedQty, BigDecimal labourCost, BigDecimal overheadCost
    ) {
        BillOfMaterial bom = bomRepository.findByIdAndCompanyId(bomId, companyId)
                .orElseThrow(() -> new BusinessException("BOM not found"));
        FinancialYear fy = resolveFy(companyId, fyId);
        Branch branch = resolveBranch(companyId, branchId);
        BigDecimal ratio = plannedQty.divide(bom.getOutputQuantity(), 6, RoundingMode.HALF_UP);

        BigDecimal totalMaterialCost = MoneyUtils.ZERO;
        for (BomComponent comp : bom.getComponents()) {
            BigDecimal reqQty = comp.getQuantity().multiply(ratio);
            BigDecimal cost = inventoryService.recordStockOut(
                    companyId, branch.getId(), fy.getId(), comp.getRawProductId(), warehouseId,
                    orderDate, reqQty, null, "MANUFACTURING", bom.getBomCode(), "Raw material issued for BOM " + bom.getBomCode()
            );
            totalMaterialCost = totalMaterialCost.add(cost);
        }

        BigDecimal labour = MoneyUtils.scale(labourCost);
        BigDecimal overhead = MoneyUtils.scale(overheadCost);
        BigDecimal totalCost = totalMaterialCost.add(labour).add(overhead);
        BigDecimal unitFinishedCost = totalCost.divide(plannedQty, MoneyUtils.SCALE, RoundingMode.HALF_UP);

        inventoryService.recordStockIn(
                companyId, branch.getId(), fy.getId(), bom.getFinishedProductId(), warehouseId,
                orderDate, plannedQty, unitFinishedCost, "MFG-" + orderDate, null,
                "MANUFACTURING", bom.getBomCode(), "Finished goods produced"
        );

        BigDecimal valueAdded = labour.add(overhead);
        if (MoneyUtils.isPositive(valueAdded)) {
            postingService.createOrPostVoucher(new AccountingPostingService.PostVoucherCommand(
                    companyId, branch.getId(), fy.getId(), "JOURNAL", null, orderDate,
                    bom.getBomCode(), orderDate, "Manufacturing conversion cost for " + bom.getName(), true,
                    "MANUFACTURING", bom.getBomCode(), null,
                    List.of(
                            new AccountingPostingService.LineCommand(
                                    requireLedger(companyId, "INVENTORY").getId(),
                                    valueAdded, BigDecimal.ZERO, null, "Production labour & overhead absorbed",
                                    null, null, null
                            ),
                            new AccountingPostingService.LineCommand(
                                    requireLedger(companyId, "SALARY_PAYABLE").getId(),
                                    BigDecimal.ZERO, valueAdded, null, "Conversion cost payable",
                                    null, null, null
                            )
                    )
            ));
        }

        ManufacturingOrder mo = new ManufacturingOrder();
        mo.setCompanyId(companyId);
        mo.setFinancialYearId(fy.getId());
        mo.setBomId(bom.getId());
        mo.setWarehouseId(warehouseId);
        mo.setOrderNumber("MO-" + System.currentTimeMillis());
        mo.setOrderDate(orderDate);
        mo.setPlannedQty(plannedQty);
        mo.setProducedQty(plannedQty);
        mo.setLabourCost(labour);
        mo.setOverheadCost(overhead);
        mo.setTotalProductionCost(totalCost);
        return mfgOrderRepository.save(mo);
    }

    @Transactional(readOnly = true)
    public List<ManufacturingOrder> listProductionOrders(Long companyId) {
        return mfgOrderRepository.findByCompanyIdOrderByOrderDateDescIdDesc(companyId);
    }

    // --- Dashboard, Excel Export & Read-only AI Query ---
    @Transactional(readOnly = true)
    public DashboardSummary getDashboard(Long companyId, Long fyId) {
        FinancialYear fy = resolveFy(companyId, fyId);
        var pnl = reportService.getProfitAndLoss(companyId, fy.getId(), fy.getStartDate(), fy.getEndDate());
        var tb = reportService.getTrialBalance(companyId, fy.getId(), fy.getEndDate());
        BigDecimal cashBank = tb.rows().stream()
                .filter(r -> r.groupName().toLowerCase().contains("cash") || r.groupName().toLowerCase().contains("bank"))
                .map(r -> r.closingDebit().subtract(r.closingCredit()))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);

        var stock = inventoryService.getStockSummary(companyId);
        BigDecimal invValue = stock.stream().map(InventoryService.StockSummaryRow::totalValue)
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
        long lowStock = stock.stream().filter(InventoryService.StockSummaryRow::lowStock).count();

        var gst = gstService.getGstSummary(companyId, fy.getId(), null, null);
        BigDecimal netGst = gst.netPayableCgst().add(gst.netPayableSgst()).add(gst.netPayableIgst());

        var transport = transportationService.getSummary(companyId);

        return new DashboardSummary(
                pnl.totalDirectIncome().add(pnl.totalIndirectIncome()),
                pnl.grossProfit(),
                pnl.netProfit(),
                cashBank,
                invValue,
                lowStock,
                netGst,
                transport.inTransitCount(),
                transport.pendingEwayBillCount(),
                transport.totalFreightSpend()
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportTrialBalanceExcel(Long companyId, Long fyId) {
        var tb = reportService.getTrialBalance(companyId, fyId, null);
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Trial Balance");
            Row header = sheet.createRow(0);
            String[] cols = {"Code", "Ledger", "Group", "Nature", "Opening Dr", "Opening Cr", "Period Dr", "Period Cr", "Closing Dr", "Closing Cr"};
            for (int i = 0; i < cols.length; i++) {
                header.createCell(i).setCellValue(cols[i]);
            }
            int rowIdx = 1;
            for (var r : tb.rows()) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(r.ledgerCode());
                row.createCell(1).setCellValue(r.ledgerName());
                row.createCell(2).setCellValue(r.groupName());
                row.createCell(3).setCellValue(r.nature().name());
                row.createCell(4).setCellValue(r.openingDebit().doubleValue());
                row.createCell(5).setCellValue(r.openingCredit().doubleValue());
                row.createCell(6).setCellValue(r.periodDebit().doubleValue());
                row.createCell(7).setCellValue(r.periodCredit().doubleValue());
                row.createCell(8).setCellValue(r.closingDebit().doubleValue());
                row.createCell(9).setCellValue(r.closingCredit().doubleValue());
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Excel", ex);
        }
    }

    /**
     * Read-only AI analytical assistant backed strictly by live authorised company data.
     * Never modifies ledgers, posts vouchers, or submits statutory documents.
     */
    @Transactional(readOnly = true)
    public AiQueryResponse answerReadOnlyQuery(Long companyId, Long fyId, String question) {
        String q = question.toLowerCase(Locale.ROOT);
        DashboardSummary dash = getDashboard(companyId, fyId);

        if (q.contains("profit") || q.contains("revenue")) {
            return new AiQueryResponse(
                    question,
                    "Current FY revenue is INR " + dash.totalRevenue()
                            + ", Gross Profit is INR " + dash.grossProfit()
                            + ", and Net Profit is INR " + dash.netProfit() + ".",
                    List.of("Profit & Loss Report", "Posted Accounting Vouchers")
            );
        }
        if (q.contains("gst") || q.contains("tax")) {
            return new AiQueryResponse(
                    question,
                    "Net GST payable (after eligible ITC) is currently INR " + dash.netGstPayable() + ".",
                    List.of("GST Tax Transactions", "GSTR-3B Summary")
            );
        }
        if (q.contains("stock") || q.contains("inventory") || q.contains("low")) {
            var lowItems = inventoryService.getStockSummary(companyId).stream()
                    .filter(InventoryService.StockSummaryRow::lowStock)
                    .map(r -> r.name() + " (" + r.availableQty() + " " + r.unitCode() + ")")
                    .toList();
            return new AiQueryResponse(
                    question,
                    "Total inventory value is INR " + dash.inventoryValue() + ". Low-stock items (" + lowItems.size() + "): "
                            + (lowItems.isEmpty() ? "None" : String.join(", ", lowItems)),
                    List.of("Stock Summary", "Stock Movements")
            );
        }
        if (q.contains("freight") || q.contains("shipment") || q.contains("eway") || q.contains("transport")) {
            return new AiQueryResponse(
                    question,
                    "Shipments in transit: " + dash.activeShipments()
                            + ", Pending E-Way Bills: " + dash.pendingEwayBills()
                            + ", Total Freight Spend: INR " + dash.totalFreightSpend() + ".",
                    List.of("Shipment Register", "Freight Charges", "E-Way Bill Tracker")
            );
        }
        if (q.contains("customer") || q.contains("overdue") || q.contains("outstanding")) {
            var out = partyService.getCustomerOutstanding(companyId, resolveFy(companyId, fyId).getId()).stream()
                    .filter(p -> p.balance().compareTo(BigDecimal.ZERO) > 0)
                    .map(p -> p.name() + ": INR " + p.balance() + " " + p.drCr())
                    .toList();
            return new AiQueryResponse(
                    question,
                    "Customer outstanding balances: " + (out.isEmpty() ? "None" : String.join("; ", out)),
                    List.of("Customer Outstanding", "Sundry Debtors Ledgers")
            );
        }

        return new AiQueryResponse(
                question,
                "Live Company Snapshot — Revenue: INR " + dash.totalRevenue()
                        + ", Net Profit: INR " + dash.netProfit()
                        + ", Cash & Bank: INR " + dash.cashAndBankBalance()
                        + ", Inventory Value: INR " + dash.inventoryValue()
                        + ", Net GST Payable: INR " + dash.netGstPayable() + ".",
                List.of("Live ERP Dashboard")
        );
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

    private Branch resolveBranch(Long companyId, Long branchId) {
        if (branchId != null) {
            return branchRepository.findByIdAndCompanyId(branchId, companyId)
                    .orElseThrow(() -> new BusinessException("Branch not found"));
        }
        return branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(companyId)
                .orElseThrow(() -> new BusinessException("Head office branch missing"));
    }
}
