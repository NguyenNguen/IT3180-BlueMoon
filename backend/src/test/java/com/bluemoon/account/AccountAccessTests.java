package com.bluemoon.account;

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

import com.bluemoon.dto.apartment.ApartmentCreateRequest;
import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.dto.residency.ResidentCreateRequest;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.service.ApartmentService;
import com.bluemoon.service.ResidentService;
import com.bluemoon.service.ResidencyEventService;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "BE1_EVENT_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class AccountAccessTests {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder encoder;
    @Autowired private ApartmentService apartments;
    @Autowired private ResidentService residents;
    @Autowired private ResidencyEventService events;

    @Test
    void accountantGetsOnlyTheApprovedApartmentFields() throws Exception {
        jdbc.sql("INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES (42, '1002', 10, 70.50)").update();
        String accountant = token("ketoan1");
        mvc.perform(get("/api/apartments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/apartments").header("Authorization", token("admin")))
                .andExpect(status().isForbidden());
        var response = mvc.perform(get("/api/apartments").param("apartmentCode", "1002")
                        .header("Authorization", accountant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andReturn().getResponse();
        var apartment = json.readTree(response.getContentAsString()).get("items").get(0);
        assertThat(apartment.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(apartment.get("id").asLong()).isEqualTo(42L);
        mvc.perform(patch("/api/residents/1").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Not allowed"}
                        """))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/1").header("Authorization", accountant))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments").param("size", "101").header("Authorization", accountant))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registersWithoutRoleThenApprovesActivatesAndLocks() throws Exception {
        String password = UUID.randomUUID().toString();
        String body = json.writeValueAsString(Map.of("username", "approval-test", "password", password,
                "fullName", "Approval Test", "role", "ADMIN", "isActive", true));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.username").value("approval-test"))
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath());
        Long id = jdbc.sql("SELECT id FROM users WHERE username = 'approval-test' AND role IS NULL AND is_active = FALSE")
                .query(Long.class).single();
        login("approval-test", password).andExpect(status().isUnauthorized());

        String admin = token("admin");
        String prefix = "/api/admin/users/" + id;
        mvc.perform(get("/api/admin/users/pending").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].username").value("approval-test"));
        mvc.perform(post(prefix + "/approval").header("Authorization", token("ketoan1"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"ACCOUNTANT"}
                        """)).andExpect(status().isForbidden());
        mvc.perform(post(prefix + "/approval").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"ACCOUNTANT"}
                        """)).andExpect(status().isNoContent());
        String activated = tokenFrom(login("approval-test", password));
        mvc.perform(get("/api/apartments").header("Authorization", activated)).andExpect(status().isOk());
        mvc.perform(post(prefix + "/lock").header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/apartments").header("Authorization", activated)).andExpect(status().isUnauthorized());
        login("approval-test", password).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void residenceStaffCanReadEditAndRecordButNotReadFullHistory() throws Exception {
        String manager = token("manager1");
        var apartment = apartments.createApartment(new ApartmentCreateRequest("1002", 10, new BigDecimal("70.50")));
        var resident = residents.createResident(new ResidentCreateRequest(apartment.id(), "Fixture 1", null, null));
        residents.createResident(new ResidentCreateRequest(apartment.id(), "Fixture 2", null, null));
        String residence = "/api/residents/" + resident.id();
        mvc.perform(post("/api/apartments").header("Authorization", manager)).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/residents").header("Authorization", manager)).andExpect(status().isMethodNotAllowed());
        mvc.perform(get(residence).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cccd").doesNotHaveJsonPath());
        mvc.perform(get("/api/residents").param("apartmentId", apartment.id().toString()).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].cccd").doesNotHaveJsonPath());
        mvc.perform(patch(residence).header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Updated resident"}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Updated resident"));
        mvc.perform(post(residence + "/residency-events").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"changeType":"TAM_VANG","startDate":"2026-11-10","expectedReturnDate":"2026-11-11"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.changeType").value("TAM_VANG"));
        mvc.perform(post(residence + "/residency-events").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"changeType":"QUAY_VE","startDate":"2026-11-15"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.changeType").value("QUAY_VE"));
        var day12 = LocalDate.of(2026, 11, 12);
        var day15 = LocalDate.of(2026, 11, 15);
        assertThat(events.getPresence(apartment.id(), day12))
                .isEqualTo(new ApartmentPresenceResponse(apartment.id(), day12, 2, 1, 1));
        assertThat(events.getPresence(apartment.id(), day15))
                .isEqualTo(new ApartmentPresenceResponse(apartment.id(), day15, 2, 2, 0));
        assertThat(events.listEvents(resident.id(), Pageable.unpaged()).items())
                .extracting(ResidencyEventResponse::changeType).containsExactly("QUAY_VE", "TAM_VANG");
        mvc.perform(post(residence + "/residency-events").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"changeType":"QUAY_VE","startDate":"2026-11-16"}
                        """)).andExpect(status().isConflict());
        mvc.perform(patch(residence).header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dateOfBirth":"2099-01-01"}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/residents/9999").header("Authorization", manager))
                .andExpect(status().isNotFound());
        mvc.perform(get(residence + "/residency-events").header("Authorization", manager))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(get(residence).header("Authorization", token("admin")))
                .andExpect(status().isForbidden());
    }

    private String token(String username) throws Exception {
        String password = UUID.randomUUID().toString();
        jdbc.sql("UPDATE users SET password_hash = :hash WHERE username = :name")
                .params(Map.of("hash", encoder.encode(password), "name", username)).update();
        return tokenFrom(login(username, password));
    }

    private org.springframework.test.web.servlet.ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username", username, "password", password))));
    }

    private String tokenFrom(org.springframework.test.web.servlet.ResultActions login) throws Exception {
        var response = login.andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsString()).get("token").asText();
    }
}
