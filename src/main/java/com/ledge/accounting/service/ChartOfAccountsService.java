package com.ledge.accounting.service;

import com.ledge.accounting.domain.AccountGroup;
import com.ledge.accounting.domain.CostCentre;
import com.ledge.accounting.domain.Ledger;
import com.ledge.accounting.repository.AccountGroupRepository;
import com.ledge.accounting.repository.CostCentreRepository;
import com.ledge.accounting.repository.LedgerRepository;
import com.ledge.accounting.repository.VoucherLineRepository;
import com.ledge.audit.service.AuditService;
import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ChartOfAccountsService {
    private final AccountGroupRepository groupRepository;
    private final LedgerRepository ledgerRepository;
    private final CostCentreRepository costCentreRepository;
    private final VoucherLineRepository voucherLineRepository;
    private final AuditService auditService;

    public ChartOfAccountsService(
            AccountGroupRepository groupRepository,
            LedgerRepository ledgerRepository,
            CostCentreRepository costCentreRepository,
            VoucherLineRepository voucherLineRepository,
            AuditService auditService
    ) {
        this.groupRepository = groupRepository;
        this.ledgerRepository = ledgerRepository;
        this.costCentreRepository = costCentreRepository;
        this.voucherLineRepository = voucherLineRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AccountGroup> listGroups(Long companyId) {
        return groupRepository.findByCompanyIdOrderByNatureAscNameAsc(companyId);
    }

    @Transactional
    public AccountGroup createGroup(
            Long companyId, Long parentGroupId, String code, String name,
            AccountGroup.Nature nature, boolean affectsGrossProfit
    ) {
        String normalizedCode = code.trim().toUpperCase();
        if (groupRepository.findByCompanyIdAndCode(companyId, normalizedCode).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "GROUP_EXISTS", "Account group code already exists");
        }
        if (parentGroupId != null) {
            AccountGroup parent = groupRepository.findByIdAndCompanyId(parentGroupId, companyId)
                    .orElseThrow(() -> new BusinessException("Parent group not found in company"));
            nature = parent.getNature();
        }
        AccountGroup group = new AccountGroup();
        group.setCompanyId(companyId);
        group.setParentGroupId(parentGroupId);
        group.setCode(normalizedCode);
        group.setName(name.trim());
        group.setNature(nature);
        group.setAffectsGrossProfit(affectsGrossProfit);
        group = groupRepository.save(group);
        auditService.log(companyId, "ACCOUNTING", "AccountGroup", group.getId(), "CREATE",
                "Created account group " + group.getName(), null, group);
        return group;
    }

    @Transactional(readOnly = true)
    public List<Ledger> listLedgers(Long companyId, String search) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return ledgerRepository.searchActiveByCompany(companyId, normalizedSearch);
    }

    @Transactional
    public Ledger createLedger(
            Long companyId, Long groupId, String code, String name, String alias,
            String description, BigDecimal openingBalance, Ledger.DrCr openingType,
            BigDecimal creditLimit, Integer creditDays, boolean billWiseEnabled, boolean costCentreEnabled
    ) {
        String normalizedCode = code.trim().toUpperCase();
        if (ledgerRepository.existsByCompanyIdAndCode(companyId, normalizedCode)) {
            throw new BusinessException(HttpStatus.CONFLICT, "LEDGER_EXISTS", "Ledger code already exists: " + normalizedCode);
        }
        AccountGroup group = groupRepository.findByIdAndCompanyId(groupId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "Account group not found"));

        Ledger ledger = new Ledger();
        ledger.setCompanyId(companyId);
        ledger.setAccountGroup(group);
        ledger.setCode(normalizedCode);
        ledger.setName(name.trim());
        ledger.setAlias(alias);
        ledger.setDescription(description);
        ledger.setOpeningBalance(MoneyUtils.scale(openingBalance));
        ledger.setOpeningType(openingType != null ? openingType : Ledger.DrCr.DR);
        ledger.setCreditLimit(creditLimit != null ? MoneyUtils.scale(creditLimit) : null);
        ledger.setCreditDays(creditDays);
        ledger.setBillWiseEnabled(billWiseEnabled);
        ledger.setCostCentreEnabled(costCentreEnabled);
        ledger = ledgerRepository.save(ledger);
        auditService.log(companyId, "ACCOUNTING", "Ledger", ledger.getId(), "CREATE",
                "Created ledger " + ledger.getName(), null, ledger);
        return ledger;
    }

    @Transactional
    public Ledger updateLedger(
            Long companyId, Long ledgerId, String name, String alias,
            String description, BigDecimal creditLimit, Integer creditDays
    ) {
        return updateLedger(companyId, ledgerId, name, alias, description, creditLimit, creditDays, null, null);
    }

    @Transactional
    public Ledger updateLedger(
            Long companyId, Long ledgerId, String name, String alias,
            String description, BigDecimal creditLimit, Integer creditDays,
            BigDecimal openingBalance, Ledger.DrCr openingType
    ) {
        Ledger ledger = ledgerRepository.findByIdAndCompanyId(ledgerId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "Ledger not found"));
        ledger.setName(name.trim());
        ledger.setAlias(alias);
        ledger.setDescription(description);
        ledger.setCreditLimit(creditLimit != null ? MoneyUtils.scale(creditLimit) : null);
        ledger.setCreditDays(creditDays);
        boolean openingBalanceChanged = (openingBalance != null
                && ledger.getOpeningBalance().compareTo(MoneyUtils.scale(openingBalance)) != 0)
                || (openingType != null && ledger.getOpeningType() != openingType);
        if (openingBalanceChanged && voucherLineRepository.existsByCompanyIdAndLedgerId(companyId, ledgerId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "OPENING_BALANCE_LOCKED",
                    "Opening balance cannot be changed after transactions have been recorded.");
        }
        if (openingBalance != null) ledger.setOpeningBalance(MoneyUtils.scale(openingBalance));
        if (openingType != null) ledger.setOpeningType(openingType);
        ledger = ledgerRepository.save(ledger);
        auditService.log(companyId, "ACCOUNTING", "Ledger", ledgerId, "UPDATE",
                "Updated ledger " + ledger.getName(), null, ledger);
        return ledger;
    }

    @Transactional
    public void deleteUnusedLedger(Long companyId, Long ledgerId) {
        Ledger ledger = ledgerRepository.findByIdAndCompanyId(ledgerId, companyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "Ledger not found"));
        if (ledger.isSystemLedger()) {
            throw new BusinessException("System ledgers cannot be deleted");
        }
        if (voucherLineRepository.existsByCompanyIdAndLedgerId(companyId, ledgerId)) {
            throw new BusinessException("Cannot delete ledger with existing voucher transactions");
        }
        ledgerRepository.delete(ledger);
        auditService.log(companyId, "ACCOUNTING", "Ledger", ledgerId, "DELETE",
                "Deleted unused ledger " + ledger.getName(), ledger, null);
    }

    @Transactional(readOnly = true)
    public List<CostCentre> listCostCentres(Long companyId) {
        return costCentreRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
    }

    @Transactional
    public CostCentre createCostCentre(Long companyId, String code, String name) {
        CostCentre cc = new CostCentre();
        cc.setCompanyId(companyId);
        cc.setCode(code.trim().toUpperCase());
        cc.setName(name.trim());
        return costCentreRepository.save(cc);
    }
}
