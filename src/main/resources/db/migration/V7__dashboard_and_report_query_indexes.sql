CREATE INDEX idx_vouchers_company_fy_status_date
    ON vouchers (company_id, financial_year_id, status, voucher_date, id);

CREATE INDEX idx_voucher_lines_company_voucher_ledger
    ON voucher_lines (company_id, voucher_id, ledger_id);

CREATE INDEX idx_eway_bills_company_required_status
    ON eway_bills (company_id, eway_bill_required, status);

CREATE INDEX idx_freight_charges_company
    ON freight_charges (company_id);
