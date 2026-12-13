package com.bluemoon.vehicle;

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
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class VehicleFlowTests {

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
    void enforcesVehicleRbacAndValidationRules() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long occupiedAptId = insertApartment("V5O-" + shortId(), "OCCUPIED");
        long vacantAptId = insertApartment("V5V-" + shortId(), "VACANT");
        String plate = "29V5-" + shortId().toUpperCase();

        // Chưa đăng nhập -> 401
        mvc.perform(get("/api/vehicles")).andExpect(status().isUnauthorized());

        // ADMIN không được xem xe; ACCOUNTANT chỉ xem -> 403 / 200
        mvc.perform(get("/api/vehicles").header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/vehicles").header("Authorization", accountant)).andExpect(status().isOk());
        mvc.perform(post("/api/vehicles").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/vehicles").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isForbidden());

        // Chặn đăng ký xe cho căn hộ đang trống -> 400
        mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", vacantAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isBadRequest());

        // Chặn ngày đăng ký tương lai -> 400
        mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY",
                                "registeredDate", LocalDate.now().plusDays(2).toString()
                        ))))
                .andExpect(status().isBadRequest());

        // MANAGER thêm xe -> 201
        String createdJson = mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate.toLowerCase(),
                                "vehicleType", "XE_MAY",
                                "ownerName", "Chủ xe A"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.licensePlate").value(plate))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();
        long vehicleId = json.readTree(createdJson).get("id").asLong();

        // Trùng biển số -> 409
        mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "O_TO"
                        ))))
                .andExpect(status().isConflict());

        // MANAGER sửa thông tin xe -> 200
        mvc.perform(put("/api/vehicles/" + vehicleId).header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "O_TO",
                                "ownerName", "Chủ xe B"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleType").value("O_TO"))
                .andExpect(jsonPath("$.ownerName").value("Chủ xe B"));

        mvc.perform(put("/api/vehicles/" + vehicleId).header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", vacantAptId, "licensePlate", plate, "vehicleType", "O_TO"))))
                .andExpect(status().isBadRequest());

        // ACCOUNTANT chỉ xem được xe, không được sửa / hủy / xóa -> 200 / 403
        mvc.perform(get("/api/vehicles/" + vehicleId).header("Authorization", accountant))
                .andExpect(status().isOk());
        mvc.perform(put("/api/vehicles/" + vehicleId).header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId, "licensePlate", plate, "vehicleType", "O_TO",
                                "status", "INACTIVE"))))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/vehicles/" + vehicleId + "/deactivate").header("Authorization", accountant))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/vehicles/" + vehicleId).header("Authorization", accountant))
                .andExpect(status().isForbidden());
        entityManager.flush();
        assertThat(jdbc.sql("SELECT status FROM vehicles WHERE id = ?").param(vehicleId).query(String.class).single())
                .isEqualTo("ACTIVE");

        // MANAGER hủy gửi xe -> 200 ACTIVE -> INACTIVE
        mvc.perform(patch("/api/vehicles/" + vehicleId + "/deactivate").header("Authorization", manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(patch("/api/vehicles/" + vehicleId + "/deactivate").header("Authorization", manager))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/vehicles/" + vehicleId).header("Authorization", admin))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/vehicles/" + vehicleId).header("Authorization", manager))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/vehicles/" + vehicleId).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        entityManager.flush();
        assertThat(jdbc.sql("SELECT apartment_id, vehicle_type, status FROM vehicles WHERE license_plate = ?")
                .param(plate).query().listOfRows()).containsExactly(Map.of(
                        "apartment_id", occupiedAptId, "vehicle_type", "O_TO", "status", "INACTIVE"));
    }

    @Test
    void integratesRegisteredVehiclesWithMonthlyParkingFeeGeneration() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long aptId = insertApartment("V5P-" + shortId(), "OCCUPIED");
        long motoFeeTypeId = createFeeType(admin, "Gửi tháng Flow5 " + shortId(), "XE_MAY", 70000);

        String plate1 = "29M1-" + shortId().toUpperCase();
        String plate2 = "29M2-" + shortId().toUpperCase();

        String v1Json = mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "licensePlate", plate1,
                                "vehicleType", "XE_MAY",
                                "registeredDate", "2025-11-05"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long v1Id = json.readTree(v1Json).get("id").asLong();

        mvc.perform(post("/api/vehicles").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "licensePlate", plate2,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isCreated());

        // Đợt 1: 2 xe máy ACTIVE -> 140,000
        long campaign1 = createCampaign(accountant, motoFeeTypeId, "Gửi xe máy T10/2025", 10, 2025, "2025-12-01");
        mvc.perform(post("/api/fee-campaigns/" + campaign1 + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        entityManager.flush();
        BigDecimal due1 = jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptId, campaign1).query(BigDecimal.class).single();
        assertThat(due1).isEqualByComparingTo("140000");

        // Hủy 1 xe (DELETE soft-deactivate) -> chỉ còn 1 xe ACTIVE
        mvc.perform(delete("/api/vehicles/" + v1Id).header("Authorization", manager))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/vehicles/" + v1Id).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.registeredDate").value("2025-11-05"));

        // Kỳ tháng 11 được lập vào tháng 1. Hệ thống dùng trạng thái xe lúc sinh nợ.
        long campaign2 = createCampaign(accountant, motoFeeTypeId, "Gửi xe máy T11/2025", 11, 2025, "2026-01-01");
        mvc.perform(post("/api/fee-campaigns/" + campaign2 + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        entityManager.flush();
        BigDecimal due2 = jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptId, campaign2).query(BigDecimal.class).single();
        assertThat(due2).isEqualByComparingTo("70000");
        assertThat(jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptId, campaign1).query(BigDecimal.class).single()).isEqualByComparingTo("140000");
    }

    @Test
    void keepsTheCarGroupAndFrozenRateAfterRenamingASeededFee() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");
        long carFeeType = jdbc.sql("SELECT id FROM fee_types WHERE parking_vehicle_type = 'O_TO'")
                .query(Long.class).single();
        long chargedApartment = insertApartment("CAR-" + shortId(), "OCCUPIED");
        long otherApartment = insertApartment("OTHER-" + shortId(), "OCCUPIED");
        registerVehicle(manager, chargedApartment, "O_TO");
        registerVehicle(manager, chargedApartment, "O_TO");
        registerVehicle(manager, chargedApartment, "XE_MAY");
        registerVehicle(manager, otherApartment, "XE_MAY");
        long campaign = createCampaign(accountant, carFeeType, "Gửi xe nhóm A", 11, 2025, "2026-01-01");

        String displayName = "Dịch vụ hầm nhóm A " + shortId();
        // Existing clients can rename a type without sending the new field.
        mvc.perform(put("/api/fee-types/" + carFeeType).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "name", displayName, "category", "GUI_XE", "unitPrice", 1300000))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parkingVehicleType").value("O_TO"));
        mvc.perform(get("/api/fee-campaigns/" + campaign).header("Authorization", accountant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.feeTypeName").value(displayName))
                .andExpect(jsonPath("$.parkingVehicleType").value("O_TO"))
                .andExpect(jsonPath("$.unitPrice").value(1200000));
        mvc.perform(post("/api/fee-campaigns/" + campaign + "/generate-payments").header("Authorization", accountant))
                .andExpect(status().isOk());
        mvc.perform(get("/api/payments").header("Authorization", accountant)
                        .param("campaignId", Long.toString(campaign)).param("apartmentId", Long.toString(chargedApartment)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].apartmentId").value(chargedApartment))
                .andExpect(jsonPath("$[0].amountDue").value(2400000))
                .andExpect(jsonPath("$[0].note").value("2 ô tô"));
        entityManager.flush();
        assertThat(jdbc.sql("SELECT COUNT(*) FROM payments WHERE campaign_id = ? AND apartment_id = ?")
                .params(campaign, otherApartment).query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT amount_due FROM payments WHERE campaign_id = ? AND apartment_id = ?")
                .params(campaign, chargedApartment).query(BigDecimal.class).single())
                .isEqualByComparingTo("2400000");
    }

    @Test
    void flagsUnknownLegacyParkingFeesUntilAnAdminClassifiesThem() throws Exception {
        String admin = token("admin");
        String accountant = token("ketoan1");
        String name = "Phí gửi xe chung " + shortId();
        var oldPayload = Map.of("name", name, "category", "GUI_XE", "unitPrice", 123000);
        mvc.perform(post("/api/fee-types").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(oldPayload)))
                .andExpect(status().isBadRequest());
        jdbc.sql("INSERT INTO fee_types (name, category, unit_price) VALUES (?, 'GUI_XE', 123000)")
                .param(name).update();
        long typeId = jdbc.sql("SELECT id FROM fee_types WHERE name = ?").param(name).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO fee_campaigns (fee_type_id, title, unit_price, billing_month, billing_year, start_date)
                VALUES (?, ?, 123000, 11, 2025, '2026-01-01')
                """).params(typeId, name).update();
        long campaignId = jdbc.sql("SELECT id FROM fee_campaigns WHERE fee_type_id = ?")
                .param(typeId).query(Long.class).single();
        var response = mvc.perform(get("/api/fee-types/" + typeId).header("Authorization", accountant))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(response).path("parkingVehicleType").isNull()).isTrue();
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments").header("Authorization", accountant))
                .andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM payments WHERE campaign_id = ?")
                .param(campaignId).query(Long.class).single()).isZero();

        mvc.perform(put("/api/fee-types/" + typeId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "name", name, "category", "GUI_XE", "parkingVehicleType", "O_TO", "unitPrice", 123000))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parkingVehicleType").value("O_TO"));
        mvc.perform(post("/api/fee-campaigns/" + campaignId + "/generate-payments").header("Authorization", accountant))
                .andExpect(status().isOk());
    }

    private void registerVehicle(String token, long apartmentId, String type) throws Exception {
        mvc.perform(post("/api/vehicles").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                                "apartmentId", apartmentId, "licensePlate", "TEST-" + shortId(), "vehicleType", type))))
                .andExpect(status().isCreated());
    }

    private long createFeeType(String bearerToken, String name, String vehicleType, long unitPrice) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "name", name,
                "category", "GUI_XE",
                "parkingVehicleType", vehicleType,
                "unitPrice", unitPrice,
                "unit", "VND/xe/thang"
        ));
        String response = mvc.perform(post("/api/fee-types").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long createCampaign(String bearerToken, long feeTypeId, String title, int month, int year, String startDate)
            throws Exception {
        String body = json.writeValueAsString(Map.of(
                "feeTypeId", feeTypeId,
                "title", title,
                "billingMonth", month,
                "billingYear", year,
                "startDate", startDate
        ));
        String response = mvc.perform(post("/api/fee-campaigns").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long insertApartment(String code, String status) {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (?, 11, 80.00, 'RESIDENTIAL', ?, 'Chủ hộ xe', '0909111222')
                """)
                .params(code, status).update();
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
