package com.bluemoon.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@ActiveProfiles("dev-bootstrap")
@EnabledIfEnvironmentVariable(named = "BE1_FRESH_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}fresh")
class FreshDatabaseIntegrationTests {

    private static final String ADMIN = "first-dev-admin";
    private static final String PASSWORD = UUID.randomUUID().toString();

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;

    @DynamicPropertySource
    static void bootstrapProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("BE1_FRESH_TEST_URL"));
        registry.add("BLUEMOON_DEV_ADMIN_USERNAME", () -> ADMIN);
        registry.add("BLUEMOON_DEV_ADMIN_PASSWORD", () -> PASSWORD);
    }

    @Test
    void bootstrapsAndCompletesAccountAndResidencyWorkflowOnAnEmptyDatabase() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_FRESH_TEST_DB"));
        assertThat(jdbc.sql("SELECT username FROM users WHERE role = 'ADMIN' AND is_active").query(String.class).list())
                .containsExactly(ADMIN);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM users").query(Long.class).single()).isEqualTo(1);
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            assertStatus(401, send(http, "GET", "/api/auth/login", null, null, null));
            assertStatus(401, send(http, "HEAD", "/api/auth/register", null, null, null));
            String adminBearer = login(http, ADMIN, PASSWORD);
            var profile = readJson(200, send(http, "GET", "/api/auth/me", adminBearer, null, null));
            assertThat(profile.path("username").asText()).isEqualTo(ADMIN);
            String staffPassword = UUID.randomUUID().toString();
            long managerId = registerAndApprove(http, adminBearer, "fresh-manager", staffPassword, "MANAGER");
            registerAndApprove(http, adminBearer, "fresh-accountant", staffPassword, "ACCOUNTANT");
            String managerBearer = login(http, "fresh-manager", staffPassword);
            String accountantBearer = login(http, "fresh-accountant", staffPassword);
            String apartments = "/api/apartments";
            String residents = "/api/residents";
            long sourceId = readJson(201, send(http, "POST", apartments, managerBearer,
                    Map.of("apartmentCode", "FRESH-A", "floor", 10, "areaM2", 75), null)).path("id").asLong();
            long targetId = readJson(201, send(http, "POST", apartments, managerBearer,
                    Map.of("apartmentCode", "FRESH-B", "floor", 10, "areaM2", 80), null)).path("id").asLong();
            long residentId = readJson(201, send(http, "POST", residents, managerBearer,
                    Map.of("apartmentId", sourceId, "fullName", "Fresh resident", "startDate", "2026-11-01"),
                    UUID.randomUUID().toString())).path("id").asLong();

            String resident = residents + "/" + residentId;
            String events = resident + "/residency-events";
            var departure = readJson(201, send(http, "POST", events, managerBearer,
                    Map.of("changeType", "TAM_VANG", "startDate", "2026-11-10", "expectedReturnDate", "2026-11-11"), null));
            assertThat(departure.path("endDate").isNull()).isTrue();
            readJson(201, send(http, "POST", events, managerBearer,
                    Map.of("changeType", "QUAY_VE", "startDate", "2026-11-13"), null));
            var transfer = readJson(201, send(http, "POST", events, managerBearer,
                    Map.of("changeType", "CHUYEN_CAN", "startDate", "2026-11-15", "apartmentId", targetId), null));
            long transferId = transfer.path("id").asLong();
            assertThat(transfer.path("apartmentId").asLong()).isEqualTo(sourceId);
            assertThat(transfer.path("destinationApartmentId").asLong()).isEqualTo(targetId);
            assertThat(transfer.path("recordedBy").asLong()).isEqualTo(managerId);

            var history = readJson(200, send(http, "GET", events, managerBearer, null, null)).path("items");
            assertThat(history.size()).isEqualTo(4);
            assertThat(history.get(0).path("id").asLong()).isEqualTo(transferId);
            assertThat(history.get(2).path("endDate").asText()).isEqualTo("2026-11-13");
            assertThat(history.get(2).path("expectedReturnDate").asText()).isEqualTo("2026-11-11");
            for (long apartmentId : new long[]{sourceId, targetId}) {
                var apartmentHistory = readJson(200, send(http, "GET",
                        apartments + "/" + apartmentId + "/residency-events", managerBearer, null, null));
                assertThat(apartmentHistory.path("items").get(0).path("id").asLong()).isEqualTo(transferId);
            }
            var current = readJson(200, send(http, "GET", resident + "/details", managerBearer, null, null));
            assertThat(current.path("apartmentId").asLong()).isEqualTo(targetId);
            assertThat(readJson(200, send(http, "GET", apartments + "/" + targetId, managerBearer, null, null))
                    .path("apartmentCode").asText()).isEqualTo("FRESH-B");

            String lookup = apartments + "?apartmentCode=FRESH-B";
            var summary = readJson(200, send(http, "GET", lookup, accountantBearer, null, null));
            assertThat(summary.path("items").get(0).propertyNames())
                    .containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
            var head = send(http, "HEAD", lookup, accountantBearer, null, null);
            assertStatus(200, head);
            assertThat(head.body()).isEmpty();
            assertStatus(403, send(http, "HEAD", lookup, adminBearer, null, null));
            assertThat(readJson(200, send(http, "GET", apartments + "/" + targetId, accountantBearer, null, null))
                    .propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
            assertStatus(403, send(http, "GET", apartments + "/" + targetId, adminBearer, null, null));
            assertStatus(403, send(http, "GET", resident + "/details", accountantBearer, null, null));
            assertStatus(403, send(http, "GET", events, accountantBearer, null, null));
            assertStatus(403, send(http, "POST", apartments, accountantBearer,
                    Map.of("apartmentCode", "FRESH-C", "floor", 10, "areaM2", 80), null));
            assertStatus(204, send(http, "POST", "/api/admin/users/" + managerId + "/lock", adminBearer, null, null));
            assertStatus(401, send(http, "GET", events, managerBearer, null, null));
        }
    }

    private long registerAndApprove(HttpClient http, String adminBearer, String username, String password, String role)
            throws Exception {
        readJson(202, send(http, "POST", "/api/auth/register", null,
                Map.of("username", username, "password", password, "fullName", username), null));
        assertStatus(401, send(http, "POST", "/api/auth/login", null,
                Map.of("username", username, "password", password), null));
        var pending = readJson(200, send(http, "GET", "/api/admin/users/pending", adminBearer, null, null))
                .path("items");
        assertThat(pending.size()).isEqualTo(1);
        assertThat(pending.get(0).path("username").asText()).isEqualTo(username);
        long accountId = pending.get(0).path("id").asLong();
        assertStatus(204, send(http, "POST", "/api/admin/users/" + accountId + "/approval", adminBearer,
                Map.of("role", role), null));
        return accountId;
    }

    private String login(HttpClient client, String username, String password) throws Exception {
        return "Bearer " + readJson(200, send(client, "POST", "/api/auth/login", null,
                Map.of("username", username, "password", password), null)).path("token").asText();
    }

    private HttpResponse<String> send(HttpClient http, String method, String path, String bearer,
                                      Map<String, ?> body, String intakeKey) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (bearer != null) request.header("Authorization", bearer);
        if (intakeKey != null) request.header("Idempotency-Key", intakeKey);
        if (body != null) request.header("Content-Type", "application/json");
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
        return http.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode readJson(int expected, HttpResponse<String> response) {
        assertStatus(expected, response);
        return json.readTree(response.body());
    }

    private void assertStatus(int expected, HttpResponse<String> response) {
        assertThat(response.statusCode()).as("%s %s", response.request().method(), response.uri().getPath())
                .isEqualTo(expected);
    }
}
