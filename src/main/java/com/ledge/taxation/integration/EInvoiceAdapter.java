package com.ledge.taxation.integration;

public interface EInvoiceAdapter {
    record SubmissionResult(
            boolean configured,
            boolean accepted,
            String status,
            String irn,
            String ackNumber,
            String signedQrCode,
            String providerName,
            String message
    ) {}

    SubmissionResult submitInvoice(Long companyId, Long salesInvoiceId, String invoiceNumber, String buyerGstin);
}
