package com.bluemoon.utility;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class UtilityBillFlowTests {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder encoder;
    @Autowired private EntityManager entityManager;

    @BeforeEach
    void verifyLocalDatabase() {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BLUEMOON_FLOW_TEST_DB"));
    }

    @Test
    void managesUtilityBillsPaymentAndBatchImport() throws Exception {
        String manager = token("manager1");
        String accountant = token("ketoan1");
        long aptId = insertApartment("U5-" + shortId());

        // Chưa đăng nhập -> 401
        mvc.perform(get("/api/utility-bills")).andExpect(status().isUnauthorized());
        // ADMIN và MANAGER không quản lý hóa đơn tiện ích -> 403
        mvc.perform(get("/api/utility-bills").header("Authorization", token("admin"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/utility-bills").header("Authorization", manager)).andExpect(status().isForbidden());

        // Tạo hóa đơn điện -> 201
        String createdJson = mvc.perform(post("/api/utility-bills").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "utilityType", "DIEN",
                                "billingMonth", 2,
                                "billingYear", 2027,
                                "amount", 750000
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CHUA_NOP"))
                .andExpect(jsonPath("$.paymentDate").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long billId = json.readTree(createdJson).get("id").asLong();

        // Trùng (căn hộ, loại tiện ích, tháng, năm) -> 409
        mvc.perform(post("/api/utility-bills").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "utilityType", "DIEN",
                                "billingMonth", 2,
                                "billingYear", 2027,
                                "amount", 800000
                        ))))
                .andExpect(status().isConflict());

        // Lọc theo apartmentId & utilityType
        mvc.perform(get("/api/utility-bills").header("Authorization", accountant)
                        .param("apartmentId", String.valueOf(aptId))
                        .param("utilityType", "DIEN")
                        .param("month", "2")
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(billId));

        // Nhập batch (Nước + Internet cùng kỳ) -> 201
        mvc.perform(post("/api/utility-bills/batch").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(List.of(
                                Map.of("apartmentId", aptId, "utilityType", "NUOC", "billingMonth", 2, "billingYear", 2027, "amount", 150000),
                                Map.of("apartmentId", aptId, "utilityType", "INTERNET", "billingMonth", 2, "billingYear", 2027, "amount", 250000)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(put("/api/utility-bills/" + billId).header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId, "utilityType", "NUOC", "billingMonth", 2,
                                "billingYear", 2027, "amount", 800000))))
                .andExpect(status().isConflict());

        // Xác nhận thanh toán PUT /api/utility-bills/{id}/pay -> DA_NOP
        mvc.perform(put("/api/utility-bills/" + billId + "/pay").header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DA_NOP"))
                .andExpect(jsonPath("$.paymentDate").isNotEmpty());

        // Thanh toán lại hóa đơn đã nộp -> 400
        mvc.perform(put("/api/utility-bills/" + billId + "/pay").header("Authorization", accountant))
                .andExpect(status().isBadRequest());

        // Chặn sửa hoặc xóa hóa đơn đã nộp -> 400
        mvc.perform(put("/api/utility-bills/" + billId).header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "utilityType", "DIEN",
                                "billingMonth", 2,
                                "billingYear", 2027,
                                "amount", 900000
                        ))))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/utility-bills/" + billId).header("Authorization", accountant))
                .andExpect(status().isBadRequest());

        // Tạo 1 hóa đơn chưa nộp khác để kiểm tra xóa: MANAGER -> 403, ACCOUNTANT -> 204
        String unpaidJson = mvc.perform(post("/api/utility-bills").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "utilityType", "NUOC",
                                "billingMonth", 3,
                                "billingYear", 2027,
                                "amount", 140000
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long unpaidId = json.readTree(unpaidJson).get("id").asLong();

        mvc.perform(delete("/api/utility-bills/" + unpaidId).header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/utility-bills/" + unpaidId).header("Authorization", accountant))
                .andExpect(status().isNoContent());
        entityManager.flush();
        assertThat(jdbc.sql("SELECT amount FROM utility_bills WHERE id = ? AND status = 'DA_NOP' AND utility_type = 'DIEN'")
                .param(billId).query(BigDecimal.class).single()).isEqualByComparingTo("750000");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM utility_bills WHERE apartment_id = ?")
                .param(aptId).query(Long.class).single()).isEqualTo(3);
    }

    @Test
    void rejectsEntireBatchesWithNullInvalidOrDuplicateRows() throws Exception {
        String accountant = token("ketoan1");
        long apartment = insertApartment("BATCH-" + shortId());
        var existing = bill(apartment, "DIEN", 6, 200000);
        mvc.perform(post("/api/utility-bills").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(existing)))
                .andExpect(status().isCreated());
        var first = bill(apartment, "NUOC", 6, 150000);

        assertRejectedBatch(accountant, apartment, Arrays.asList(first, null), 400);
        assertRejectedBatch(accountant, apartment, List.of(first, bill(apartment, "INTERNET", 13, 100000)), 400);
        assertRejectedBatch(accountant, apartment,
                List.of(first, bill(apartment, "INTERNET", 6, new BigDecimal("10.001"))), 400);
        assertRejectedBatch(accountant, apartment,
                List.of(first, bill(apartment, "INTERNET", 6, new BigDecimal("10000000000.00"))), 400);
        assertRejectedBatch(accountant, apartment, List.of(first, bill(Long.MAX_VALUE, "INTERNET", 6, 100000)), 404);
        assertRejectedBatch(accountant, apartment, List.of(first, bill(apartment, "nuoc", 6, 180000)), 409);
        assertRejectedBatch(accountant, apartment, List.of(first, existing), 409);
    }

    private Map<String, Object> bill(long apartment, String type, int month, Number amount) {
        return Map.of("apartmentId", apartment, "utilityType", type, "billingMonth", month,
                "billingYear", 2027, "amount", amount);
    }

    private void assertRejectedBatch(String token, long apartment, List<?> batch, int expected) throws Exception {
        mvc.perform(post("/api/utility-bills/batch").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(batch)))
                .andExpect(status().is(expected));
        entityManager.flush();
        assertThat(jdbc.sql("SELECT utility_type FROM utility_bills WHERE apartment_id = ?")
                .param(apartment).query(String.class).list()).containsExactly("DIEN");
        assertThat(jdbc.sql("SELECT amount FROM utility_bills WHERE apartment_id = ?")
                .param(apartment).query(BigDecimal.class).single()).isEqualByComparingTo("200000");
    }

    private long insertApartment(String code) {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (?, 12, 75.00, 'RESIDENTIAL', 'OCCUPIED', 'Chủ hộ tiện ích', '0909333444')
                """)
                .param(code).update();
        return jdbc.sql("SELECT id FROM apartments WHERE apartment_code = ?")
                .param(code).query(Long.class).single();
    }

    private String token(String username) throws Exception {
        String password = UUID.randomUUID().toString();
        jdbc.sql("UPDATE users SET password_hash = ?, is_active = TRUE WHERE username = ?")
                .params(encoder.encode(password), username).update();
        entityManager.flush();
        entityManager.clear();

        var response = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsString()).get("token").asText();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 6);
    }
}
