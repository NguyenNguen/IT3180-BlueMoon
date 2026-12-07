package com.bluemoon.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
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
    @Autowired private PasswordEncoder encoder;
    @Autowired private ObjectMapper json;

    @DynamicPropertySource
    static void bootstrapProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("BE1_FRESH_TEST_URL"));
        registry.add("BLUEMOON_DEV_ADMIN_USERNAME", () -> ADMIN);
        registry.add("BLUEMOON_DEV_ADMIN_PASSWORD", () -> PASSWORD);
    }

    @Test
    void bootsFirstAdminOnMigratedEmptyDatabaseAndReadsProjectionOverLoopback() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_FRESH_TEST_DB"));
        assertThat(jdbc.sql("SELECT username FROM users WHERE role = 'ADMIN' AND is_active").query(String.class).list())
                .containsExactly(ADMIN);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM residency_absences").query(Long.class).single()).isZero();
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            String adminBearer = login(http, ADMIN, PASSWORD);
            assertThat(http.send(request("/api/admin/users/pending")
                    .header("Authorization", adminBearer).GET().build(), HttpResponse.BodyHandlers.discarding())
                    .statusCode()).isEqualTo(200);
            String accountantPassword = UUID.randomUUID().toString();
            jdbc.sql("""
                    INSERT INTO users (username, password_hash, full_name, role, is_active)
                    VALUES ('test-accountant', :hash, 'Integration fixture', 'ACCOUNTANT', TRUE)
                    """).param("hash", encoder.encode(accountantPassword)).update();
            jdbc.sql("INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES (42, '1002', 10, 70.50)").update();

            var response = http.send(request("/api/apartments?apartmentCode=1002&page=0&size=20")
                    .header("Authorization", login(http, "test-accountant", accountantPassword)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            var page = json.readTree(response.body());
            assertThat(page.get("totalElements").asInt()).isEqualTo(1);
            var apartment = page.get("items").get(0);
            assertThat(apartment.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
            assertThat(apartment.get("id").asLong()).isEqualTo(42L);
            assertThat(apartment.get("apartmentCode").asText()).isEqualTo("1002");
            assertThat(apartment.get("areaM2").decimalValue()).isEqualByComparingTo(new BigDecimal("70.50"));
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
