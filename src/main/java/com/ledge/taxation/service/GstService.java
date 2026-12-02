package com.ledge.taxation.service;

import com.ledge.common.error.BusinessException;
import com.ledge.common.util.MoneyUtils;
import com.ledge.taxation.domain.EInvoiceRecord;
import com.ledge.taxation.domain.TaxRate;
import com.ledge.taxation.domain.TaxRuleConfig;
import com.ledge.taxation.domain.TaxTransaction;
import com.ledge.taxation.integration.EInvoiceAdapter;
import com.ledge.taxation.repository.EInvoiceRecordRepository;
import com.ledge.taxation.repository.TaxRateRepository;
import com.ledge.taxation.repository.TaxRuleConfigRepository;
import com.ledge.taxation.repository.TaxTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class GstService {
    private final TaxRateRepository taxRateRepository;
    private final TaxRuleConfigRepository ruleConfigRepository;
    private final TaxTransactionRepository taxTransactionRepository;
    private final EInvoiceRecordRepository eInvoiceRecordRepository;
    private final EInvoiceAdapter eInvoiceAdapter;

    public GstService(
            TaxRateRepository taxRateRepository,
            TaxRuleConfigRepository ruleConfigRepository,
            TaxTransactionRepository taxTransactionRepository,
            EInvoiceRecordRepository eInvoiceRecordRepository,
            EInvoiceAdapter eInvoiceAdapter
    ) {
        this.taxRateRepository = taxRateRepository;
        this.ruleConfigRepository = ruleConfigRepository;
        this.taxTransactionRepository = taxTransactionRepository;
        this.eInvoiceRecordRepository = eInvoiceRecordRepository;
        this.eInvoiceAdapter = eInvoiceAdapter;
    }

    public record GstSummaryReport(
            BigDecimal totalOutwardTaxable,
            BigDecimal outputCgst,
            BigDecimal outputSgst,
            BigDecimal outputIgst,
            BigDecimal totalInwardTaxable,
            BigDecimal eligibleItcCgst,
            BigDecimal eligibleItcSgst,
            BigDecimal eligibleItcIgst,
            BigDecimal netPayableCgst,
            BigDecimal netPayableSgst,
            BigDecimal netPayableIgst,
            List<TaxTransaction> transactions
    ) {}

    @Transactional(readOnly = true)
    public List<TaxRate> listTaxRates(Long companyId) {
        return taxRateRepository.findByCompanyIdAndActiveTrueOrderByGstRateAsc(companyId);
    }

    @Transactional(readOnly = true)
    public List<TaxRuleConfig> listRules(Long companyId) {
        return ruleConfigRepository.findByCompanyIdAndActiveTrueOrderByRuleCodeAscVersionNoDesc(companyId);
    }

    @Transactional
    public TaxRuleConfig upsertRuleVersion(
            Long companyId, String ruleCode, String ruleName,
            BigDecimal numericValue, String textValue, LocalDate effectiveFrom
    ) {
        String code = ruleCode.trim().toUpperCase();
        int nextVer = ruleConfigRepository.findByCompanyIdAndActiveTrueOrderByRuleCodeAscVersionNoDesc(companyId).stream()
                .filter(r -> r.getRuleCode().equals(code))
                .mapToInt(TaxRuleConfig::getVersionNo)
                .max()
                .orElse(0) + 1;

        TaxRuleConfig cfg = new TaxRuleConfig();
        cfg.setCompanyId(companyId);
        cfg.setRuleCode(code);
        cfg.setRuleName(ruleName.trim());
        cfg.setNumericValue(numericValue);
        cfg.setTextValue(textValue);
        cfg.setEffectiveFrom(effectiveFrom != null ? effectiveFrom : LocalDate.now());
        cfg.setVersionNo(nextVer);
        return ruleConfigRepository.save(cfg);
    }

    @Transactional(readOnly = true)
    public GstSummaryReport getGstSummary(Long companyId, Long fyId, LocalDate fromDate, LocalDate toDate) {
        List<TaxTransaction> txs = (fromDate != null && toDate != null)
                ? taxTransactionRepository.findByCompanyIdAndFinancialYearIdAndTransactionDateBetweenOrderByTransactionDateAsc(
                        companyId, fyId, fromDate, toDate)
                : taxTransactionRepository.findByCompanyIdAndFinancialYearIdOrderByTransactionDateDescIdDesc(companyId, fyId);

        BigDecimal outTaxable = MoneyUtils.ZERO;
        BigDecimal outCgst = MoneyUtils.ZERO;
        BigDecimal outSgst = MoneyUtils.ZERO;
        BigDecimal outIgst = MoneyUtils.ZERO;

        BigDecimal inTaxable = MoneyUtils.ZERO;
        BigDecimal inCgst = MoneyUtils.ZERO;
        BigDecimal inSgst = MoneyUtils.ZERO;
        BigDecimal inIgst = MoneyUtils.ZERO;

        for (TaxTransaction tx : txs) {
            if (tx.getDirection() == TaxTransaction.Direction.OUTPUT) {
                outTaxable = outTaxable.add(tx.getTaxableValue());
                outCgst = outCgst.add(tx.getCgstAmount());
                outSgst = outSgst.add(tx.getSgstAmount());
                outIgst = outIgst.add(tx.getIgstAmount());
            } else {
                inTaxable = inTaxable.add(tx.getTaxableValue());
                if (tx.isItcEligible()) {
                    inCgst = inCgst.add(tx.getCgstAmount());
                    inSgst = inSgst.add(tx.getSgstAmount());
                    inIgst = inIgst.add(tx.getIgstAmount());
                }
            }
        }

        return new GstSummaryReport(
                outTaxable, outCgst, outSgst, outIgst,
                inTaxable, inCgst, inSgst, inIgst,
                outCgst.subtract(inCgst).max(MoneyUtils.ZERO),
                outSgst.subtract(inSgst).max(MoneyUtils.ZERO),
                outIgst.subtract(inIgst).max(MoneyUtils.ZERO),
                txs
        );
    }

    @Transactional(readOnly = true)
    public BigDecimal getNetPayableForDashboard(Long companyId, Long fyId) {
        TaxTransactionRepository.GstPayableTotals totals = taxTransactionRepository.summarizePayables(companyId, fyId);
        if (totals == null) return MoneyUtils.ZERO;
        return MoneyUtils.scale(totals.getCgstPayable()).max(MoneyUtils.ZERO)
                .add(MoneyUtils.scale(totals.getSgstPayable()).max(MoneyUtils.ZERO))
                .add(MoneyUtils.scale(totals.getIgstPayable()).max(MoneyUtils.ZERO));
    }

    @Transactional
    public EInvoiceRecord submitEInvoice(Long companyId, Long salesInvoiceId, String invoiceNumber, String buyerGstin) {
        if (buyerGstin == null || buyerGstin.isBlank()) {
            throw new BusinessException("B2B buyer GSTIN is required for E-Invoice IRN submission");
        }
        EInvoiceRecord record = eInvoiceRecordRepository.findByCompanyIdAndSalesInvoiceId(companyId, salesInvoiceId)
                .orElseGet(() -> {
                    EInvoiceRecord r = new EInvoiceRecord();
                    r.setCompanyId(companyId);
                    r.setSalesInvoiceId(salesInvoiceId);
                    return r;
                });

        var result = eInvoiceAdapter.submitInvoice(companyId, salesInvoiceId, invoiceNumber, buyerGstin);
        record.setProviderName(result.providerName());
        record.setStatus(EInvoiceRecord.Status.valueOf(result.status()));
        record.setIrn(result.irn());
        record.setAckNumber(result.ackNumber());
        record.setSignedQrCode(result.signedQrCode());
        if (result.accepted()) {
            record.setAckDate(Instant.now());
            record.setErrorMessage(null);
        } else {
            record.setErrorMessage(result.message());
        }
        record.setUpdatedAt(Instant.now());
        return eInvoiceRecordRepository.save(record);
    }

    @Transactional(readOnly = true)
    public List<EInvoiceRecord> listEInvoices(Long companyId) {
        return eInvoiceRecordRepository.findByCompanyIdOrderByUpdatedAtDesc(companyId);
    }
}
