package com.bluemoon.fee;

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
import java.util.LinkedHashMap;
import java.util.Locale;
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
class FeeManagementFlowTests {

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
    void managesFeeTypesWithRoleBasedAccessAndValidation() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");
        String uniqueName = "Phí bảo trì test " + shortId();

        String createBody = json.writeValueAsString(Map.of(
                "name", uniqueName,
                "category", "BAT_BUOC",
                "unitPrice", 5500,
                "unit", "VND/m2/thang",
                "description", "Loại phí kiểm thử"
        ));

        // Chưa đăng nhập -> 401; MANAGER & ACCOUNTANT xem được nhưng không được tạo mới -> 403
        mvc.perform(get("/api/fee-types")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/fee-types").header("Authorization", manager)).andExpect(status().isOk());
        mvc.perform(get("/api/fee-types").header("Authorization", accountant)).andExpect(status().isOk());
        mvc.perform(post("/api/fee-types").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/fee-types").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isForbidden());

        // ADMIN tạo loại phí thành công -> 201
        String createdJson = mvc.perform(post("/api/fee-types").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(uniqueName))
                .andExpect(jsonPath("$.category").value("BAT_BUOC"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andReturn().getResponse().getContentAsString();
        long feeTypeId = json.readTree(createdJson).get("id").asLong();

        // Trùng tên (không phân biệt hoa thường), sai category, hoặc đơn giá âm -> 400
        mvc.perform(post("/api/fee-types").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/fee-types").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", "Phí sai nhóm " + shortId(),
                                "category", "KHONG_HOP_LE",
                                "unitPrice", 1000
                        ))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/fee-types").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", "Phí âm " + shortId(),
                                "category", "BAT_BUOC",
                                "unitPrice", -100
                        ))))
                .andExpect(status().isBadRequest());

        // ADMIN cập nhật đơn giá -> 200; MANAGER không được sửa/xóa -> 403
        String updateBody = json.writeValueAsString(Map.of(
                "name", uniqueName,
                "category", "BAT_BUOC",
                "unitPrice", 6500,
                "unit", "VND/m2/thang",
                "description", "Đã cập nhật"
        ));
        mvc.perform(put("/api/fee-types/" + feeTypeId).header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/fee-types/" + feeTypeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isOk());

        // ADMIN ngừng kích hoạt loại phí -> 204, is_active = FALSE trong DB
        mvc.perform(delete("/api/fee-types/" + feeTypeId).header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/fee-types/" + feeTypeId).header("Authorization", admin))
                .andExpect(status().isNoContent());

        entityManager.flush();
        Boolean isActive = jdbc.sql("SELECT is_active FROM fee_types WHERE id = ?")
                .param(feeTypeId).query(Boolean.class).single();
        assertThat(isActive).isFalse();

        long activeId = createFeeType(admin, "Phí khác " + shortId(), "BAT_BUOC", 6500);
        var filtered = mvc.perform(get("/api/fee-types").header("Authorization", accountant)
                        .param("category", "bat_buoc").param("activeOnly", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var activeMandatory = json.readTree(filtered).valueStream().toList();
        assertThat(activeMandatory).allMatch(row -> row.path("isActive").asBoolean()
                && "BAT_BUOC".equals(row.path("category").asText()));
        assertThat(activeMandatory).extracting(row -> row.path("id").asLong()).contains(activeId).doesNotContain(feeTypeId);
        var includingInactive = mvc.perform(get("/api/fee-types").header("Authorization", accountant)
                        .param("category", "BAT_BUOC").param("activeOnly", "false"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(includingInactive).valueStream().map(row -> row.path("id").asLong()).toList())
                .contains(feeTypeId, activeId);
        mvc.perform(get("/api/fee-types").header("Authorization", accountant).param("category", "INVALID"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/fee-types/" + activeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", uniqueName.toUpperCase(Locale.ROOT),
                                "category", "BAT_BUOC", "unitPrice", 6500))))
                .andExpect(status().isBadRequest());

        // Không cho phép tạo đợt thu mới từ loại phí đã ngừng sử dụng -> 400
        mvc.perform(post("/api/fee-campaigns").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "title", "Đợt thu lỗi",
                                "billingMonth", 2,
                                "billingYear", 2027,
                                "startDate", "2027-02-01",
                                "dueDate", "2027-02-15"
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void combinesCampaignYearMonthAndFeeTypeFilters() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");
        long mandatory = createFeeType(admin, "Phí bộ lọc " + shortId(), "BAT_BUOC", 100);
        long voluntary = createFeeType(admin, "Quỹ bộ lọc " + shortId(), "TU_NGUYEN", 0);
        long feb34 = createCampaign(accountant, mandatory, 2034, 2);
        long feb35 = createCampaign(accountant, mandatory, 2035, 2);
        long apr34 = createCampaign(accountant, mandatory, 2034, 4);
        long voluntaryFeb34 = createCampaign(accountant, voluntary, 2034, 2);
        createCampaign(accountant, voluntary, 2035, 4);
        long annual34 = createCampaign(accountant, voluntary, 2034, null);

        assertCampaigns(accountant, Map.of("year", "2034"), feb34, apr34, voluntaryFeb34, annual34);
        assertCampaigns(accountant, Map.of("month", "2"), feb34, feb35, voluntaryFeb34);
        assertCampaigns(accountant, Map.of("feeTypeId", Long.toString(mandatory)), feb34, feb35, apr34);
        assertCampaigns(accountant, Map.of("year", "2034", "month", "2"), feb34, voluntaryFeb34);
        assertCampaigns(accountant, Map.of("year", "2034", "feeTypeId", Long.toString(mandatory)), feb34, apr34);
        assertCampaigns(accountant, Map.of("month", "2", "feeTypeId", Long.toString(mandatory)), feb34, feb35);
        assertCampaigns(accountant, Map.of("year", "2034", "month", "2", "feeTypeId", Long.toString(mandatory)), feb34);
        assertCampaigns(accountant, Map.of("feeTypeId", Long.toString(Long.MAX_VALUE)));
        assertCampaigns(accountant, Map.of("year", "2035", "month", "4", "feeTypeId", Long.toString(mandatory)));

        for (var invalid : Map.of("year", "2019", "month", "13", "feeTypeId", "0").entrySet()) {
            for (String value : new String[]{invalid.getValue(), "invalid", ""}) {
                mvc.perform(get("/api/fee-campaigns").header("Authorization", accountant).param(invalid.getKey(), value))
                        .andExpect(status().isBadRequest());
            }
        }
        mvc.perform(get("/api/fee-campaigns").header("Authorization", accountant).param("month", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createsCampaignFreezesUnitPriceAndGeneratesMandatoryPaymentsIdempotently() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long feeTypeId = createFeeType(admin, "Phí dịch vụ test " + shortId(), "BAT_BUOC", 7000);
        long occupiedAptId = insertApartment("T9O-" + shortId(), new BigDecimal("85.50"), "OCCUPIED");
        long vacantAptId = insertApartment("T9V-" + shortId(), new BigDecimal("60.00"), "VACANT");

        long totalOccupied = jdbc.sql("SELECT COUNT(*) FROM apartments WHERE status = 'OCCUPIED'")
                .query(Long.class).single();

        // Chỉ ACCOUNTANT quản lý đợt thu: ADMIN / MANAGER -> 403
        for (String other : new String[]{admin, manager}) {
            mvc.perform(get("/api/fee-campaigns").header("Authorization", other)).andExpect(status().isForbidden());
            mvc.perform(post("/api/fee-campaigns").header("Authorization", other)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of(
                                    "feeTypeId", feeTypeId, "title", "Không được tạo",
                                    "billingMonth", 1, "billingYear", 2027, "startDate", "2027-01-01"))))
                    .andExpect(status().isForbidden());
        }

        // Tạo đợt thu -> tự động chốt unit_price = 7000 từ fee_types
        String campaignJson = mvc.perform(post("/api/fee-campaigns").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "title", "Phí dịch vụ test 01/2027",
                                "billingMonth", 1,
                                "billingYear", 2027,
                                "startDate", "2027-01-01",
                                "dueDate", "2027-01-15"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdByName").isString())
                .andReturn().getResponse().getContentAsString();
        long campaignId = json.readTree(campaignJson).get("id").asLong();
        assertThat(json.readTree(campaignJson).get("unitPrice").decimalValue())
                .isEqualByComparingTo("7000");

        // Đổi đơn giá ở fee_types lên 9000 không làm thay đổi unit_price đã đóng băng của đợt thu cũ
        mvc.perform(put("/api/fee-types/" + feeTypeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", "Phí dịch vụ test cập nhật " + shortId(),
                                "category", "BAT_BUOC",
                                "unitPrice", 9000,
                                "unit", "VND/m2/thang"
                        ))))
                .andExpect(status().isOk());

        entityManager.flush();
        BigDecimal frozenPrice = jdbc.sql("SELECT unit_price FROM fee_campaigns WHERE id = ?")
                .param(campaignId).query(BigDecimal.class).single();
        assertThat(frozenPrice).isEqualByComparingTo("7000");
        mvc.perform(put("/api/fee-types/" + feeTypeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "name", "Quỹ đổi nhóm " + shortId(), "category", "TU_NGUYEN", "unitPrice", 0))))
                .andExpect(status().isConflict());
        long otherType = createFeeType(admin, "Phí thay thế " + shortId(), "BAT_BUOC", 500);
        mvc.perform(put("/api/fee-campaigns/" + campaignId).header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "feeTypeId", otherType, "title", "Đổi loại phí", "billingYear", 2027,
                                "billingMonth", 1, "startDate", "2027-01-01"))))
                .andExpect(status().isBadRequest());

        // Sinh công nợ lần 1 -> sinh cho đúng tổng số căn OCCUPIED
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedCount").value(totalOccupied))
                .andExpect(jsonPath("$.skippedCount").value(0));

        entityManager.flush();

        // Kiểm tra căn hộ OCCUPIED: 85.50 m2 * 7000 = 598,500.00
        BigDecimal amountDue = jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(occupiedAptId, campaignId).query(BigDecimal.class).single();
        String statusInDb = jdbc.sql("SELECT status FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(occupiedAptId, campaignId).query(String.class).single();
        assertThat(amountDue).isEqualByComparingTo("598500");
        assertThat(statusInDb).isEqualTo("CHUA_NOP");

        // Căn hộ VACANT không bị sinh công nợ
        Long vacantPaymentCount = jdbc.sql("SELECT COUNT(*) FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(vacantAptId, campaignId).query(Long.class).single();
        assertThat(vacantPaymentCount).isZero();

        // Bấm sinh công nợ lần 2 -> chống trùng (generatedCount = 0, skippedCount = totalOccupied)
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(totalOccupied));

        // Đã phát sinh công nợ -> không cho phép xóa đợt thu (400)
        mvc.perform(delete("/api/fee-campaigns/" + campaignId).header("Authorization", accountant))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generatesParkingPaymentsBasedOnActiveVehiclesOnly() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");

        long carFeeTypeId = createFeeType(admin, "Phí gửi xe ô tô test " + shortId(), "GUI_XE", 1200000, "O_TO");
        long aptWithCars = insertApartment("T9C-" + shortId(), new BigDecimal("100.00"), "OCCUPIED");
        long aptWithoutCars = insertApartment("T9N-" + shortId(), new BigDecimal("70.00"), "OCCUPIED");

        // 2 ô tô ACTIVE (được tính), 1 ô tô INACTIVE (bỏ qua), 1 xe máy ACTIVE (bỏ qua)
        insertVehicle(aptWithCars, "30A-" + shortId(), "O_TO", "ACTIVE");
        insertVehicle(aptWithCars, "30B-" + shortId(), "O_TO", "ACTIVE");
        insertVehicle(aptWithCars, "30C-" + shortId(), "O_TO", "INACTIVE");
        insertVehicle(aptWithCars, "29M-" + shortId(), "XE_MAY", "ACTIVE");

        String campaignJson = mvc.perform(post("/api/fee-campaigns").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "feeTypeId", carFeeTypeId,
                                "title", "Phí gửi ô tô test 01/2027",
                                "billingMonth", 1,
                                "billingYear", 2027,
                                "startDate", "2027-01-01",
                                "dueDate", "2027-01-15"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long campaignId = json.readTree(campaignJson).get("id").asLong();
        mvc.perform(put("/api/fee-types/" + carFeeTypeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "name", "Phí gửi xe test " + shortId(), "category", "GUI_XE",
                                "parkingVehicleType", "XE_MAY", "unitPrice", 1200000))))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        entityManager.flush();

        // Căn hộ có 2 ô tô ACTIVE -> 2 * 1,200,000 = 2,400,000 và note = "2 ô tô"
        BigDecimal carFeeDue = jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptWithCars, campaignId).query(BigDecimal.class).single();
        String carNote = jdbc.sql("SELECT note FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptWithCars, campaignId).query(String.class).single();
        assertThat(carFeeDue).isEqualByComparingTo("2400000");
        assertThat(carNote).isEqualTo("2 ô tô");

        // Căn hộ không có ô tô -> không sinh bản ghi công nợ
        Long noCarCount = jdbc.sql("SELECT COUNT(*) FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptWithoutCars, campaignId).query(Long.class).single();
        assertThat(noCarCount).isZero();
        insertVehicle(aptWithoutCars, "30D-" + shortId(), "O_TO", "ACTIVE");
        jdbc.sql("UPDATE vehicles SET status = 'INACTIVE' WHERE apartment_id = ?")
                .param(aptWithCars).update();
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.generatedCount").value(1));
        entityManager.flush();
        assertThat(jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptWithCars, campaignId).query(BigDecimal.class).single()).isEqualByComparingTo("2400000");
        assertThat(jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptWithoutCars, campaignId).query(BigDecimal.class).single()).isEqualByComparingTo("1200000");
    }

    @Test
    void rejectsUnitPricesAndComputedDebtsOutsideDatabasePrecision() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");
        for (String amount : new String[]{"1.001", "10000000000.00"}) {
            mvc.perform(post("/api/fee-types").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                    "name", "Đơn giá sai " + shortId(), "category", "BAT_BUOC",
                                    "unitPrice", new BigDecimal(amount)))))
                    .andExpect(status().isBadRequest());
        }
        long type = createFeeType(admin, "Đơn giá tối đa " + shortId(), "BAT_BUOC", new BigDecimal("9999999999.99"));
        insertApartment("OVERFLOW-" + shortId(), new BigDecimal("2.00"), "OCCUPIED");
        long campaign = createCampaign(accountant, type, 2034, 2);
        mvc.perform(post("/api/fee-campaigns/" + campaign + "/generate-payments").header("Authorization", accountant))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM payments WHERE campaign_id = ?").param(campaign)
                .query(Long.class).single()).isZero();
    }

    @Test
    void rejectsInvalidDatesVoluntaryGenerationAndOnlyAccountantDeletes() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long voluntaryFeeTypeId = createFeeType(admin, "Quỹ tự nguyện test " + shortId(), "TU_NGUYEN", 0);

        // Hạn nộp nhỏ hơn ngày bắt đầu -> 400
        mvc.perform(post("/api/fee-campaigns").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "feeTypeId", voluntaryFeeTypeId,
                                "title", "Đợt thu sai ngày",
                                "billingYear", 2027,
                                "startDate", "2027-05-10",
                                "dueDate", "2027-05-01"
                        ))))
                .andExpect(status().isBadRequest());

        // Tạo đợt thu tự nguyện hợp lệ -> 201
        String campaignJson = mvc.perform(post("/api/fee-campaigns").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "feeTypeId", voluntaryFeeTypeId,
                                "title", "Quỹ khuyến học test 2027",
                                "billingYear", 2027,
                                "startDate", "2027-05-01",
                                "dueDate", "2027-05-30"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long campaignId = json.readTree(campaignJson).get("id").asLong();

        // Quỹ tự nguyện không được gọi sinh công nợ bắt buộc -> 400
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isBadRequest());

        // ADMIN / MANAGER không được xóa đợt thu -> 403; ACCOUNTANT xóa đợt thu chưa có công nợ -> 204
        mvc.perform(delete("/api/fee-campaigns/" + campaignId).header("Authorization", admin))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/fee-campaigns/" + campaignId).header("Authorization", manager))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/fee-campaigns/" + campaignId).header("Authorization", accountant))
                .andExpect(status().isNoContent());

        entityManager.flush();
        Long remaining = jdbc.sql("SELECT COUNT(*) FROM fee_campaigns WHERE id = ?")
                .param(campaignId).query(Long.class).single();
        assertThat(remaining).isZero();
    }

    private long createCampaign(String token, long feeType, int year, Integer month) throws Exception {
        var body = new LinkedHashMap<String, Object>();
        body.put("feeTypeId", feeType);
        body.put("title", "Đợt test " + shortId());
        body.put("billingYear", year);
        body.put("startDate", year + "-01-01");
        if (month != null) body.put("billingMonth", month);
        var response = mvc.perform(post("/api/fee-campaigns").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("id").asLong();
    }

    private void assertCampaigns(String token, Map<String, String> filters, Long... expectedIds) throws Exception {
        var request = get("/api/fee-campaigns").header("Authorization", token);
        filters.forEach(request::param);
        var response = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(response).valueStream().map(row -> row.path("id").asLong()).toList())
                .as("GET /api/fee-campaigns %s", filters).containsExactlyInAnyOrder(expectedIds);
    }

    private long createFeeType(String bearerToken, String name, String category, Number unitPrice) throws Exception {
        return createFeeType(bearerToken, name, category, unitPrice, null);
    }

    private long createFeeType(String bearerToken, String name, String category, Number unitPrice, String vehicleType)
            throws Exception {
        var body = new LinkedHashMap<String, Object>();
        body.put("name", name);
        body.put("category", category);
        body.put("unitPrice", unitPrice);
        body.put("unit", "TU_NGUYEN".equals(category) ? "Tự nguyện" : "VND");
        if (vehicleType != null) body.put("parkingVehicleType", vehicleType);
        String response = mvc.perform(post("/api/fee-types").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long insertApartment(String code, BigDecimal areaM2, String status) {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (?, 9, ?, 'RESIDENTIAL', ?, 'Chủ hộ kiểm thử', '0909000999')
                """)
                .params(code, areaM2, status).update();
        return jdbc.sql("SELECT id FROM apartments WHERE apartment_code = ?")
                .param(code).query(Long.class).single();
    }

    private void insertVehicle(long apartmentId, String plate, String type, String status) {
        jdbc.sql("""
                INSERT INTO vehicles (apartment_id, license_plate, vehicle_type, owner_name, status)
                VALUES (?, ?, ?, 'Chủ xe kiểm thử', ?)
                """)
                .params(apartmentId, plate, type, status).update();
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
