package com.ledge.transportation.integration;

public interface EWayBillAdapter {
    record EwbSubmissionResult(
            boolean configured,
            boolean accepted,
            String status,
            String ewbNumber,
            String message
    ) {}

    EwbSubmissionResult generateEWayBill(
            Long companyId,
            Long shipmentId,
            String vehicleNumber,
            String transporterIdCode,
            int distanceKm
    );
}
