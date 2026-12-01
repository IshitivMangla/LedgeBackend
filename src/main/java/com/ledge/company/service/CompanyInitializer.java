package com.ledge.company.service;

import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;

/**
 * Extension hook implemented by accounting/taxation modules to seed
 * default Chart of Accounts, Voucher Types, and GST tax rules for a new company.
 */
public interface CompanyInitializer {
    void initializeForNewCompany(Company company, FinancialYear initialYear);
}
