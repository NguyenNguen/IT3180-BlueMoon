package com.bluemoon.integration;

import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.service.ResidencyEventService;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class ResidencyFeePaymentHttpTests {

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private PasswordEncoder passwords;
    @Autowired private ResidencyEventService residency;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String password = UUID.randomUUID().toString();
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> feeTypes = new ArrayList<>();
    private final List<Long> campaigns = new ArrayList<>();
    private final List<String> users = new ArrayList<>();
    private String admin;
    private String manager;
    private String accountant;

    @BeforeEach
    void authenticateTestRoles() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BLUEMOON_FLOW_TEST_DB"));
        insertAccount("ADMIN");
        insertAccount("MANAGER");
        insertAccount("ACCOUNTANT");
        admin = login("ADMIN");
        manager = login("MANAGER");
        accountant = login("ACCOUNTANT");
    }

    @AfterEach
    void cleanFixture() {
        if (!campaigns.isEmpty()) {
            jdbc.sql("DELETE FROM payments WHERE campaign_id IN (:ids)").param("ids", campaigns).update();
            jdbc.sql("DELETE FROM fee_campaigns WHERE id IN (:ids)").param("ids", campaigns).update();
        }
        if (!feeTypes.isEmpty()) {
            jdbc.sql("DELETE FROM fee_types WHERE id IN (:ids)").param("ids", feeTypes).update();
        }
        if (!apartments.isEmpty()) {
            jdbc.sql("DELETE FROM residency_logs WHERE apartment_id IN (:ids) OR destination_apartment_id IN (:ids)")
                    .param("ids", apartments).update();
            jdbc.sql("DELETE FROM residency_memberships WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("DELETE FROM apartments WHERE id IN (:ids)").param("ids", apartments).update();
        }
        if (!users.isEmpty()) {
            jdbc.sql("DELETE FROM users WHERE username IN (:names)").param("names", users).update();
        }
    }

    @Test
    void carriesAnApartmentThroughResidencyDebtCollectionAndReporting() throws Exception {
        long source = apartment("FROM", "OCCUPIED");
        long destination = apartment("TO", "VACANT");
        var residentResponse = send(request("POST", "/api/residents", manager,
                Map.of("apartmentId", source, "fullName", "Integration resident", "startDate", "2026-11-02"))
                .header("Idempotency-Key", UUID.randomUUID().toString()).build());
        long resident = json(201, residentResponse).path("id").asLong();
        var billingUnit = api(200, "GET", "/api/apartments?apartmentCode=FROM-" + suffix, accountant, null)
                .path("items").get(0);
        assertThat(billingUnit.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(billingUnit.path("id").asLong()).isEqualTo(source);
        api(403, "GET", "/api/residents/" + resident + "/details", accountant, null);
        api(403, "GET", "/api/residents/" + resident, accountant, null);
        api(403, "GET", "/api/apartments?apartmentCode=FROM-" + suffix, admin, null);
        // ACCOUNTANT xem cư dân, căn và biến động cư trú ở dạng rút gọn
        assertThat(api(200, "GET", "/api/apartments/" + source, accountant, null).propertyNames())
                .containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        var residentSummary = api(200, "GET", "/api/residents?apartmentId=" + source, accountant, null)
                .path("items").get(0);
        assertThat(residentSummary.propertyNames()).containsExactlyInAnyOrder("id", "apartmentId", "fullName");
        var eventSummary = api(200, "GET", "/api/residents/" + resident + "/residency-events", accountant, null)
                .path("items").get(0);
        assertThat(eventSummary.propertyNames()).containsExactlyInAnyOrder("id", "residentId", "changeType",
                "startDate", "endDate", "apartmentId", "destinationApartmentId");
        assertThat(api(200, "GET", "/api/apartments/" + source + "/residency-events", accountant, null)
                .path("items").get(0).has("reason")).isFalse();

        long mandatory = feeType("BAT_BUOC", new BigDecimal("100.01"));
        long campaign = campaign(mandatory);
        api(200, "PUT", "/api/fee-types/" + mandatory, admin,
                feeTypeBody("BAT_BUOC", new BigDecimal("150.00")));
        assertThat(api(200, "GET", "/api/fee-campaigns/" + campaign, accountant, null)
                .path("unitPrice").decimalValue()).isEqualByComparingTo("100.01");
        assertThat(generate(campaign).path("generatedCount").asInt()).isPositive();
        assertThat(generate(campaign).path("generatedCount").asInt()).isZero();

        var debts = api(200, "GET", "/api/payments?campaignId=" + campaign, accountant, null).valueStream().toList();
        var sourceDebt = debts.stream().filter(row -> row.path("apartmentId").asLong() == source).findFirst().orElseThrow();
        assertThat(sourceDebt.path("amountDue").decimalValue()).isEqualByComparingTo("6050.61");
        assertThat(debts).noneMatch(row -> row.path("apartmentId").asLong() == destination);
        long paymentId = sourceDebt.path("id").asLong();
        assertThat(api(200, "GET", "/api/residents/" + resident, manager, null)
                .path("apartmentId").asLong()).isEqualTo(source);

        var before = dashboard();
        assertThat(pay(source, campaign, new BigDecimal("2000.00"), 200).path("status").asText())
                .isEqualTo("NOP_MOT_PHAN");
        api(201, "POST", "/api/residents/" + resident + "/residency-events", manager,
                Map.of("changeType", "CHUYEN_CAN", "startDate", "2026-11-15", "apartmentId", destination));
        var day = LocalDate.of(2026, 11, 15);
        assertThat(residency.getPresence(source, day.minusDays(1)).members()).isEqualTo(1);
        assertThat(residency.getPresence(source, day)).isEqualTo(new ApartmentPresenceResponse(source, day, 0, 0, 0));
        assertThat(residency.getPresence(destination, day).members()).isEqualTo(1);
        var reloaded = api(200, "GET", "/api/payments/" + paymentId, login("ACCOUNTANT"), null);
        assertThat(reloaded.path("apartmentId").asLong()).isEqualTo(source);
        assertThat(reloaded.path("amountPaid").decimalValue()).isEqualByComparingTo("2000.00");
        assertThat(generate(campaign).path("generatedCount").asInt()).isZero();
        pay(destination, campaign, BigDecimal.ONE, 404);
        pay(source, campaign, new BigDecimal("4050.62"), 400);
        pay(source, campaign, new BigDecimal("0.011"), 400);
        assertThat(storedAmount(source, campaign)).isEqualByComparingTo("2000.00");

        assertThat(pay(source, campaign, new BigDecimal("4050.61"), 200).path("status").asText()).isEqualTo("DA_NOP");
        pay(source, campaign, BigDecimal.ONE, 400);
        assertThat(storedAmount(source, campaign)).isEqualByComparingTo("6050.61");
        var settled = api(200, "GET", "/api/payments?campaignId=" + campaign + "&apartmentId=" + source
                + "&status=DA_NOP", accountant, null);
        assertThat(settled.size()).isEqualTo(1);
        assertThat(settled.get(0).path("id").asLong()).isEqualTo(paymentId);
        assertThat(settled.get(0).path("amountPaid").decimalValue()).isEqualByComparingTo("6050.61");
        assertThat(api(200, "GET", "/api/payments?campaignId=" + campaign, accountant, null).size())
                .isEqualTo(debts.size());
        assertThat(api(200, "GET", "/api/residents/" + resident + "/residency-events", manager, null)
                .path("totalElements").asInt()).isEqualTo(2);
        assertThat(residency.getPresence(destination, day).members()).isEqualTo(1);
        var after = dashboard();
        assertThat(after.path("totalAmountPaid").decimalValue().subtract(before.path("totalAmountPaid").decimalValue()))
                .isEqualByComparingTo("6050.61");
        assertThat(after.path("unpaidPaymentCount").asLong()).isEqualTo(before.path("unpaidPaymentCount").asLong() - 1);
        api(400, "DELETE", "/api/fee-campaigns/" + campaign, accountant, null);
        api(401, "GET", "/api/payments/" + paymentId, null, null);
    }

    @Test
    void concurrentGenerationCreatesEachEligibleDebtExactlyOnce() throws Exception {
        long occupied = apartment("GEN", "OCCUPIED");
        long vacant = apartment("EMPTY", "VACANT");
        long campaign = campaign(feeType("BAT_BUOC", new BigDecimal("100.00")));
        long eligible = jdbc.sql("SELECT COUNT(*) FROM apartments WHERE status = 'OCCUPIED'")
                .query(Long.class).single();
        var generate = request("POST", "/api/fee-campaigns/" + campaign + "/generate-payments", accountant, Map.of()).build();

        var results = sendConcurrently(generate).stream().map(response -> json(200, response)).toList();
        assertThat(results).extracting(result -> result.path("generatedCount").asLong())
                .containsExactlyInAnyOrder(eligible, 0L, 0L, 0L, 0L, 0L);
        assertThat(results).extracting(result -> result.path("skippedCount").asLong())
                .containsExactlyInAnyOrder(0L, eligible, eligible, eligible, eligible, eligible);
        var rows = api(200, "GET", "/api/payments?campaignId=" + campaign, accountant, null).valueStream().toList();
        assertThat(rows).hasSize((int) eligible).allSatisfy(row -> {
            assertThat(row.path("amountPaid").decimalValue()).isEqualByComparingTo("0.00");
            assertThat(row.path("status").asText()).isEqualTo("CHUA_NOP");
        });
        assertThat(rows).extracting(row -> row.path("apartmentId").asLong()).doesNotHaveDuplicates().doesNotContain(vacant);
        assertThat(rows).filteredOn(row -> row.path("apartmentId").asLong() == occupied).singleElement()
                .satisfies(row -> assertThat(row.path("amountDue").decimalValue()).isEqualByComparingTo("6050.00"));
    }

    @Test
    void concurrentPaymentsCannotAcceptMoreThanTheRemainingDebt() throws Exception {
        long apartment = apartment("CAP", "OCCUPIED");
        long campaign = campaign(feeType("BAT_BUOC", new BigDecimal("100.00")));
        generate(campaign);

        var responses = concurrentPayments(apartment, campaign, new BigDecimal("4000.00"));
        assertThat(responses).filteredOn(response -> response.statusCode() == 200).hasSize(1);
        assertThat(responses).filteredOn(response -> response.statusCode() == 400).hasSize(5);
        assertThat(storedAmount(apartment, campaign)).isEqualByComparingTo("4000.00");
        var rows = api(200, "GET", "/api/payments?campaignId=" + campaign + "&apartmentId=" + apartment
                + "&status=NOP_MOT_PHAN", accountant, null);
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).path("amountDue").decimalValue()).isEqualByComparingTo("6050.00");
    }

    @Test
    void concurrentVoluntaryContributionsAccumulateInOneRecordAndReportTheTotal() throws Exception {
        long apartment = apartment("DONOR", "OCCUPIED");
        long campaign = campaign(feeType("TU_NGUYEN", BigDecimal.ZERO));
        api(400, "POST", "/api/fee-campaigns/" + campaign + "/generate-payments", accountant, Map.of());

        var responses = concurrentPayments(apartment, campaign, new BigDecimal("10.25"));
        var contributions = responses.stream().map(response -> json(200, response)).toList();
        assertThat(contributions).extracting(row -> row.path("amountPaid").decimalValue())
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactlyInAnyOrder(new BigDecimal("10.25"), new BigDecimal("20.50"), new BigDecimal("30.75"),
                        new BigDecimal("41.00"), new BigDecimal("51.25"), new BigDecimal("61.50"));
        long paymentId = contributions.get(0).path("id").asLong();
        assertThat(contributions).extracting(row -> row.path("id").asLong()).containsOnly(paymentId);
        var summary = api(200, "GET", "/api/statistics/contributions/" + campaign, login("ACCOUNTANT"), null);
        assertThat(summary.path("participatingApartments").asLong()).isEqualTo(1);
        assertThat(summary.path("totalCollected").decimalValue()).isEqualByComparingTo("61.50");
        assertThat(storedAmount(apartment, campaign)).isEqualByComparingTo("61.50");
        var rows = api(200, "GET", "/api/payments?campaignId=" + campaign + "&apartmentId=" + apartment,
                accountant, null);
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).path("status").asText()).isEqualTo("DA_NOP");
        assertThat(rows.get(0).path("amountDue").decimalValue()).isEqualByComparingTo("0.00");
    }

    private void insertAccount(String role) {
        String username = role + "-" + suffix;
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (:username, :password, 'Integration staff', :role, TRUE)
                """).param("username", username).param("password", passwords.encode(password)).param("role", role).update();
        users.add(username);
    }

    private String login(String role) throws Exception {
        return api(200, "POST", "/api/auth/login", null, Map.of("username", role + "-" + suffix, "password", password))
                .path("token").asText();
    }

    private long apartment(String label, String status) throws Exception {
        long id = api(201, "POST", "/api/apartments", manager, Map.of("apartmentCode", label + "-" + suffix,
                "floor", 10, "areaM2", new BigDecimal("60.50"), "status", status)).path("id").asLong();
        apartments.add(id);
        return id;
    }

    private long feeType(String category, BigDecimal price) throws Exception {
        long id = api(201, "POST", "/api/fee-types", admin, feeTypeBody(category, price)).path("id").asLong();
        feeTypes.add(id);
        return id;
    }

    private Map<String, Object> feeTypeBody(String category, BigDecimal price) {
        return Map.of("name", "Integration " + suffix, "category", category, "unitPrice", price);
    }

    private long campaign(long feeType) throws Exception {
        long id = api(201, "POST", "/api/fee-campaigns", accountant, Map.of("feeTypeId", feeType,
                "title", "Integration " + suffix, "billingYear", 2026, "billingMonth", 11, "startDate", "2026-11-01"))
                .path("id").asLong();
        campaigns.add(id);
        return id;
    }

    private JsonNode generate(long campaign) throws Exception {
        return api(200, "POST", "/api/fee-campaigns/" + campaign + "/generate-payments", accountant, Map.of());
    }

    private JsonNode pay(long apartment, long campaign, BigDecimal amount, int expected) throws Exception {
        return api(expected, "POST", "/api/payments/pay", accountant, paymentBody(apartment, campaign, amount));
    }

    private Map<String, Object> paymentBody(long apartment, long campaign, BigDecimal amount) {
        return Map.of("apartmentId", apartment, "campaignId", campaign, "amountPaid", amount, "payerName", "Test payer");
    }

    private List<HttpResponse<String>> concurrentPayments(long apartment, long campaign, BigDecimal amount) {
        var payment = request("POST", "/api/payments/pay", accountant, paymentBody(apartment, campaign, amount)).build();
        return sendConcurrently(payment);
    }

    private List<HttpResponse<String>> sendConcurrently(HttpRequest request) {
        var inFlight = IntStream.range(0, 6).mapToObj(index -> http.sendAsync(request, HttpResponse.BodyHandlers.ofString()))
                .toList();
        return inFlight.stream().map(CompletableFuture::join).toList();
    }

    private BigDecimal storedAmount(long apartment, long campaign) {
        return jdbc.sql("SELECT amount_paid FROM payments WHERE apartment_id = :apartment AND campaign_id = :campaign")
                .param("apartment", apartment).param("campaign", campaign).query(BigDecimal.class).single();
    }

    private JsonNode dashboard() throws Exception {
        return api(200, "GET", "/api/statistics/dashboard", accountant, null);
    }

    private JsonNode api(int code, String method, String path, String token, Map<String, Object> body) throws Exception {
        return json(code, send(request(method, path, token, body).build()));
    }

    private HttpRequest.Builder request(String method, String path, String token, Map<String, Object> body) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(12));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        return builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(int code, HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(code);
        if (response.body() == null || response.body().isBlank()) {
            return mapper.nullNode();
        }
        return mapper.readTree(response.body());
    }
}
