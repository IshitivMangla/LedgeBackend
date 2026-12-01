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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyEditAndImportExportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void editCompanyLockAndCsvJsonImportPreviewCommitAndExport() throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "import.admin@example.in",
                                  "fullName": "Import Admin",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        long companyId = objectMapper.readTree(mockMvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "IMP_CO",
                                  "name": "Initial Traders",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        // 1. Edit Company Info
        MvcResult updatedCo = mockMvc.perform(put("/api/v1/companies/current")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Initial Traders LLP",
                                  "legalName": "Initial Traders Limited Liability Partnership",
                                  "businessAddress": "Plot 42, MIDC Andheri, Mumbai",
                                  "registeredAddress": "Plot 42, MIDC Andheri, Mumbai",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27",
                                  "email": "accounts@initialtraders.in",
                                  "phone": "022-40001234",
                                  "pan": "AABCI1234A",
                                  "gstin": "27AABCI1234A1Z5",
                                  "gstRegistrationType": "REGULAR",
                                  "baseCurrency": "INR",
                                  "decimalPrecision": 2,
                                  "dateFormat": "dd-MM-yyyy"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode coJson = objectMapper.readTree(updatedCo.getResponse().getContentAsString());
        assertThat(coJson.get("name").asText()).isEqualTo("Initial Traders LLP");
        assertThat(coJson.get("gstin").asText()).isEqualTo("27AABCI1234A1Z5");

        // Lock & verify edit is blocked, then unlock
        mockMvc.perform(post("/api/v1/companies/current/lock?locked=true")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/companies/current")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Blocked Edit\",\"stateName\":\"Maharashtra\",\"stateCode\":\"27\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/companies/current/lock?locked=false")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk());

        // 2. CSV Import Preview for Customers (1 valid, 1 duplicate, 1 invalid GSTIN)
        String csvPayload = """
                {
                  "entityType": "CUSTOMERS",
                  "format": "CSV",
                  "content": "code,name,stateName,stateCode,gstin\\nC001,Alpha Retail,Maharashtra,27,27AABCA1111A1Z5\\nC001,Alpha Duplicate,Maharashtra,27,\\nC002,Bad Tax Party,Maharashtra,27,BADGSTIN"
                }
                """;
        MvcResult prevRes = mockMvc.perform(post("/api/v1/data/import/preview")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(csvPayload))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode prevJson = objectMapper.readTree(prevRes.getResponse().getContentAsString());
        assertThat(prevJson.get("validCount").asInt()).isEqualTo(1);
        assertThat(prevJson.get("duplicateCount").asInt()).isEqualTo(1);
        assertThat(prevJson.get("errorCount").asInt()).isEqualTo(1);

        // Commit CSV Import -> imports 1 valid row cleanly
        MvcResult commitCsv = mockMvc.perform(post("/api/v1/data/import/commit")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(csvPayload))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(commitCsv.getResponse().getContentAsString()).get("importedCount").asInt())
                .isEqualTo(1);

        // 3. JSON Import Products with openingQty -> imports & keeps Trial Balance balanced
        String jsonProducts = """
                {
                  "entityType": "PRODUCTS",
                  "format": "JSON",
                  "content": "[{\\"sku\\":\\"CABLE-10\\",\\"name\\":\\"Copper Cable 10m\\",\\"unitCode\\":\\"NOS\\",\\"hsnSac\\":\\"8544\\",\\"gstRate\\":18,\\"purchasePrice\\":500,\\"sellingPrice\\":750,\\"valuationMethod\\":\\"FIFO\\",\\"openingQty\\":10}]"
                }
                """;
        MvcResult commitJson = mockMvc.perform(post("/api/v1/data/import/commit")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonProducts))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(commitJson.getResponse().getContentAsString()).get("importedCount").asInt())
                .isEqualTo(1);

        // 4. Export Customers CSV & Full Company Backup JSON
        MvcResult exportCsv = mockMvc.perform(get("/api/v1/data/export?entity=CUSTOMERS&format=CSV")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exportCsv.getResponse().getContentAsString()).contains("Alpha Retail");

        MvcResult exportBackup = mockMvc.perform(get("/api/v1/data/export?entity=COMPANY_BACKUP&format=JSON")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode backupNode = objectMapper.readTree(exportBackup.getResponse().getContentAsString());
        assertThat(backupNode.get("company").get("name").asText()).isEqualTo("Initial Traders LLP");
        assertThat(backupNode.get("products").size()).isEqualTo(1);

        // Verify Trial Balance still balanced
        MvcResult tbRes = mockMvc.perform(get("/api/v1/accounting/reports/trial-balance")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(tbRes.getResponse().getContentAsString()).get("balanced").asBoolean()).isTrue();
    }
}
