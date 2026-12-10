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

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class UtilityBillConcurrencyHttpTests {

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private PasswordEncoder passwords;
    @Autowired private DataSource dataSource;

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
        accountant = login("ACCOUNTANT");
    }

    private String login(String role) throws Exception {
        String username = role + "-" + suffix;
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (:username, :password, 'Utility tester', :role, TRUE)
                """).param("username", username).param("password", passwords.encode(password)).param("role", role).update();
        users.add(username);

        String loginBody = mapper.writeValueAsString(Map.of("username", username, "password", password));
        var loginReq = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                .build();
        var loginRes = http.send(loginReq, HttpResponse.BodyHandlers.ofString());
        assertThat(loginRes.statusCode()).isEqualTo(200);
        return mapper.readTree(loginRes.body()).path("token").asText();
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
        long billId = createBill();
        HttpRequest payReq = request("PUT", "/api/utility-bills/" + billId + "/pay", accountant, null);
        var responses = IntStream.range(0, 6)
                .mapToObj(i -> http.sendAsync(payReq, HttpResponse.BodyHandlers.ofString()))
                .toList()
                .stream()
                .map(CompletableFuture::join)
                .toList();

        assertThat(responses).filteredOn(r -> r.statusCode() == 400).hasSize(5);
        assertThat(responses).filteredOn(r -> r.statusCode() == 200).singleElement().satisfies(success -> {
            var payment = mapper.readTree(success.body());
            assertThat(payment.path("status").asText()).isEqualTo("DA_NOP");
            assertStoredPayment(billId, LocalDateTime.parse(payment.path("paymentDate").asText()));
        });
    }

    @Test
    void editAndDeleteRecheckStatusAfterAConcurrentPaymentCommits() throws Exception {
        long billId = createBill();
        String manager = login("MANAGER");
        String path = "/api/utility-bills/" + billId;
        var edit = request("PUT", path, accountant, billBody(apartments.getLast(), 900000));
        var delete = request("DELETE", path, manager, null);
        var paidAt = LocalDateTime.of(2026, 11, 20, 9, 0);
        CompletableFuture<HttpResponse<String>> edited;
        CompletableFuture<HttpResponse<String>> deleted;

        try (var concurrentPayment = dataSource.getConnection()) {
            concurrentPayment.setAutoCommit(false);
            try (var record = concurrentPayment.prepareStatement(
                    "UPDATE utility_bills SET status = 'DA_NOP', payment_date = ? WHERE id = ?")) {
                record.setObject(1, paidAt);
                record.setLong(2, billId);
                assertThat(record.executeUpdate()).isEqualTo(1);
            }
            edited = http.sendAsync(edit, HttpResponse.BodyHandlers.ofString());
            deleted = http.sendAsync(delete, HttpResponse.BodyHandlers.ofString());
            // Wait for both API operations to reach MySQL while the paid state is still uncommitted.
            await().atMost(Duration.ofSeconds(8)).until(() -> jdbc.sql("""
                    SELECT COUNT(*) FROM information_schema.processlist
                    WHERE id <> CONNECTION_ID() AND user = SUBSTRING_INDEX(USER(), '@', 1)
                      AND LOWER(info) LIKE '%utility_bills%'
                    """).query(Long.class).single() == 2);
            concurrentPayment.commit();
        }

        assertThat(edited.join().statusCode()).isEqualTo(400);
        assertThat(deleted.join().statusCode()).isEqualTo(400);
        assertStoredPayment(billId, paidAt);
    }

    private void assertStoredPayment(long id, LocalDateTime paidAt) {
        assertThat(jdbc.sql("SELECT status FROM utility_bills WHERE id = ?")
                .param(id).query(String.class).single()).isEqualTo("DA_NOP");
        assertThat(jdbc.sql("SELECT amount FROM utility_bills WHERE id = ?")
                .param(id).query(BigDecimal.class).single()).isEqualByComparingTo("550000.00");
        assertThat(jdbc.sql("SELECT payment_date FROM utility_bills WHERE id = ?")
                .param(id).query(LocalDateTime.class).single()).isEqualTo(paidAt);
    }

    private long createBill() throws Exception {
        jdbc.sql("""
                INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone)
                VALUES (:code, 10, :area, 'RESIDENTIAL', 'OCCUPIED', 'Utility Concurrency', '0900000123')
                """).param("code", "UC-" + suffix).param("area", new BigDecimal("70.00")).update();
        long aptId = jdbc.sql("SELECT id FROM apartments WHERE apartment_code = :code")
                .param("code", "UC-" + suffix).query(Long.class).single();
        apartments.add(aptId);

        var create = request("POST", "/api/utility-bills", accountant, billBody(aptId, 550000));
        var createRes = http.send(create, HttpResponse.BodyHandlers.ofString());
        assertThat(createRes.statusCode()).isEqualTo(201);
        JsonNode created = mapper.readTree(createRes.body());
        return created.path("id").asLong();
    }

    private Map<String, Object> billBody(long apartmentId, int amount) {
        return Map.of("apartmentId", apartmentId, "utilityType", "DIEN", "billingMonth", 5,
                "billingYear", 2027, "amount", amount);
    }

    private HttpRequest request(String method, String path, String token, Map<String, Object> body) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + token);
        if (body != null) builder.header("Content-Type", "application/json");
        return builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
    }
}
