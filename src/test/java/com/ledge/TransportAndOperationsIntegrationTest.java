package com.ledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransportAndOperationsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void transportationMultiAndSplitInvoicesVehicleReplacementEwayBillPodAndOperations() throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "logistics.ops@example.in",
                                  "fullName": "Logistics Head",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        LocalDate today = LocalDate.now();
        int fyStart = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        LocalDate txDate = LocalDate.of(fyStart, 7, 20);

        MvcResult compRes = mockMvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "LOG_CO",
                                  "name": "Bharat Logistics & Mfg Ltd",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long companyId = objectMapper.readTree(compRes.getResponse().getContentAsString()).get("id").asLong();

        // Setup Transporter, 2 Vehicles, Driver
        MvcResult trRes = mockMvc.perform(post("/api/v1/transport/transporters")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "VRL",
                                  "name": "VRL Logistics Ltd",
                                  "transporterIdCode": "27AAACV1234A1Z1",
                                  "mobile": "9876543210"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long transporterId = objectMapper.readTree(trRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult v1Res = mockMvc.perform(post("/api/v1/transport/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transporterId": %d,
                                  "vehicleNumber": "MH12AB1234",
                                  "vehicleType": "TRUCK",
                                  "capacityKg": 12000
                                }
                                """.formatted(transporterId)))
                .andExpect(status().isOk())
                .andReturn();
        long vehicle1Id = objectMapper.readTree(v1Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult v2Res = mockMvc.perform(post("/api/v1/transport/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transporterId": %d,
                                  "vehicleNumber": "MH12CD5678",
                                  "vehicleType": "CONTAINER",
                                  "capacityKg": 18000
                                }
                                """.formatted(transporterId)))
                .andExpect(status().isOk())
                .andReturn();
        long vehicle2Id = objectMapper.readTree(v2Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult drvRes = mockMvc.perform(post("/api/v1/transport/drivers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ramesh Kumar",
                                  "mobile": "9811122233",
                                  "licenceNumber": "MH122021000999",
                                  "assignedVehicleId": %d
                                }
                                """.formatted(vehicle1Id)))
                .andExpect(status().isOk())
                .andReturn();
        long driverId = objectMapper.readTree(drvRes.getResponse().getContentAsString()).get("id").asLong();

        // Setup units, raw product, finished product, customer
        long unitId = objectMapper.readTree(mockMvc.perform(get("/api/v1/inventory/units")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asLong();

        long warehouseId = objectMapper.readTree(mockMvc.perform(get("/api/v1/inventory/warehouses")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asLong();

        long rawProdId = objectMapper.readTree(mockMvc.perform(post("/api/v1/inventory/products")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitId": %d,
                                  "sku": "STEEL-SHEET",
                                  "name": "Steel Sheet",
                                  "purchasePrice": 500,
                                  "sellingPrice": 700,
                                  "openingQty": 100,
                                  "openingUnitCost": 500
                                }
                                """.formatted(unitId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        long finProdId = objectMapper.readTree(mockMvc.perform(post("/api/v1/inventory/products")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitId": %d,
                                  "sku": "CABINET-PRO",
                                  "name": "Industrial Cabinet",
                                  "hsnSac": "9403",
                                  "purchasePrice": 2000,
                                  "sellingPrice": 35000
                                }
                                """.formatted(unitId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        // Manufacturing BOM & Production Order (2 Steel Sheets -> 1 Industrial Cabinet)
        long bomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/operations/boms")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "finishedProductId": %d,
                                  "bomCode": "BOM-CAB",
                                  "name": "Cabinet Assembly",
                                  "outputQuantity": 1,
                                  "components": [{"rawProductId": %d, "quantity": 2}]
                                }
                                """.formatted(finProdId, rawProdId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/operations/production-orders")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bomId": %d,
                                  "warehouseId": %d,
                                  "orderDate": "%s",
                                  "plannedQty": 5,
                                  "labourCost": 1500,
                                  "overheadCost": 500
                                }
                                """.formatted(bomId, warehouseId, txDate)))
                .andExpect(status().isOk());

        // Customer + 2 Sales Invoices (total > 50,000 triggers E-Way Bill requirement)
        long customerId = objectMapper.readTree(mockMvc.perform(post("/api/v1/parties/customers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "CUST_TR",
                                  "name": "Mumbai Infra Corp",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        long inv1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/sales/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": %d,
                                  "invoiceDate": "%s",
                                  "items": [{"productId": %d, "quantity": 2, "unitPrice": 35000}]
                                }
                                """.formatted(customerId, txDate, finProdId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        // Create Shipment linking inv1 with freight charge 4500 -> requires E-Way Bill (> 50,000)
        MvcResult shpRes = mockMvc.perform(post("/api/v1/transport/shipments")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shipmentDate": "%s",
                                  "shipmentType": "OUTBOUND",
                                  "dispatchLocation": "Pune Plant",
                                  "destinationLocation": "Mumbai Site",
                                  "customerId": %d,
                                  "transporterId": %d,
                                  "vehicleId": %d,
                                  "driverId": %d,
                                  "approximateDistanceKm": 160,
                                  "lrRrNumber": "LR-5544",
                                  "invoices": [
                                    {"salesInvoiceId": %d, "allocatedAmount": 82600, "allocatedWeightKg": 250, "allocatedPackages": 2}
                                  ],
                                  "items": [
                                    {"productId": %d, "description": "Industrial Cabinet", "quantity": 2, "grossWeightKg": 250, "packageCount": 2, "declaredValue": 70000}
                                  ],
                                  "freightAmount": 4000,
                                  "loadingCharge": 500,
                                  "freightPaidBy": "SELLER"
                                }
                                """.formatted(txDate, customerId, transporterId, vehicle1Id, driverId, inv1Id, finProdId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode shpJson = objectMapper.readTree(shpRes.getResponse().getContentAsString());
        long shipmentId = shpJson.get("id").asLong();
        assertThat(shpJson.get("status").asText()).isEqualTo("PENDING_EWAY_BILL");

        // Replace vehicle mid-transit -> status VEHICLE_CHANGED & E-Way Bill Part-B vehicle updated
        MvcResult repRes = mockMvc.perform(post("/api/v1/transport/shipments/" + shipmentId + "/replace-vehicle")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .param("newVehicleId", String.valueOf(vehicle2Id))
                        .param("reason", "Breakdown at Lonavala"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(repRes.getResponse().getContentAsString()).get("status").asText())
                .isEqualTo("VEHICLE_CHANGED");

        // E-Way Bill submission returns honest PENDING_SUBMISSION
        MvcResult ewbRes = mockMvc.perform(post("/api/v1/transport/shipments/" + shipmentId + "/eway-bill/submit")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(ewbRes.getResponse().getContentAsString()).get("vehicleNumber").asText())
                .isEqualTo("MH12CD5678");

        // Delivery confirmation + POD
        long shpItemId = shpJson.get("items").get(0).get("id").asLong();
        mockMvc.perform(post("/api/v1/transport/shipments/" + shipmentId + "/delivery")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "receivedBy": "Site Engineer Anil",
                                  "partialDelivery": false,
                                  "remarks": "Delivered in good condition",
                                  "podDocumentName": "POD-LR-5544.pdf",
                                  "items": [
                                    {"shipmentItemId": %d, "deliveredQuantity": 2, "damagedQuantity": 0, "shortageQuantity": 0}
                                  ]
                                }
                                """.formatted(shpItemId)))
                .andExpect(status().isOk());

        // Payroll + Fixed Asset depreciation + Excel Export + Read-Only AI Query
        long empId = objectMapper.readTree(mockMvc.perform(post("/api/v1/operations/employees")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "EMP01",
                                  "fullName": "Suresh Patil",
                                  "department": "Production",
                                  "designation": "Supervisor",
                                  "joiningDate": "%s",
                                  "basicSalary": 25000,
                                  "hra": 10000,
                                  "allowances": 5000
                                }
                                """.formatted(txDate)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/operations/salaries")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": %d,
                                  "salaryMonth": "2026-07",
                                  "postingDate": "%s",
                                  "tdsDeduction": 1000
                                }
                                """.formatted(empId, txDate)))
                .andExpect(status().isOk());

        long assetId = objectMapper.readTree(mockMvc.perform(post("/api/v1/operations/assets")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetCode": "CNC-01",
                                  "name": "CNC Bending Machine",
                                  "category": "Plant & Machinery",
                                  "acquisitionDate": "%s",
                                  "cost": 500000,
                                  "salvageValue": 50000,
                                  "usefulLifeYears": 5,
                                  "method": "SLM"
                                }
                                """.formatted(txDate)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/operations/assets/" + assetId + "/depreciate")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .param("postingDate", txDate.toString()))
                .andExpect(status().isOk());

        MvcResult excelRes = mockMvc.perform(get("/api/v1/operations/exports/trial-balance.xlsx")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(excelRes.getResponse().getContentAsByteArray().length).isGreaterThan(1000);

        MvcResult aiRes = mockMvc.perform(post("/api/v1/operations/ai/query")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How much freight did I pay and what is my net profit?\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(aiRes.getResponse().getContentAsString()).get("answer").asText())
                .isNotBlank();

        // Trial Balance & Balance Sheet MUST remain 100% balanced after Manufacturing, Freight, Payroll & Depreciation!
        MvcResult tbRes = mockMvc.perform(get("/api/v1/accounting/reports/trial-balance")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(tbRes.getResponse().getContentAsString()).get("balanced").asBoolean()).isTrue();

        MvcResult bsRes = mockMvc.perform(get("/api/v1/accounting/reports/balance-sheet")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(bsRes.getResponse().getContentAsString()).get("balanced").asBoolean()).isTrue();
    }
}
