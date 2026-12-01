package com.ledge.accounting.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.AccountGroup.Nature;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.domain.VoucherNumberSeries;
import com.ledge.accounting.domain.VoucherType;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.repository.VoucherNumberSeriesRepository;
import com.ledge.accounting.repository.VoucherTypeRepository;
import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.service.CompanyInitializer;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Order(1)
public class AccountingCompanyInitializer implements CompanyInitializer {
    private final AccountGroupRepository groupRepository;
    private final LedgerRepository ledgerRepository;
    private final VoucherTypeRepository voucherTypeRepository;
    private final VoucherNumberSeriesRepository seriesRepository;

    public AccountingCompanyInitializer(
            AccountGroupRepository groupRepository,
            LedgerRepository ledgerRepository,
            VoucherTypeRepository voucherTypeRepository,
            VoucherNumberSeriesRepository seriesRepository
    ) {
        this.groupRepository = groupRepository;
        this.ledgerRepository = ledgerRepository;
        this.voucherTypeRepository = voucherTypeRepository;
        this.seriesRepository = seriesRepository;
    }

    @Override
    @Transactional
    public void initializeForNewCompany(Company company, FinancialYear initialYear) {
        Long cid = company.getId();
        Map<String, AccountGroup> groups = new HashMap<>();

        // Primary & Sub-Groups aligned with Indian Tally/Schedule III conventions
        groups.put("ASSETS", saveGroup(cid, null, "ASSETS", "Assets", Nature.ASSET, false));
        groups.put("LIABILITIES", saveGroup(cid, null, "LIABILITIES", "Liabilities", Nature.LIABILITY, false));
        groups.put("CAPITAL", saveGroup(cid, null, "CAPITAL", "Capital Account", Nature.LIABILITY, false));
        groups.put("INCOME", saveGroup(cid, null, "INCOME", "Income", Nature.INCOME, false));
        groups.put("EXPENSES", saveGroup(cid, null, "EXPENSES", "Expenses", Nature.EXPENSE, false));

        groups.put("FIXED_ASSETS", saveGroup(cid, groups.get("ASSETS").getId(), "FIXED_ASSETS", "Fixed Assets", Nature.ASSET, false));
        groups.put("CURRENT_ASSETS", saveGroup(cid, groups.get("ASSETS").getId(), "CURRENT_ASSETS", "Current Assets", Nature.ASSET, false));
        groups.put("SUNDRY_DEBTORS", saveGroup(cid, groups.get("CURRENT_ASSETS").getId(), "SUNDRY_DEBTORS", "Sundry Debtors", Nature.ASSET, false));
        groups.put("BANK_ACCOUNTS", saveGroup(cid, groups.get("CURRENT_ASSETS").getId(), "BANK_ACCOUNTS", "Bank Accounts", Nature.ASSET, false));
        groups.put("CASH_IN_HAND", saveGroup(cid, groups.get("CURRENT_ASSETS").getId(), "CASH_IN_HAND", "Cash-in-Hand", Nature.ASSET, false));
        groups.put("STOCK_IN_HAND", saveGroup(cid, groups.get("CURRENT_ASSETS").getId(), "STOCK_IN_HAND", "Stock-in-Hand", Nature.ASSET, true));
        groups.put("LOANS_ADVANCES", saveGroup(cid, groups.get("CURRENT_ASSETS").getId(), "LOANS_ADVANCES", "Loans & Advances (Asset)", Nature.ASSET, false));

        groups.put("RESERVES_SURPLUS", saveGroup(cid, groups.get("CAPITAL").getId(), "RESERVES_SURPLUS", "Reserves & Surplus", Nature.LIABILITY, false));
        groups.put("LONG_TERM_LIABILITIES", saveGroup(cid, groups.get("LIABILITIES").getId(), "LONG_TERM_LIABILITIES", "Loans (Liability)", Nature.LIABILITY, false));
        groups.put("CURRENT_LIABILITIES", saveGroup(cid, groups.get("LIABILITIES").getId(), "CURRENT_LIABILITIES", "Current Liabilities", Nature.LIABILITY, false));
        groups.put("SUNDRY_CREDITORS", saveGroup(cid, groups.get("CURRENT_LIABILITIES").getId(), "SUNDRY_CREDITORS", "Sundry Creditors", Nature.LIABILITY, false));
        groups.put("DUTIES_TAXES", saveGroup(cid, groups.get("CURRENT_LIABILITIES").getId(), "DUTIES_TAXES", "Duties & Taxes", Nature.LIABILITY, false));

        groups.put("DIRECT_INCOME", saveGroup(cid, groups.get("INCOME").getId(), "DIRECT_INCOME", "Sales & Direct Incomes", Nature.INCOME, true));
        groups.put("INDIRECT_INCOME", saveGroup(cid, groups.get("INCOME").getId(), "INDIRECT_INCOME", "Indirect Incomes", Nature.INCOME, false));
        groups.put("DIRECT_EXPENSES", saveGroup(cid, groups.get("EXPENSES").getId(), "DIRECT_EXPENSES", "Purchases & Direct Expenses", Nature.EXPENSE, true));
        groups.put("INDIRECT_EXPENSES", saveGroup(cid, groups.get("EXPENSES").getId(), "INDIRECT_EXPENSES", "Indirect Expenses", Nature.EXPENSE, false));

        // Essential System Ledgers
        saveLedger(cid, groups.get("CASH_IN_HAND"), "CASH", "Cash-in-Hand", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("CAPITAL"), "OWNER_CAPITAL", "Owner Capital Account", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DIRECT_INCOME"), "SALES", "Sales Account", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DIRECT_EXPENSES"), "PURCHASE", "Purchase Account", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("STOCK_IN_HAND"), "INVENTORY", "Inventory Control", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("DIRECT_EXPENSES"), "COGS", "Cost of Goods Sold", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "CGST_OUTPUT", "CGST Output", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "SGST_OUTPUT", "SGST Output", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "IGST_OUTPUT", "IGST Output", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "CGST_INPUT", "CGST Input Credit", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "SGST_INPUT", "SGST Input Credit", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "IGST_INPUT", "IGST Input Credit", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("DUTIES_TAXES"), "TDS_PAYABLE", "TDS Payable", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("DIRECT_EXPENSES"), "FREIGHT_INWARD", "Freight Inward", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("INDIRECT_EXPENSES"), "FREIGHT_OUTWARD", "Freight & Forwarding Outward", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("INDIRECT_EXPENSES"), "DISCOUNT_ALLOWED", "Discount Allowed", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("INDIRECT_INCOME"), "DISCOUNT_RECEIVED", "Discount Received", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("INDIRECT_EXPENSES"), "ROUND_OFF", "Round Off", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("INDIRECT_EXPENSES"), "SALARY_EXPENSE", "Salary & Wages Expense", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("CURRENT_LIABILITIES"), "SALARY_PAYABLE", "Salary Payable", Ledger.DrCr.CR);
        saveLedger(cid, groups.get("INDIRECT_EXPENSES"), "DEPRECIATION_EXPENSE", "Depreciation Expense", Ledger.DrCr.DR);
        saveLedger(cid, groups.get("FIXED_ASSETS"), "ACCUMULATED_DEPRECIATION", "Accumulated Depreciation", Ledger.DrCr.CR);

        // All 16 Voucher Types
        List<VoucherTypeSpec> specs = List.of(
                new VoucherTypeSpec("SALES", "Sales", "BILLING", true, true, "INV-"),
                new VoucherTypeSpec("PURCHASE", "Purchase", "BILLING", true, true, "PUR-"),
                new VoucherTypeSpec("PAYMENT", "Payment", "BANKING", true, false, "PMT-"),
                new VoucherTypeSpec("RECEIPT", "Receipt", "BANKING", true, false, "RCT-"),
                new VoucherTypeSpec("CONTRA", "Contra", "BANKING", true, false, "CNT-"),
                new VoucherTypeSpec("JOURNAL", "Journal", "ACCOUNTING", true, false, "JRN-"),
                new VoucherTypeSpec("DEBIT_NOTE", "Debit Note", "ADJUSTMENT", true, true, "DN-"),
                new VoucherTypeSpec("CREDIT_NOTE", "Credit Note", "ADJUSTMENT", true, true, "CN-"),
                new VoucherTypeSpec("SALES_ORDER", "Sales Order", "ORDER", false, false, "SO-"),
                new VoucherTypeSpec("PURCHASE_ORDER", "Purchase Order", "ORDER", false, false, "PO-"),
                new VoucherTypeSpec("DELIVERY_NOTE", "Delivery Note", "LOGISTICS", false, true, "DNL-"),
                new VoucherTypeSpec("RECEIPT_NOTE", "Receipt Note", "LOGISTICS", false, true, "GRN-"),
                new VoucherTypeSpec("STOCK_JOURNAL", "Stock Journal", "INVENTORY", false, true, "STK-"),
                new VoucherTypeSpec("PHYSICAL_STOCK", "Physical Stock", "INVENTORY", false, true, "PHY-"),
                new VoucherTypeSpec("REVERSING_JOURNAL", "Reversing Journal", "ACCOUNTING", true, false, "REV-"),
                new VoucherTypeSpec("MEMORANDUM", "Memorandum", "MEMO", false, false, "MEM-")
        );

        for (VoucherTypeSpec spec : specs) {
            VoucherType vt = new VoucherType();
            vt.setCompanyId(cid);
            vt.setCode(spec.code);
            vt.setName(spec.name);
            vt.setCategory(spec.category);
            vt.setAffectsAccounts(spec.affectsAccounts);
            vt.setAffectsInventory(spec.affectsInventory);
            vt.setSystemType(true);
            vt = voucherTypeRepository.save(vt);

            VoucherNumberSeries series = new VoucherNumberSeries();
            series.setCompanyId(cid);
            series.setFinancialYearId(initialYear.getId());
            series.setVoucherTypeId(vt.getId());
            series.setPrefix(spec.prefix);
            series.setNextNumber(1L);
            series.setPadding(4);
            seriesRepository.save(series);
        }
    }

    private record VoucherTypeSpec(
            String code, String name, String category,
            boolean affectsAccounts, boolean affectsInventory, String prefix
    ) {}

    private AccountGroup saveGroup(
            Long companyId, Long parentId, String code, String name,
            Nature nature, boolean affectsGrossProfit
    ) {
        AccountGroup g = new AccountGroup();
        g.setCompanyId(companyId);
        g.setParentGroupId(parentId);
        g.setCode(code);
        g.setName(name);
        g.setNature(nature);
        g.setAffectsGrossProfit(affectsGrossProfit);
        g.setSystemGroup(true);
        return groupRepository.save(g);
    }

    private void saveLedger(
            Long companyId, AccountGroup group, String code, String name, Ledger.DrCr openingType
    ) {
        Ledger l = new Ledger();
        l.setCompanyId(companyId);
        l.setAccountGroup(group);
        l.setCode(code);
        l.setName(name);
        l.setOpeningType(openingType);
        l.setSystemLedger(true);
        ledgerRepository.save(l);
    }
}
