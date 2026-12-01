package com.ledge.transportation.integration;

import org.springframework.stereotype.Component;

/**
 * Honest default E-Way Bill adapter when NIC/GSP credentials are not configured.
 * Never fabricates E-Way Bill numbers or government validity dates.
 */
@Component
public class UnconfiguredEWayBillAdapter implements EWayBillAdapter {
    @Override
    public EwbSubmissionResult generateEWayBill(
            Long companyId, Long shipmentId, String vehicleNumber, String transporterIdCode, int distanceKm
    ) {
        return new EwbSubmissionResult(
                false,
                false,
                "PENDING_SUBMISSION",
                null,
                "NIC E-Way Bill GSP credentials are not configured. Enable app.integrations.ewaybill.enabled=true with an authorised GSP adapter to generate official EWB numbers."
        );
    }
}
