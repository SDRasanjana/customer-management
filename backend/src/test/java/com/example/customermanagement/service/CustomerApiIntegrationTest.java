package com.example.customermanagement.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCreateViewUpdateAndListCustomers() throws Exception {
        String createPayload = """
                {
                  \"name\": \"Nadeesha Jayasekara\",
                  \"dateOfBirth\": \"1995-08-17\",
                  \"nicNumber\": \"950817999V\",
                  \"mobileNumbers\": [\"+94770000000\", \"+94771111111\"],
                  \"addresses\": [
                    {
                      \"addressLine1\": \"No 1 Flower Road\",
                      \"addressLine2\": \"\",
                      \"city\": \"Colombo\",
                      \"country\": \"Sri Lanka\"
                    }
                  ],
                  \"familyMemberIds\": []
                }
                """;

        String createResult = mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode created = objectMapper.readTree(createResult);
        long customerId = created.get("id").asLong();

        String listResult = mockMvc.perform(get("/api/customers")
                        .param("page", "0")
                        .param("size", "10")
                        .param("search", "Nadeesha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode listNode = objectMapper.readTree(listResult);
        assertThat(listNode.get("content").isArray()).isTrue();
        assertThat(listNode.get("content").size()).isGreaterThanOrEqualTo(1);

        String updatePayload = """
                {
                  \"name\": \"Nadeesha Jayasekara Updated\",
                  \"dateOfBirth\": \"1995-08-17\",
                  \"nicNumber\": \"950817999V\",
                  \"mobileNumbers\": [\"+94772222222\"],
                  \"addresses\": [
                    {
                      \"addressLine1\": \"No 7 Palm Grove\",
                      \"addressLine2\": \"Apt 3\",
                      \"city\": \"Kandy\",
                      \"country\": \"Sri Lanka\"
                    }
                  ],
                  \"familyMemberIds\": []
                }
                """;

        mockMvc.perform(put("/api/customers/{id}", customerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk());

        String detailResult = mockMvc.perform(get("/api/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode detail = objectMapper.readTree(detailResult);
        assertThat(detail.get("name").asText()).isEqualTo("Nadeesha Jayasekara Updated");
        assertThat(detail.get("addresses").size()).isEqualTo(1);
    }

    @Test
    void shouldBulkCreateAndUpsertUsingExcel() throws Exception {
        byte[] createFile = createWorkbook(
                new String[]{"Name", "DateOfBirth", "NICNumber"},
                new String[][]{
                        {"Kamal Perera", "1990-01-01", "900101111V"},
                        {"Saman Silva", "1991-02-02", "910202222V"}
                }
        );

        MockMultipartFile createMultipart = new MockMultipartFile(
                "file",
                "bulk-create.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                createFile
        );

        String createResponse = mockMvc.perform(multipart("/api/customers/bulk/create")
                        .file(createMultipart))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode createNode = objectMapper.readTree(createResponse);
        assertThat(createNode.get("created").asLong()).isEqualTo(2);

        byte[] upsertFile = createWorkbook(
                new String[]{"Name", "DateOfBirth", "NICNumber"},
                new String[][]{
                        {"Kamal Perera Updated", "1990-01-01", "900101111V"},
                        {"Ranga Fernando", "1993-03-03", "930303333V"}
                }
        );

        MockMultipartFile upsertMultipart = new MockMultipartFile(
                "file",
                "bulk-upsert.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                upsertFile
        );

        String upsertResponse = mockMvc.perform(multipart("/api/customers/bulk/upsert")
                        .file(upsertMultipart))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode upsertNode = objectMapper.readTree(upsertResponse);
        assertThat(upsertNode.get("updated").asLong()).isEqualTo(1);
        assertThat(upsertNode.get("created").asLong()).isEqualTo(1);
    }

    private byte[] createWorkbook(String[] header, String[][] rows) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Customers");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < header.length; i++) {
                headerRow.createCell(i).setCellValue(header[i]);
            }

            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }

            workbook.write(output);
            return output.toByteArray();
        }
    }
}
