package com.bluemoon.statistic;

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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class StatisticFlowTests {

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
    void returnsDashboardDebtsContributionsUtilitiesAndApartmentSummary() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");

        long aptOccupied = insertApartment("S6A-" + shortId(), new BigDecimal("80.00"), "OCCUPIED");
        long aptSecond = insertApartment("S6B-" + shortId(), new BigDecimal("50.00"), "OCCUPIED");

        long mandatoryType = createFeeType(admin, "Phí thống kê " + shortId(), "BAT_BUOC", 5000);
        long voluntaryType = createFeeType(admin, "Quỹ thống kê " + shortId(), "TU_NGUYEN", 0);

        long mandatoryCampaign = createCampaign(admin, mandatoryType, "Phí DV 06/2027", 6, 2027);
        long voluntaryCampaign = createCampaign(admin, voluntaryType, "Quỹ ủng hộ 2027", null, 2027);

        mvc.perform(post("/api/fee-campaigns/" + mandatoryCampaign + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        // Căn 1 đóng đủ 400,000; Căn 2 đóng 100,000 (còn thiếu 150,000)
        pay(accountant, aptOccupied, mandatoryCampaign, 400000);
        pay(accountant, aptSecond, mandatoryCampaign, 100000);
        // Căn 1 ủng hộ quỹ tự nguyện 250,000
        pay(accountant, aptOccupied, voluntaryCampaign, 250000);

        // Thêm hóa đơn tiện ích cho căn 2
        mvc.perform(post("/api/utility-bills").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptSecond,
                                "utilityType", "DIEN",
                                "billingMonth", 6,
                                "billingYear", 2027,
                                "amount", 900000
                        ))))
                .andExpect(status().isCreated());

        // Chưa đăng nhập -> 401
        mvc.perform(get("/api/statistics/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/statistics/debts")).andExpect(status().isUnauthorized());

        // Dashboard (mặc định & lọc kỳ 06/2027)
        mvc.perform(get("/api/statistics/dashboard").header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApartments").isNumber())
                .andExpect(jsonPath("$.occupiedApartments").isNumber())
                .andExpect(jsonPath("$.vacantApartments").isNumber())
                .andExpect(jsonPath("$.activeResidents").isNumber());

        mvc.perform(get("/api/statistics/dashboard").header("Authorization", accountant)
                        .param("month", "6")
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billingMonth").value(6))
                .andExpect(jsonPath("$.billingYear").value(2027))
                .andExpect(jsonPath("$.utilityTotalAmount").value(900000));

        // Thống kê công nợ bắt buộc cho đợt thu (loại trừ quỹ tự nguyện)
        String debtJson = mvc.perform(get("/api/statistics/debts").header("Authorization", accountant)
                        .param("campaignId", String.valueOf(mandatoryCampaign)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedItems.length()").isNumber())
                .andExpect(jsonPath("$.debtItems.length()").isNumber())
                .andReturn().getResponse().getContentAsString();
        var debtNode = json.readTree(debtJson);
        boolean foundSecondDebt = false;
        for (var item : debtNode.get("debtItems")) {
            if (item.get("apartmentId").asLong() == aptSecond) {
                foundSecondDebt = true;
                assertThat(item.get("amountRemaining").decimalValue()).isEqualByComparingTo("150000");
            }
        }
        assertThat(foundSecondDebt).isTrue();

        // Thống kê quỹ tự nguyện (chi tiết từng hộ + danh sách tổng)
        mvc.perform(get("/api/statistics/contributions/" + voluntaryCampaign)
                        .header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participatingApartments").value(1))
                .andExpect(jsonPath("$.totalCollected").value(250000))
                .andExpect(jsonPath("$.details[0].apartmentId").value(aptOccupied));

        mvc.perform(get("/api/statistics/contributions").header("Authorization", accountant)
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.campaignId == " + voluntaryCampaign + ")]").exists());

        // Thống kê tiện ích kỳ 06/2027
        mvc.perform(get("/api/statistics/utilities").header("Authorization", accountant)
                        .param("month", "6")
                        .param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBills").value(1))
                .andExpect(jsonPath("$.unpaidAmount").value(900000))
                .andExpect(jsonPath("$.byType.length()").value(3));

        // Tra cứu tổng hợp theo căn hộ 2
        mvc.perform(get("/api/statistics/apartments/" + aptSecond)
                        .header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartmentId").value(aptSecond))
                .andExpect(jsonPath("$.totalFeeDebt").value(150000))
                .andExpect(jsonPath("$.totalUtilityDebt").value(900000));
    }

    private void pay(String token, long apartmentId, long campaignId, long amount) throws Exception {
        mvc.perform(post("/api/payments/pay").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", amount,
                                "payerName", "Người nộp thống kê"
                        ))))
                .andExpect(status().isOk());
    }

    private long createFeeType(String bearerToken, String name, String category, long unitPrice) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "name", name,
                "category", category,
                "unitPrice", unitPrice,
                "unit", "TU_NGUYEN".equals(category) ? "Tự nguyện" : "VND/m2/thang"
        ));
        String response = mvc.perform(post("/api/fee-types").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long createCampaign(String bearerToken, long feeTypeId, String title, Integer month, int year) throws Exception {
        var payload = new java.util.LinkedHashMap<String, Object>();
        payload.put("feeTypeId", feeTypeId);
        payload.put("title", title);
        if (month != null) {
            payload.put("billingMonth", month);
        }
        payload.put("billingYear", year);
        payload.put("startDate", year + "-01-01");
        payload.put("dueDate", year + "-01-20");

        String response = mvc.perform(post("/api/fee-campaigns").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long insertApartment(String code, BigDecimal areaM2, String status) {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (?, 14, ?, 'RESIDENTIAL', ?, 'Chủ hộ thống kê', '0909555666')
                """)
                .params(code, areaM2, status).update();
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
