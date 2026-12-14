package com.bluemoon.residency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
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
@EnabledIfEnvironmentVariable(named = "BE1_SEEDED_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}seed")
class SeededResidencyHttpTests {

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;

    @DynamicPropertySource
    static void seededDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("BE1_SEEDED_TEST_URL"));
    }

    @Test
    void transfersAnExistingSeedResidentWithTheSeededMembership() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_SEEDED_TEST_DB"));
        String password = UUID.randomUUID().toString();
        // Only provision the sample manager's password in this disposable seed database.
        assertThat(jdbc.sql("UPDATE users SET password_hash = ? WHERE username = 'manager1'")
                .param(passwords.encode(password)).update()).isEqualTo(1);

        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            var login = send(http, 200, "POST", "/api/auth/login", null,
                    Map.of("username", "manager1", "password", password));
            String bearer = "Bearer " + login.path("token").asText();
            String resident = "/api/residents/2";
            String events = resident + "/residency-events";
            assertThat(send(http, 200, "GET", resident + "/details", bearer, null).path("apartmentId").asLong())
                    .isEqualTo(2);
            var before = send(http, 200, "GET", events, bearer, null).path("items");
            assertThat(before.size()).isEqualTo(1);
            assertThat(before.get(0).path("changeType").asText()).isEqualTo("CHUYEN_DEN");

            var transfer = send(http, 201, "POST", events, bearer,
                    Map.of("changeType", "CHUYEN_CAN", "apartmentId", 1, "startDate", "2026-11-20"));
            long transferId = transfer.path("id").asLong();
            assertThat(transfer.path("apartmentId").asLong()).isEqualTo(2);
            assertThat(transfer.path("destinationApartmentId").asLong()).isEqualTo(1);
            var history = send(http, 200, "GET", events, bearer, null).path("items");
            assertThat(history.size()).isEqualTo(2);
            assertThat(history.get(0).path("id").asLong()).isEqualTo(transferId);
            assertThat(history.get(1)).isEqualTo(before.get(0));
            for (long apartmentId : new long[]{1, 2}) {
                var apartmentHistory = send(http, 200, "GET",
                        "/api/apartments/" + apartmentId + "/residency-events", bearer, null);
                assertThat(apartmentHistory.path("items").get(0).path("id").asLong()).isEqualTo(transferId);
            }
            assertThat(send(http, 200, "GET", resident + "/details", bearer, null).path("apartmentId").asLong())
                    .isEqualTo(1);
        }
    }

    private JsonNode send(HttpClient http, int expected, String method, String path,
                          String bearer, Map<String, ?> body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (bearer != null) request.header("Authorization", bearer);
        if (body != null) request.header("Content-Type", "application/json");
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
        var response = http.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(expected);
        return json.readTree(response.body());
    }
}
