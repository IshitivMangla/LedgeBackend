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
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountingEngineIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void doubleEntryInvariantsReversalsAndFinancialStatementReconciliation() throws Exception {
        // Setup user + company
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "ca.accounting@example.in",
                                  "fullName": "CA Accounting",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        LocalDate today = LocalDate.now();
        int fyStartYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        LocalDate vDate = LocalDate.of(fyStartYear, 5, 10);

        MvcResult compRes = mockMvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "ACC_CORP",
                                  "name": "Apex Manufacturing Pvt Ltd",
                                  "stateName": "Karnataka",
                                  "stateCode": "29"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long companyId = objectMapper.readTree(compRes.getResponse().getContentAsString()).get("id").asLong();

        // Fetch seeded ledgers
        MvcResult ledgersRes = mockMvc.perform(get("/api/v1/accounting/ledgers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Long> ledgerIds = new HashMap<>();
        for (JsonNode node : objectMapper.readTree(ledgersRes.getResponse().getContentAsString())) {
            ledgerIds.put(node.get("code").asText(), node.get("id").asLong());
        }
        assertThat(ledgerIds).containsKeys("CASH", "OWNER_CAPITAL", "SALES", "PURCHASE");

        // Fetch groups to create Rent Expense ledger
        MvcResult groupsRes = mockMvc.perform(get("/api/v1/accounting/groups")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        Long indirectExpGroupId = null;
        for (JsonNode node : objectMapper.readTree(groupsRes.getResponse().getContentAsString())) {
            if ("INDIRECT_EXPENSES".equals(node.get("code").asText())) {
                indirectExpGroupId = node.get("id").asLong();
            }
        }
        assertThat(indirectExpGroupId).isNotNull();

        MvcResult rentRes = mockMvc.perform(post("/api/v1/accounting/ledgers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountGroupId": %d,
                                  "code": "RENT_EXP",
                                  "name": "Office Rent"
                                }
                                """.formatted(indirectExpGroupId)))
                .andExpect(status().isOk())
                .andReturn();
        long rentLedgerId = objectMapper.readTree(rentRes.getResponse().getContentAsString()).get("id").asLong();

        // 1. Unbalanced voucher must be rejected
        mockMvc.perform(post("/api/v1/accounting/vouchers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "voucherTypeCode": "JOURNAL",
                                  "voucherDate": "%s",
                                  "narration": "Unbalanced test",
                                  "postImmediately": true,
                                  "lines": [
                                    {"ledgerId": %d, "debitAmount": 1000.00, "creditAmount": 0},
                                    {"ledgerId": %d, "debitAmount": 0, "creditAmount": 900.00}
                                  ]
                                }
                                """.formatted(vDate, ledgerIds.get("CASH"), ledgerIds.get("OWNER_CAPITAL"))))
                .andExpect(status().isBadRequest());

        // 2. Post Capital Receipt: Dr Cash 100,000 / Cr Owner Capital 100,000
        mockMvc.perform(post("/api/v1/accounting/vouchers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "voucherTypeCode": "RECEIPT",
                                  "voucherDate": "%s",
                                  "narration": "Initial capital introduced",
                                  "postImmediately": true,
                                  "idempotencyKey": "cap-intro-1",
                                  "lines": [
                                    {"ledgerId": %d, "debitAmount": 100000.00, "creditAmount": 0},
                                    {"ledgerId": %d, "debitAmount": 0, "creditAmount": 100000.00}
                                  ]
                                }
                                """.formatted(vDate, ledgerIds.get("CASH"), ledgerIds.get("OWNER_CAPITAL"))))
                .andExpect(status().isOk());

        // 3. Post Purchase: Dr Purchase 40,000 / Cr Cash 40,000
        mockMvc.perform(post("/api/v1/accounting/vouchers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "voucherTypeCode": "PURCHASE",
                                  "voucherDate": "%s",
                                  "narration": "Cash purchase of goods",
                                  "postImmediately": true,
                                  "lines": [
                                    {"ledgerId": %d, "debitAmount": 40000.00, "creditAmount": 0},
                                    {"ledgerId": %d, "debitAmount": 0, "creditAmount": 40000.00}
                                  ]
                                }
                                """.formatted(vDate, ledgerIds.get("PURCHASE"), ledgerIds.get("CASH"))))
                .andExpect(status().isOk());

        // 4. Post Sales: Dr Cash 65,000 / Cr Sales 65,000
        mockMvc.perform(post("/api/v1/accounting/vouchers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "voucherTypeCode": "SALES",
                                  "voucherDate": "%s",
                                  "narration": "Cash sales",
                                  "postImmediately": true,
                                  "lines": [
                                    {"ledgerId": %d, "debitAmount": 65000.00, "creditAmount": 0},
                                    {"ledgerId": %d, "debitAmount": 0, "creditAmount": 65000.00}
                                  ]
                                }
                                """.formatted(vDate, ledgerIds.get("CASH"), ledgerIds.get("SALES"))))
                .andExpect(status().isOk());

        // 5. Post Rent Payment: Dr Rent 5,000 / Cr Cash 5,000, then test immutability & reversal
        MvcResult rentVoucherRes = mockMvc.perform(post("/api/v1/accounting/vouchers")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "voucherTypeCode": "PAYMENT",
                                  "voucherDate": "%s",
                                  "narration": "Office rent",
                                  "postImmediately": true,
                                  "lines": [
                                    {"ledgerId": %d, "debitAmount": 5000.00, "creditAmount": 0},
                                    {"ledgerId": %d, "debitAmount": 0, "creditAmount": 5000.00}
                                  ]
                                }
                                """.formatted(vDate, rentLedgerId, ledgerIds.get("CASH"))))
                .andExpect(status().isOk())
                .andReturn();
        long rentVoucherId = objectMapper.readTree(rentVoucherRes.getResponse().getContentAsString()).get("id").asLong();

        // Posted voucher cannot be cancelled directly
        mockMvc.perform(post("/api/v1/accounting/vouchers/" + rentVoucherId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isBadRequest());

        // Used ledger cannot be deleted
        mockMvc.perform(delete("/api/v1/accounting/ledgers/" + rentLedgerId)
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isBadRequest());

        // Reverse rent voucher -> net rent becomes 0, net cash returns to 125,000
        mockMvc.perform(post("/api/v1/accounting/vouchers/" + rentVoucherId + "/reverse")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk());

        // 6. Verify Trial Balance, P&L, and Balance Sheet reconcile
        MvcResult tbRes = mockMvc.perform(get("/api/v1/accounting/reports/trial-balance")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tb = objectMapper.readTree(tbRes.getResponse().getContentAsString());
        assertThat(tb.get("balanced").asBoolean()).isTrue();
        assertThat(new BigDecimal(tb.get("totalClosingDebit").asText()))
                .isEqualByComparingTo(new BigDecimal(tb.get("totalClosingCredit").asText()));

        MvcResult pnlRes = mockMvc.perform(get("/api/v1/accounting/reports/profit-loss")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode pnl = objectMapper.readTree(pnlRes.getResponse().getContentAsString());
        // Sales 65,000 - Purchase 40,000 = 25,000 gross & net profit (rent was reversed)
        assertThat(new BigDecimal(pnl.get("grossProfit").asText())).isEqualByComparingTo("25000.0000");
        assertThat(new BigDecimal(pnl.get("netProfit").asText())).isEqualByComparingTo("25000.0000");

        MvcResult bsRes = mockMvc.perform(get("/api/v1/accounting/reports/balance-sheet")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode bs = objectMapper.readTree(bsRes.getResponse().getContentAsString());
        assertThat(bs.get("balanced").asBoolean()).isTrue();
        assertThat(new BigDecimal(bs.get("totalAssets").asText())).isEqualByComparingTo("125000.0000");
        assertThat(new BigDecimal(bs.get("totalLiabilitiesAndCapital").asText())).isEqualByComparingTo("125000.0000");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/v1/accounting/ledgers/" + rentLedgerId)
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Office Rent","openingBalance":42.1234,"openingType":"CR"}
                                """))
                .andExpect(status().isOk());

        MvcResult statementRes = mockMvc.perform(get("/api/v1/accounting/reports/ledgers/" + rentLedgerId + "/statement")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk()).andReturn();
        JsonNode statement = objectMapper.readTree(statementRes.getResponse().getContentAsString());
        assertThat(statement.get("entries").size()).isEqualTo(2);
        assertThat(statement.get("closingBalance").decimalValue()).isEqualByComparingTo("42.1234");
        assertThat(statement.get("closingType").asText()).isEqualTo("CR");
    }
}
