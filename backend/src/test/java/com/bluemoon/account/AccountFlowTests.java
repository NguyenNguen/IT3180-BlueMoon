package com.bluemoon.account;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "BE1_ACCOUNT_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class AccountFlowTests {

    private static final String ME = "/api/auth/me";
    private static final String CHANGE_PASSWORD = ME + "/change-password";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private PasswordEncoder encoder;

    private final String samplePassword = UUID.randomUUID().toString();
    private final Map<String, String> originalHashes = new LinkedHashMap<>();

    @BeforeAll
    void setSampleCredentials() {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_ACCOUNT_TEST_DB"));
        for (String username : new String[]{"admin", "manager1", "ketoan1", "pending_user"}) {
            originalHashes.put(username, passwordHash(username));
            setPasswordHash(username, encoder.encode(samplePassword));
        }
    }

    @AfterAll
    void restoreSampleCredentials() {
        originalHashes.forEach(this::setPasswordHash);
    }

    @Test
    void authenticatesActiveAccountsAndReturnsTheirOwnProfile() throws Exception {
        String token = tokenFor("manager1");
        mvc.perform(get(ME).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("manager1"))
                .andExpect(jsonPath("$.email").value("manager@bluemoon.vn"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.role").doesNotExist());
    }

    @Test
    void rejectsInvalidCredentialsAndInactiveAccountsWithTheSameError() throws Exception {
        String wrongPassword = login("admin", "wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andReturn().getResponse().getContentAsString();
        String message = mapper.readTree(wrongPassword).get("message").asText();
        login("pending_user", samplePassword).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(message));
        login("unknown", samplePassword).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(message));
        login("admin", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void requiresAuthenticationForAllProfileOperations() throws Exception {
        mvc.perform(get(ME)).andExpect(status().isUnauthorized());
        mvc.perform(patch(ME).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(CHANGE_PASSWORD).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAnIssuedTokenWhileTheAccountIsLocked() throws Exception {
        String token = tokenFor("manager1");
        jdbc.sql("UPDATE users SET is_active = FALSE WHERE username = 'manager1'").update();
        try {
            login("manager1", samplePassword).andExpect(status().isUnauthorized());
            mvc.perform(get(ME).header("Authorization", token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.path").value(ME));
            patchProfile(token, """
                    {"fullName":"Blocked while locked"}
                    """).andExpect(status().isUnauthorized());
        } finally {
            jdbc.sql("UPDATE users SET is_active = TRUE WHERE username = 'manager1'").update();
        }
        mvc.perform(get(ME).header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void exposesOnlyPostLoginAndLeavesPendingRoutesClosed() throws Exception {
        mvc.perform(get("/api/auth/login")).andExpect(status().isUnauthorized());
        String registration = mapper.writeValueAsString(Map.of(
                "username", "admin", "fullName", "Duplicate username", "password", samplePassword));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String admin = tokenFor("admin");
        mvc.perform(post("/api/auth/register").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        Long pendingId = jdbc.sql("SELECT id FROM users WHERE username = 'pending_user'").query(Long.class).single();
        String approvalPath = "/api/admin/users/" + pendingId + "/approval";
        mvc.perform(post(approvalPath)).andExpect(status().isUnauthorized());
        mvc.perform(post(approvalPath).header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        login("pending_user", samplePassword).andExpect(status().isUnauthorized());
    }

    @Test
    void databaseEnforcesUniqueUsernameAndEmail() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE users SET username = 'admin' WHERE username = 'manager1'").update())
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> jdbc.sql("UPDATE users SET email = 'admin@bluemoon.vn' WHERE username = 'manager1'").update())
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void patchesOnlyTheAuthenticatedProfileAndRejectsDuplicateEmail() throws Exception {
        String token = tokenFor("manager1");
        String originalName = jdbc.sql("SELECT full_name FROM users WHERE username = 'manager1'")
                .query(String.class).single();
        try {
            patchProfile(token, """
                    {"username":"admin","role":"ADMIN","isActive":false,"fullName":"Updated Manager","phone":null}
                    """)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("manager1"))
                    .andExpect(jsonPath("$.fullName").value("Updated Manager"))
                    .andExpect(jsonPath("$.phone").value("0901000002"))
                    .andExpect(jsonPath("$.password").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath());
            assertThat(jdbc.sql("SELECT role FROM users WHERE username = 'manager1'")
                    .query(String.class).single()).isEqualTo("MANAGER");
            mvc.perform(get(ME).header("Authorization", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fullName").value("Updated Manager"));
            mvc.perform(get(ME).header("Authorization", tokenFor("admin")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("admin"))
                    .andExpect(jsonPath("$.fullName").value("Nguyễn Văn An"));

            patchProfile(token, """
                    {"email":"manager@bluemoon.vn"}
                    """).andExpect(status().isOk());
            patchProfile(token, """
                    {"email":"admin@bluemoon.vn","fullName":"Must roll back"}
                    """).andExpect(status().isConflict());
            patchProfile(token, """
                    {"fullName":"   "}
                    """).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.fullName").exists());
            mvc.perform(get(ME).header("Authorization", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fullName").value("Updated Manager"));
        } finally {
            jdbc.sql("UPDATE users SET full_name = :name WHERE username = 'manager1'")
                    .param("name", originalName).update();
        }
    }

    @Test
    void verifiesTheCurrentPasswordAndPersistsOnlyTheNewHash() throws Exception {
        String token = tokenFor("ketoan1");
        String initialHash = passwordHash("ketoan1");
        String newPassword = "é".repeat(36);

        changePassword(token, "wrong", newPassword).andExpect(status().isUnauthorized());
        changePassword(token, samplePassword, "é".repeat(37)).andExpect(status().isBadRequest());
        assertThat(passwordHash("ketoan1")).isEqualTo(initialHash);

        changePassword(token, samplePassword, newPassword)
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(ME).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ketoan1"));
        assertThat(encoder.matches(newPassword, passwordHash("ketoan1"))).isTrue();
        login("ketoan1", samplePassword).andExpect(status().isUnauthorized());
        login("ketoan1", newPassword).andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        login("ketoan1", newPassword + "x").andExpect(status().isUnauthorized());
        changePassword(tokenFor("ketoan1", newPassword), newPassword + "x", samplePassword)
                .andExpect(status().isUnauthorized());
        assertThat(encoder.matches(newPassword, passwordHash("ketoan1"))).isTrue();
    }

    private String tokenFor(String username) throws Exception {
        return tokenFor(username, samplePassword);
    }

    private String tokenFor(String username, String password) throws Exception {
        var response = login(username, password).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andReturn().getResponse();
        var body = mapper.readTree(response.getContentAsString());
        assertThat(body.size()).isEqualTo(1);
        return "Bearer " + body.get("token").asText();
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("username", username, "password", password))));
    }

    private ResultActions patchProfile(String token, String body) throws Exception {
        return mvc.perform(patch(ME).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions changePassword(String token, String currentPassword, String newPassword) throws Exception {
        return mvc.perform(post(CHANGE_PASSWORD).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("currentPassword", currentPassword, "newPassword", newPassword))));
    }

    private String passwordHash(String username) {
        return jdbc.sql("SELECT password_hash FROM users WHERE username = :username")
                .param("username", username).query(String.class).single();
    }

    private void setPasswordHash(String username, String hash) {
        jdbc.sql("UPDATE users SET password_hash = :hash WHERE username = :username")
                .params(Map.of("hash", hash, "username", username)).update();
    }
}
