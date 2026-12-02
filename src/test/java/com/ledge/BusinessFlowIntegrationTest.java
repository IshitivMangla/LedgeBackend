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
class BusinessFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void integratedPurchaseInventoryGstSalesPdfBankingAndReconciliation() throws Exception {
        // Register user & create company in Maharashtra (27)
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "biz.owner@example.in",
                                  "fullName": "Biz Owner",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        LocalDate today = LocalDate.now();
        int fyStart = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        LocalDate txDate = LocalDate.of(fyStart, 6, 15);

        MvcResult compRes = mockMvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "BIZ_MH",
                                  "name": "Navrang Electronics Pvt Ltd",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27",
                                  "gstin": "27AABCN1234A1Z5"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long companyId = objectMapper.readTree(compRes.getResponse().getContentAsString()).get("id").asLong();

        // Lookup unit NOS
        MvcResult unitsRes = mockMvc.perform(get("/api/v1/inventory/units")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        long unitId = objectMapper.readTree(unitsRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Create FIFO product (18% GST)
        MvcResult prodRes = mockMvc.perform(post("/api/v1/inventory/products")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitId": %d,
                                  "sku": "INV-CTRL-01",
                                  "name": "Industrial Sensor Module",
                                  "hsnSac": "9032",
                                  "gstRate": 18.0,
                                  "purchasePrice": 1000.00,
                                  "sellingPrice": 1500.00,
                                  "reorderLevel": 5,
                                  "valuationMethod": "FIFO",
                                  "allowNegativeStock": false
                                }
                                """.formatted(unitId)))
                .andExpect(status().isOk())
                .andReturn();
        long productId = objectMapper.readTree(prodRes.getResponse().getContentAsString()).get("id").asLong();

        // Create Intra-state Customer (Maharashtra 27) & Inter-state Supplier (Gujarat 24)
        MvcResult custRes = mockMvc.perform(post("/api/v1/parties/customers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "CUST01",
                                  "name": "Pune Automation Ltd",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27",
                                  "gstin": "27AABCP5678B1Z2"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode custNode = objectMapper.readTree(custRes.getResponse().getContentAsString());
        long customerId = custNode.get("id").asLong();
        long customerLedgerId = custNode.get("ledgerId").asLong();

        MvcResult suppRes = mockMvc.perform(post("/api/v1/parties/suppliers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "SUPP01",
                                  "name": "Surat Components Co",
                                  "stateName": "Gujarat",
                                  "stateCode": "24",
                                  "gstin": "24AABCS9999C1Z1"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long supplierId = objectMapper.readTree(suppRes.getResponse().getContentAsString()).get("id").asLong();

        // Negative stock guard: selling before purchasing must fail
        mockMvc.perform(post("/api/v1/sales/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": %d,
                                  "invoiceDate": "%s",
                                  "items": [{"productId": %d, "quantity": 2, "unitPrice": 1500.00}]
                                }
                                """.formatted(customerId, txDate, productId)))
                .andExpect(status().isBadRequest());

        // Purchase 10 units @ 1,000 from Gujarat supplier -> Inter-state IGST 18% (1,800) => Total 11,800
        MvcResult purRes = mockMvc.perform(post("/api/v1/purchases/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierId": %d,
                                  "supplierInvoiceNo": "GJ-8891",
                                  "invoiceDate": "%s",
                                  "itcEligible": true,
                                  "items": [{"productId": %d, "quantity": 10, "unitPrice": 1000.00}]
                                }
                                """.formatted(supplierId, txDate, productId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode purJson = objectMapper.readTree(purRes.getResponse().getContentAsString());
        assertThat(purJson.get("supplyType").asText()).isEqualTo("INTER_STATE");
        assertThat(new BigDecimal(purJson.get("igstAmount").asText())).isEqualByComparingTo("1800.0000");

        // Duplicate supplier invoice must be rejected (409)
        mockMvc.perform(post("/api/v1/purchases/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierId": %d,
                                  "supplierInvoiceNo": "GJ-8891",
                                  "invoiceDate": "%s",
                                  "itcEligible": true,
                                  "items": [{"productId": %d, "quantity": 1, "unitPrice": 1000.00}]
                                }
                                """.formatted(supplierId, txDate, productId)))
                .andExpect(status().isConflict());

        // Sell 4 units @ 1,500 to Maharashtra customer -> Intra-state CGST 9% (540) + SGST 9% (540) => Total 7,080
        MvcResult saleRes = mockMvc.perform(post("/api/v1/sales/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": %d,
                                  "invoiceDate": "%s",
                                  "items": [{"productId": %d, "quantity": 4, "unitPrice": 1500.00}]
                                }
                                """.formatted(customerId, txDate, productId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode saleJson = objectMapper.readTree(saleRes.getResponse().getContentAsString());
        long saleId = saleJson.get("id").asLong();
        assertThat(saleJson.get("supplyType").asText()).isEqualTo("INTRA_STATE");
        assertThat(new BigDecimal(saleJson.get("cgstAmount").asText())).isEqualByComparingTo("540.0000");
        assertThat(new BigDecimal(saleJson.get("sgstAmount").asText())).isEqualByComparingTo("540.0000");
        assertThat(new BigDecimal(saleJson.get("grandTotal").asText())).isEqualByComparingTo("7080.0000");

        // PDF generation works
        MvcResult pdfRes = mockMvc.perform(get("/api/v1/sales/invoices/" + saleId + "/pdf")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(pdfRes.getResponse().getContentAsByteArray().length).isGreaterThan(500);

        // E-Invoice honest adapter returns PENDING_INTEGRATION (never fakes IRN)
        MvcResult einvRes = mockMvc.perform(post("/api/v1/sales/invoices/" + saleId + "/einvoice")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode einvJson = objectMapper.readTree(einvRes.getResponse().getContentAsString());
        assertThat(einvJson.get("status").asText()).isEqualTo("PENDING_INTEGRATION");
        assertThat(einvJson.get("irn").isNull()).isTrue();

        // Stock summary must show 6 remaining units valued at 6,000
        MvcResult stockRes = mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode stockRow = objectMapper.readTree(stockRes.getResponse().getContentAsString()).get(0);
        assertThat(new BigDecimal(stockRow.get("availableQty").asText())).isEqualByComparingTo("6");
        assertThat(new BigDecimal(stockRow.get("totalValue").asText())).isEqualByComparingTo("6000.0000");

        // Create Bank Account + Receipt + Bank Statement dedup import
        MvcResult bankRes = mockMvc.perform(post("/api/v1/banking/accounts")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountName": "HDFC Current A/c",
                                  "bankName": "HDFC Bank",
                                  "accountNumber": "50200012345678",
                                  "ifscCode": "HDFC0000001",
                                  "openingBalance": 0
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long bankId = objectMapper.readTree(bankRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/banking/receipts")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bankAccountId": %d,
                                  "partyLedgerId": %d,
                                  "salesInvoiceId": %d,
                                  "date": "%s",
                                  "amount": 7080.00,
                                  "paymentMode": "NEFT",
                                  "referenceNo": "UTR123456"
                                }
                                """.formatted(bankId, customerLedgerId, saleId, txDate)))
                .andExpect(status().isOk());

        for (String parties : java.util.List.of("customers", "suppliers")) {
            var outstanding = mockMvc.perform(get("/api/v1/parties/" + parties + "/outstanding")
                            .header("Authorization", "Bearer " + token)
                            .header("X-Company-Id", companyId))
                    .andExpect(status().isOk()).andReturn();
            JsonNode row = objectMapper.readTree(outstanding.getResponse().getContentAsString()).get(0);
            var statement = mockMvc.perform(get("/api/v1/accounting/reports/ledgers/" + row.get("ledgerId").asLong() + "/statement")
                            .header("Authorization", "Bearer " + token)
                            .header("X-Company-Id", companyId))
                    .andExpect(status().isOk()).andReturn();
            JsonNode ledger = objectMapper.readTree(statement.getResponse().getContentAsString());
            assertThat(row.get("balance").decimalValue()).isEqualByComparingTo(ledger.get("closingBalance").decimalValue());
            assertThat(row.get("drCr").asText()).isEqualTo(ledger.get("closingType").asText());
        }

        // Import statement twice -> second import skips duplicate
        String stmtBody = """
                {
                  "rows": [
                    {
                      "transactionDate": "%s",
                      "description": "NEFT PUNE AUTOMATION",
                      "referenceNo": "UTR123456",
                      "debitAmount": 0,
                      "creditAmount": 7080.00
                    }
                  ]
                }
                """.formatted(txDate);
        mockMvc.perform(post("/api/v1/banking/accounts/" + bankId + "/import-statement")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stmtBody))
                .andExpect(status().isOk());

        MvcResult dupImport = mockMvc.perform(post("/api/v1/banking/accounts/" + bankId + "/import-statement")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stmtBody))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(dupImport.getResponse().getContentAsString()).get("skippedDuplicates").asInt())
                .isEqualTo(1);

        // Verify Trial Balance & Balance Sheet still reconcile across all integrated modules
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
