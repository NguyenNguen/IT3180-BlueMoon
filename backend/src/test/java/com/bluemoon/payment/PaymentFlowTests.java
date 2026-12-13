package com.bluemoon.payment;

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
class PaymentFlowTests {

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
    void recordsPartialThenFullMandatoryPaymentAndAppendsTransactionNotes() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");

        long feeTypeId = createFeeType(admin, "Phí quản lý test " + shortId(), "BAT_BUOC", 6000);
        long apartmentId = insertApartment("T4M-" + shortId(), new BigDecimal("90.00"));
        long campaignId = createCampaign(accountant, feeTypeId, "Phí quản lý test 03/2027", 3, 2027);

        // Chưa đăng nhập không được truy cập API thu phí -> 401
        mvc.perform(get("/api/payments")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payments/pay").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        // Chỉ ACCOUNTANT được thu tiền: ADMIN và MANAGER -> 403
        String manager = token("manager1");
        for (String other : new String[]{admin, manager}) {
            mvc.perform(get("/api/payments").header("Authorization", other)).andExpect(status().isForbidden());
            mvc.perform(post("/api/payments/pay").header("Authorization", other)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }

        // Sinh công nợ: 90.00 m2 * 6000 = 540,000
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        // Đợt 1: Nộp một phần 300,000 -> NOP_MOT_PHAN
        String firstPayJson = mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 300000,
                                "payerName", "Trần Văn A",
                                "note", "Chuyển khoản đợt 1"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOP_MOT_PHAN"))
                .andExpect(jsonPath("$.payerName").value("Trần Văn A"))
                .andExpect(jsonPath("$.collectedByName").isString())
                .andReturn().getResponse().getContentAsString();
        var firstNode = json.readTree(firstPayJson);
        assertThat(firstNode.get("amountDue").decimalValue()).isEqualByComparingTo("540000");
        assertThat(firstNode.get("amountPaid").decimalValue()).isEqualByComparingTo("300000");
        assertThat(firstNode.get("note").asText()).contains("Trần Văn A", "Chuyển khoản đợt 1");

        // Nộp vượt quá số còn thiếu (còn thiếu 240,000 nhưng nộp 250,000) -> 400
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 250000,
                                "payerName", "Nguyễn Thị B",
                                "note", "Nộp dư"
                        ))))
                .andExpect(status().isBadRequest());

        // Đợt 2: Nộp nốt 240,000 -> chuyển sang DA_NOP và nối lịch sử vào cột note
        String secondPayJson = mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 240000,
                                "payerName", "Nguyễn Thị B",
                                "note", "Tiền mặt đợt 2"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DA_NOP"))
                .andExpect(jsonPath("$.payerName").value("Nguyễn Thị B"))
                .andReturn().getResponse().getContentAsString();
        var secondNode = json.readTree(secondPayJson);
        long paymentId = secondNode.get("id").asLong();
        assertThat(secondNode.get("amountPaid").decimalValue()).isEqualByComparingTo("540000");
        assertThat(secondNode.get("note").asText())
                .contains("Trần Văn A", "Chuyển khoản đợt 1", "; ", "Nguyễn Thị B", "Tiền mặt đợt 2");

        // Đã hoàn thành -> không cho nộp thêm (400)
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 10000,
                                "payerName", "Nguyễn Thị B",
                                "note", "Nộp thừa"
                        ))))
                .andExpect(status().isBadRequest());

        // Đối chiếu trạng thái lưu thực tế trong bảng payments
        entityManager.flush();
        Long ketoanId = jdbc.sql("SELECT id FROM users WHERE username = 'ketoan1'").query(Long.class).single();
        assertThat(jdbc.sql("SELECT status FROM payments WHERE id = ?").param(paymentId).query(String.class).single())
                .isEqualTo("DA_NOP");
        assertThat(jdbc.sql("SELECT amount_paid FROM payments WHERE id = ?").param(paymentId).query(BigDecimal.class).single())
                .isEqualByComparingTo("540000");
        assertThat(jdbc.sql("SELECT collected_by FROM payments WHERE id = ?").param(paymentId).query(Long.class).single())
                .isEqualTo(ketoanId);
    }

    @Test
    void recordsAndAccumulatesVoluntaryContributions() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");

        long feeTypeId = createFeeType(admin, "Quỹ vì người nghèo test " + shortId(), "TU_NGUYEN", 0);
        long apartmentId = insertApartment("T4V-" + shortId(), new BigDecimal("75.00"));
        long campaignId = createCampaign(accountant, feeTypeId, "Ủng hộ đồng bào test 2027", null, 2027);

        // Đóng góp lần 1 (chưa có bản ghi -> tự tạo mới với amountDue = 0, status = DA_NOP)
        String firstJson = mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 200000,
                                "payerName", "Lê Thị C",
                                "note", "Ủng hộ lần 1"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DA_NOP"))
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(firstJson).get("amountDue").decimalValue()).isEqualByComparingTo("0");
        assertThat(json.readTree(firstJson).get("amountPaid").decimalValue()).isEqualByComparingTo("200000");

        // Đóng góp lần 2 cho cùng căn hộ & đợt thu -> cộng dồn lên 350,000, giữ nguyên 1 dòng duy nhất
        String secondJson = mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 150000,
                                "payerName", "Lê Thị C",
                                "note", "Ủng hộ thêm"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DA_NOP"))
                .andReturn().getResponse().getContentAsString();
        var secondNode = json.readTree(secondJson);
        assertThat(secondNode.get("amountPaid").decimalValue()).isEqualByComparingTo("350000");
        assertThat(secondNode.get("note").asText()).contains("Ủng hộ lần 1", "; ", "Ủng hộ thêm");

        entityManager.flush();
        Long rowCount = jdbc.sql("SELECT COUNT(*) FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(apartmentId, campaignId).query(Long.class).single();
        assertThat(rowCount).isEqualTo(1);
    }

    @Test
    void rejectsContributionOverflowWithoutChangingTheExistingBalance() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");
        long feeTypeId = createFeeType(admin, "Quỹ giới hạn " + shortId(), "TU_NGUYEN", 0);
        long apartmentId = insertApartment("T4L-" + shortId(), new BigDecimal("75.00"));
        long campaignId = createCampaign(accountant, feeTypeId, "Quỹ giới hạn", null, 2027);
        var first = mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId, "campaignId", campaignId, "payerName", "Người nộp đầu",
                                "amountPaid", new BigDecimal("9999999999.99")))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long paymentId = json.readTree(first).path("id").asLong();
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId, "campaignId", campaignId, "payerName", "Lượt bị từ chối",
                                "amountPaid", new BigDecimal("0.01")))))
                .andExpect(status().isBadRequest());
        var stored = mvc.perform(get("/api/payments/" + paymentId).header("Authorization", accountant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.payerName").value("Người nộp đầu"))
                .andExpect(jsonPath("$.status").value("DA_NOP")).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(stored).path("amountPaid").decimalValue()).isEqualByComparingTo("9999999999.99");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(apartmentId, campaignId).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void rejectsMissingDebtInvalidInputAndSupportsFiltering() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");

        long feeTypeId = createFeeType(admin, "Phí lọc test " + shortId(), "BAT_BUOC", 5000);
        long apartmentId = insertApartment("T4F-" + shortId(), new BigDecimal("80.00"));
        long campaignId = createCampaign(accountant, feeTypeId, "Đợt thu kiểm thử lọc", 4, 2027);

        // Chưa chạy generate-payments -> thu phí bắt buộc phải báo 404
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 100000,
                                "payerName", "Người nộp test",
                                "note", ""
                        ))))
                .andExpect(status().isNotFound());

        // Dữ liệu đầu vào sai (amountPaid = 0, payerName rỗng) -> 400
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId,
                                "campaignId", campaignId,
                                "amountPaid", 0,
                                "payerName", "   "
                        ))))
                .andExpect(status().isBadRequest());

        // Sinh công nợ và kiểm tra API lọc theo campaignId + status và theo apartmentId
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        mvc.perform(get("/api/payments")
                        .header("Authorization", accountant)
                        .param("campaignId", String.valueOf(campaignId))
                        .param("status", "CHUA_NOP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("CHUA_NOP"));

        String byApartment = mvc.perform(get("/api/payments")
                        .header("Authorization", accountant)
                        .param("apartmentId", String.valueOf(apartmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].campaignId").value(campaignId))
                .andReturn().getResponse().getContentAsString();
        long paymentId = json.readTree(byApartment).get(0).get("id").asLong();

        mvc.perform(get("/api/payments/" + paymentId).header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartmentId").value(apartmentId));

        long otherCampaign = createCampaign(accountant, feeTypeId, "Đợt khác của cùng căn", 5, 2027);
        mvc.perform(post("/api/fee-campaigns/" + otherCampaign + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());
        mvc.perform(post("/api/payments/pay").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId, "campaignId", campaignId, "payerName", "Người nộp test",
                                "amountPaid", 100000))))
                .andExpect(status().isOk());
        var byStatus = mvc.perform(get("/api/payments").header("Authorization", accountant)
                        .param("status", "nop_mot_phan"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var partials = json.readTree(byStatus).valueStream().toList();
        assertThat(partials).allMatch(row -> "NOP_MOT_PHAN".equals(row.path("status").asText()));
        assertThat(partials).extracting(row -> row.path("id").asLong()).contains(paymentId);

        mvc.perform(get("/api/payments").header("Authorization", accountant)
                        .param("campaignId", Long.toString(campaignId)).param("apartmentId", Long.toString(apartmentId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(paymentId));
        mvc.perform(get("/api/payments").header("Authorization", accountant)
                        .param("campaignId", Long.toString(campaignId)).param("apartmentId", Long.toString(apartmentId))
                        .param("status", "CHUA_NOP"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/payments").header("Authorization", accountant).param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/payments").header("Authorization", accountant).param("campaignId", "0"))
                .andExpect(status().isBadRequest());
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
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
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

    private long insertApartment(String code, BigDecimal areaM2) {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (?, 8, ?, 'RESIDENTIAL', 'OCCUPIED', 'Chủ hộ kiểm thử', '0909000888')
                """)
                .params(code, areaM2).update();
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
