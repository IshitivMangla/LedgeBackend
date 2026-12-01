package com.ledge.taxation.integration;

import org.springframework.stereotype.Component;

/**
 * Honest default adapter when authorised NIC/GSP IRP credentials are not configured.
 * Never fabricates IRNs or government acknowledgements.
 */
@Component
public class UnconfiguredEInvoiceAdapter implements EInvoiceAdapter {
    @Override
    public SubmissionResult submitInvoice(Long companyId, Long salesInvoiceId, String invoiceNumber, String buyerGstin) {
        return new SubmissionResult(
                false,
                false,
                "PENDING_INTEGRATION",
                null,
                null,
                null,
                "UNCONFIGURED",
                "E-Invoice IRP/GSP credentials are not configured. Set app.integrations.einvoice.enabled=true and configure an authorised GSP adapter to generate real IRNs."
        );
    }
}
