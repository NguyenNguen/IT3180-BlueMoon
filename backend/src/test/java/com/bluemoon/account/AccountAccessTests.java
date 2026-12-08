package com.bluemoon.account;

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
@EnabledIfEnvironmentVariable(named = "BE1_ACCOUNT_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class AccountAccessTests {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder encoder;
    @BeforeEach
    void requireIsolatedDatabase() {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_ACCOUNT_TEST_DB"));
    }

    @Test
    void registersWithoutRoleThenApprovesActivatesAndLocks() throws Exception {
        String password = UUID.randomUUID().toString();
        String body = json.writeValueAsString(Map.of("username", "approval-test", "password", password,
                "fullName", "Approval Test", "role", "ADMIN", "isActive", true));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.username").value("approval-test"))
                .andExpect(jsonPath("$.length()").value(1));
        String hash = jdbc.sql("SELECT password_hash FROM users WHERE username = 'approval-test'")
                .query(String.class).single();
        assertThat(encoder.matches(password, hash)).isTrue();
        Long id = jdbc.sql("SELECT id FROM users WHERE username = 'approval-test' AND role IS NULL AND is_active = FALSE")
                .query(Long.class).single();
        login("approval-test", password).andExpect(status().isUnauthorized());

        String admin = token("admin");
        String prefix = "/api/admin/users/" + id;
        mvc.perform(get("/api/admin/users/pending")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users/pending").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].username").value("approval-test"))
                .andExpect(jsonPath("$.items[0].length()").value(3));
        mvc.perform(post(prefix + "/approval").header("Authorization", token("ketoan1"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"ACCOUNTANT"}
                        """)).andExpect(status().isForbidden());
        mvc.perform(post(prefix + "/approval").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"ACCOUNTANT"}
                        """)).andExpect(status().isNoContent());
        String activated = tokenFrom(login("approval-test", password));
        assertThat(jdbc.sql("SELECT role FROM users WHERE id = :id AND is_active = TRUE")
                .param("id", id).query(String.class).single()).isEqualTo("ACCOUNTANT");
        mvc.perform(get("/api/statistics/dashboard").header("Authorization", activated)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization", activated)).andExpect(status().isOk());
        mvc.perform(post(prefix + "/lock").header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization", activated)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/statistics/dashboard").header("Authorization", activated))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("SELECT role FROM users WHERE id = :id AND is_active = FALSE")
                .param("id", id).query(String.class).single()).isEqualTo("ACCOUNTANT");
        login("approval-test", password).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void validatesRegistrationAndAdminInput() throws Exception {
        String oversize = json.writeValueAsString(Map.of("username", "long-password", "password", "é".repeat(37),
                "fullName", "Long Password"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(oversize))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));

        String admin = token("admin");
        mvc.perform(get("/api/admin/users/pending").header("Authorization", admin).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/users/1/approval").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"INVALID"}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsApprovingAnExistingAccountAndLockingAnUnknownAccount() throws Exception {
        String admin = token("admin");
        long managerId = jdbc.sql("SELECT id FROM users WHERE username = 'manager1'").query(Long.class).single();
        mvc.perform(post("/api/admin/users/" + managerId + "/approval").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"ACCOUNTANT"}
                        """))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/users/" + Long.MAX_VALUE + "/lock").header("Authorization", admin))
                .andExpect(status().isNotFound());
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
