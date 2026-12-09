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
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long occupiedAptId = insertApartment("V5O-" + shortId(), "OCCUPIED");
        long vacantAptId = insertApartment("V5V-" + shortId(), "VACANT");
        String plate = "29V5-" + shortId().toUpperCase();

        // Chưa đăng nhập -> 401
        mvc.perform(get("/api/vehicles")).andExpect(status().isUnauthorized());

        // Chặn đăng ký xe cho căn hộ đang trống -> 400
        mvc.perform(post("/api/vehicles").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", vacantAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isBadRequest());

        // Chặn ngày đăng ký tương lai -> 400
        mvc.perform(post("/api/vehicles").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", occupiedAptId,
                                "licensePlate", plate,
                                "vehicleType", "XE_MAY",
                                "registeredDate", LocalDate.now().plusDays(2).toString()
                        ))))
                .andExpect(status().isBadRequest());

        // ACCOUNTANT được phép thêm và sửa xe -> 201 / 200
        String createdJson = mvc.perform(post("/api/vehicles").header("Authorization", accountant)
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

        // ACCOUNTANT sửa thông tin xe -> 200
        mvc.perform(put("/api/vehicles/" + vehicleId).header("Authorization", accountant)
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

        // ACCOUNTANT không được hủy / xóa xe -> 403
        mvc.perform(patch("/api/vehicles/" + vehicleId + "/deactivate").header("Authorization", accountant))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/vehicles/" + vehicleId).header("Authorization", accountant))
                .andExpect(status().isForbidden());

        // MANAGER hủy gửi xe -> 200 ACTIVE -> INACTIVE
        mvc.perform(patch("/api/vehicles/" + vehicleId + "/deactivate").header("Authorization", manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void integratesRegisteredVehiclesWithMonthlyParkingFeeGeneration() throws Exception {
        String admin = token("admin");
        String manager = token("manager1");
        String accountant = token("ketoan1");

        long aptId = insertApartment("V5P-" + shortId(), "OCCUPIED");
        long motoFeeTypeId = createFeeType(admin, "Phí xe máy Flow5 " + shortId(), "GUI_XE", 70000);

        String plate1 = "29M1-" + shortId().toUpperCase();
        String plate2 = "29M2-" + shortId().toUpperCase();

        String v1Json = mvc.perform(post("/api/vehicles").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "licensePlate", plate1,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long v1Id = json.readTree(v1Json).get("id").asLong();

        mvc.perform(post("/api/vehicles").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "apartmentId", aptId,
                                "licensePlate", plate2,
                                "vehicleType", "XE_MAY"
                        ))))
                .andExpect(status().isCreated());

        // Đợt 1: 2 xe máy ACTIVE -> 140,000
        long campaign1 = createCampaign(manager, motoFeeTypeId, "Gửi xe máy T01/2027", 1, 2027);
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

        // Đợt 2: còn 1 xe máy ACTIVE -> 70,000
        long campaign2 = createCampaign(manager, motoFeeTypeId, "Gửi xe máy T02/2027", 2, 2027);
        mvc.perform(post("/api/fee-campaigns/" + campaign2 + "/generate-payments")
                        .header("Authorization", accountant))
                .andExpect(status().isOk());

        entityManager.flush();
        BigDecimal due2 = jdbc.sql("SELECT amount_due FROM payments WHERE apartment_id = ? AND campaign_id = ?")
                .params(aptId, campaign2).query(BigDecimal.class).single();
        assertThat(due2).isEqualByComparingTo("70000");
    }

    private long createFeeType(String bearerToken, String name, String category, long unitPrice) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "name", name,
                "category", category,
                "unitPrice", unitPrice,
                "unit", "VND/xe/thang"
        ));
        String response = mvc.perform(post("/api/fee-types").header("Authorization", bearerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long createCampaign(String bearerToken, long feeTypeId, String title, int month, int year) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "feeTypeId", feeTypeId,
                "title", title,
                "billingMonth", month,
                "billingYear", year,
                "startDate", year + "-01-01",
                "dueDate", year + "-01-20"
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
