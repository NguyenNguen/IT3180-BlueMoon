package com.bluemoon.utility;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class UtilityBillConcurrencyHttpTests {

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private PasswordEncoder passwords;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String password = UUID.randomUUID().toString();
    private final List<Long> apartments = new ArrayList<>();
    private final List<String> users = new ArrayList<>();
    private String accountant;

    @BeforeEach
    void setup() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BLUEMOON_FLOW_TEST_DB"));
        String username = "ACCT-" + suffix;
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (:username, :password, 'Utility tester', 'ACCOUNTANT', TRUE)
                """).param("username", username).param("password", passwords.encode(password)).update();
        users.add(username);

        String loginBody = mapper.writeValueAsString(Map.of("username", username, "password", password));
        var loginReq = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                .build();
        var loginRes = http.send(loginReq, HttpResponse.BodyHandlers.ofString());
        assertThat(loginRes.statusCode()).isEqualTo(200);
        accountant = mapper.readTree(loginRes.body()).path("token").asText();
    }

    @AfterEach
    void cleanup() {
        if (!apartments.isEmpty()) {
            jdbc.sql("DELETE FROM utility_bills WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("DELETE FROM apartments WHERE id IN (:ids)").param("ids", apartments).update();
        }
        if (!users.isEmpty()) {
            jdbc.sql("DELETE FROM users WHERE username IN (:names)").param("names", users).update();
        }
    }

    @Test
    void concurrentUtilityPayAllowsOnlySingleSuccess() throws Exception {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (:code, 10, :area, 'RESIDENTIAL', 'OCCUPIED', 'Utility Concurrency', '0900000123')
                """).param("code", "UC-" + suffix).param("area", new BigDecimal("70.00")).update();
        long aptId = jdbc.sql("SELECT id FROM apartments WHERE apartment_code = :code")
                .param("code", "UC-" + suffix).query(Long.class).single();
        apartments.add(aptId);

        String billBody = mapper.writeValueAsString(Map.of(
                "apartmentId", aptId,
                "utilityType", "DIEN",
                "billingMonth", 5,
                "billingYear", 2027,
                "amount", 550000
        ));
        var createReq = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/utility-bills"))
                .header("Authorization", "Bearer " + accountant)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(billBody))
                .build();
        var createRes = http.send(createReq, HttpResponse.BodyHandlers.ofString());
        assertThat(createRes.statusCode()).isEqualTo(201);
        JsonNode created = mapper.readTree(createRes.body());
        long billId = created.path("id").asLong();

        HttpRequest payReq = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/api/utility-bills/" + billId + "/pay"))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", "Bearer " + accountant)
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();

        var responses = IntStream.range(0, 6)
                .mapToObj(i -> http.sendAsync(payReq, HttpResponse.BodyHandlers.ofString()))
                .toList()
                .stream()
                .map(CompletableFuture::join)
                .toList();

        assertThat(responses).filteredOn(r -> r.statusCode() == 200).hasSize(1);
        assertThat(responses).filteredOn(r -> r.statusCode() == 400).hasSize(5);
    }
}
