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
    void bootsFirstAdminOnEmptyDatabaseAndReadsPendingAccountsOverHttp() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_FRESH_TEST_DB"));
        assertThat(jdbc.sql("SELECT username FROM users WHERE role = 'ADMIN' AND is_active").query(String.class).list())
                .containsExactly(ADMIN);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM users").query(Long.class).single()).isEqualTo(1);
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            String adminBearer = login(http, ADMIN, PASSWORD);
            assertThat(http.send(request("/api/admin/users/pending")
                    .header("Authorization", adminBearer).GET().build(), HttpResponse.BodyHandlers.discarding())
                    .statusCode()).isEqualTo(200);
            var profile = http.send(request("/api/auth/me").header("Authorization", adminBearer).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(profile.statusCode()).isEqualTo(200);
            assertThat(json.readTree(profile.body()).get("username").asText()).isEqualTo(ADMIN);
        }
    }

    private String login(HttpClient client, String username, String password) throws Exception {
        var response = client.send(request("/api/auth/login").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("username", username, "password", password))))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return "Bearer " + json.readTree(response.body()).get("token").asText();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
    }
}
