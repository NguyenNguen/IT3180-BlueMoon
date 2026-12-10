package com.bluemoon.statistic;

import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.service.ResidencyEventService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@AutoConfigureMockMvc
@Import(StatisticFlowTests.FixedTime.class)
@EnabledIfEnvironmentVariable(named = "BLUEMOON_FLOW_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class StatisticFlowTests {

    private static final String STATS = "/api/statistics";
    private static final LocalDate TODAY = LocalDate.of(2027, 7, 15);
    private static final String PERIOD = "year=2027&month=7";
    private static final String DASHBOARD = "/dashboard?" + PERIOD;

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        @Primary
        Clock fixedStatisticClock() {
            ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
            return Clock.fixed(TODAY.atTime(10, 0).atZone(zone).toInstant(), zone);
        }
    }

    @LocalServerPort private int port;
    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder encoder;
    @Autowired private ResidencyEventService residency;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> feeTypes = new ArrayList<>();
    private final List<Long> campaigns = new ArrayList<>();
    private final List<String> accounts = new ArrayList<>();
    private String admin;
    private String manager;
    private String accountant;

    @BeforeEach
    void authenticateRoles() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BLUEMOON_FLOW_TEST_DB"));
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
            jdbc.sql("DELETE FROM utility_bills WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("""
                    DELETE a FROM residency_absences a
                    JOIN residency_logs l ON l.id = a.departure_log_id
                    WHERE l.apartment_id IN (:ids)
                    """).param("ids", apartments).update();
            jdbc.sql("DELETE FROM residency_logs WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("DELETE FROM residency_memberships WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("DELETE FROM apartments WHERE id IN (:ids)").param("ids", apartments).update();
        }
        if (!accounts.isEmpty()) {
            jdbc.sql("DELETE FROM users WHERE username IN (:names)").param("names", accounts).update();
        }
    }

    @Test
    void dashboardAgreesWithEffectiveAbsenceWhileKeepingTheProfileCounts() throws Exception {
        var baseline = stats("/dashboard");
        long initialAbsent = baseline.path("absentResidents").asLong();
        // The seeded legacy profile belongs to activeResidents, but has no confirmed absence interval.
        assertThat(initialAbsent).isZero();
        assertThat(baseline.path("activeResidents").asLong()).isEqualTo(
                baseline.path("permanentResidents").asLong() + baseline.path("temporaryResidents").asLong() + 1);
        var legacy = send(200, "GET", "/api/residents/7/residency-events", manager, null).path("items").get(0);
        assertThat(legacy.path("legacyAbsence").asBoolean()).isTrue();
        assertThatThrownBy(() -> residency.getPresence(3L, TODAY)).isInstanceOf(DuplicateResourceException.class);

        long apartment = createApartment("R", 60);
        long permanent = admit(apartment, "THUONG_TRU");
        long temporary = admit(apartment, "TAM_TRU");
        var admitted = stats("/dashboard");
        assertThat(admitted.path("activeResidents").asLong()).isEqualTo(baseline.path("activeResidents").asLong() + 2);
        for (String metric : List.of("permanentResidents", "temporaryResidents")) {
            assertThat(admitted.path(metric).asLong()).isEqualTo(baseline.path(metric).asLong() + 1);
        }
        assertCounters(admitted, initialAbsent);

        LocalDate departure = TODAY.minusDays(2);
        record(permanent, Map.of("changeType", "TAM_VANG", "startDate", departure.toString(),
                "expectedReturnDate", TODAY.minusDays(1).toString()));
        assertCounters(admitted, initialAbsent + 1);
        assertPresence(apartment, departure.minusDays(1), 0);
        assertPresence(apartment, departure, 1);
        assertPresence(apartment, TODAY, 1);

        record(permanent, Map.of("changeType", "QUAY_VE", "startDate", TODAY.toString()));
        assertCounters(admitted, initialAbsent);
        assertPresence(apartment, TODAY.minusDays(1), 1);
        assertPresence(apartment, TODAY, 0);

        LocalDate futureDeparture = TODAY.plusDays(2);
        LocalDate futureReturn = TODAY.plusDays(4);
        record(temporary, Map.of("changeType", "TAM_VANG", "startDate", futureDeparture.toString()));
        assertCounters(admitted, initialAbsent);
        record(temporary, Map.of("changeType", "QUAY_VE", "startDate", futureReturn.toString()));
        assertCounters(admitted, initialAbsent);
        assertPresence(apartment, futureDeparture.minusDays(1), 0);
        assertPresence(apartment, futureDeparture, 1);
        assertPresence(apartment, futureReturn.minusDays(1), 1);
        assertPresence(apartment, futureReturn, 0);
    }

    @Test
    void reconcilesAllSixStatisticsEndpointsWithApiTransactions() throws Exception {
        var before = stats("/dashboard");
        long first = createApartment("A", 80);
        long second = createApartment("B", 50);
        registerVehicle(second, "XE_MAY", "M");
        registerVehicle(second, "O_TO", "C");

        long mandatory = generate("BAT_BUOC", 5000, null);
        long parking = generate("GUI_XE", 10000, "O_TO");
        long utilityFee = generate("TIEN_ICH", 30000, null);
        long donations = createCampaign(createFeeType("TU_NGUYEN", 0, null), 7);
        long annualDonations = createCampaign(createFeeType("TU_NGUYEN", 0, null), null);
        pay(first, mandatory, 400000);
        pay(second, mandatory, 100000);
        pay(second, donations, 250000);
        pay(first, annualDonations, 40000);

        long electricity = createBill(second, "DIEN", 7, 900000);
        createBill(second, "NUOC", 7, 120000);
        createBill(second, "INTERNET", 6, 50000);
        send(200, "PUT", "/api/utility-bills/" + electricity + "/pay", accountant, null);

        var mandatoryRows = payments(mandatory);
        var parkingRows = payments(parking);
        var utilityFeeRows = payments(utilityFee);
        var donationRows = payments(donations);
        var periodRows = Stream.of(mandatoryRows, parkingRows, utilityFeeRows, donationRows).flatMap(List::stream).toList();
        var overdueCount = periodRows.stream().filter(row -> !"DA_NOP".equals(row.path("status").asText())).count();

        var period = stats(DASHBOARD);
        assertThat(period.path("billingMonth").asInt()).isEqualTo(7);
        assertThat(period.path("billingYear").asInt()).isEqualTo(2027);
        assertAmount(period, "totalAmountDue", sum(periodRows, "amountDue"));
        assertAmount(period, "currentMonthAmountDue", sum(periodRows, "amountDue"));
        assertAmount(period, "totalAmountPaid", sum(periodRows, "amountPaid"));
        assertAmount(period, "currentMonthAmountPaid", BigDecimal.valueOf(750000));
        assertThat(period.path("unpaidPaymentCount").asLong()).isEqualTo(overdueCount);
        assertThat(period.path("currentMonthUnpaidCount").asLong()).isEqualTo(overdueCount);
        assertAmount(period, "utilityTotalAmount", BigDecimal.valueOf(1020000));
        assertAmount(period, "utilityPaidAmount", BigDecimal.valueOf(900000));
        assertAmount(period, "utilityUnpaidAmount", BigDecimal.valueOf(120000));
        assertThat(period.path("utilityUnpaidCount").asLong()).isEqualTo(1);

        var annual = stats("/dashboard?year=2027");
        assertAmount(annual, "totalAmountPaid", BigDecimal.valueOf(790000));
        assertAmount(annual, "currentMonthAmountPaid", BigDecimal.valueOf(750000));
        assertAmount(annual, "utilityTotalAmount", BigDecimal.valueOf(1070000));
        var overall = stats("/dashboard");
        assertAmount(overall, "totalAmountPaid", before.path("totalAmountPaid").decimalValue().add(BigDecimal.valueOf(790000)));
        assertAmount(overall, "currentMonthAmountPaid", BigDecimal.valueOf(750000));

        var debt = stats("/debts?" + PERIOD);
        var debtRows = Stream.concat(debt.path("completedItems").valueStream(), debt.path("debtItems").valueStream()).toList();
        var expectedFeeRows = Stream.concat(mandatoryRows.stream(), parkingRows.stream()).toList();
        assertThat(debtRows).extracting(row -> row.path("paymentId").asLong())
                .containsExactlyInAnyOrderElementsOf(expectedFeeRows.stream().map(row -> row.path("id").asLong()).toList());
        assertThat(debt.path("totalRecords").asInt()).isEqualTo(expectedFeeRows.size());
        assertThat(debt.path("paidCount").asLong()).isEqualTo(1);
        assertThat(debt.path("partialCount").asLong()).isEqualTo(1);
        assertThat(debt.path("unpaidCount").asLong()).isEqualTo(expectedFeeRows.size() - 2L);
        assertAmount(debt, "totalAmountDue", sum(expectedFeeRows, "amountDue"));
        assertAmount(debt, "totalAmountPaid", BigDecimal.valueOf(500000));
        assertAmount(debt, "totalRemaining", sum(debtRows, "amountRemaining"));
        assertAmount(debt, "collectionRate", BigDecimal.valueOf(50000000)
                .divide(sum(expectedFeeRows, "amountDue"), 2, RoundingMode.HALF_UP));
        var byApartmentAndMonth = stats("/debts?month=7&status=UNPAID&apartmentCode=B-" + suffix);
        assertThat(byApartmentAndMonth.path("totalRecords").asLong()).isEqualTo(2);
        assertAmount(byApartmentAndMonth, "totalRemaining", BigDecimal.valueOf(160000));

        var donation = stats("/contributions/" + donations);
        assertThat(donation.path("participatingApartments").asLong()).isEqualTo(1);
        assertThat(donation.path("details").get(0).path("apartmentId").asLong()).isEqualTo(second);
        assertAmount(donation, "totalCollected", sum(donationRows, "amountPaid"));
        assertAmount(donation, "totalCollected", sum(donation.path("details").valueStream().toList(), "amountPaid"));
        var allDonations = stats("/contributions?year=2027").valueStream().toList();
        assertThat(allDonations).extracting(row -> row.path("campaignId").asLong())
                .containsExactlyInAnyOrder(donations, annualDonations);
        assertThat(sum(allDonations, "totalCollected")).isEqualByComparingTo("290000");
        assertThat(stats("/contributions?year=2025").size()).isZero();

        var utilities = stats("/utilities?month=7");
        assertThat(utilities.path("totalBills").asLong()).isEqualTo(2);
        assertThat(utilities.path("paidBills").asLong()).isEqualTo(1);
        assertThat(utilities.path("unpaidBills").asLong()).isEqualTo(1);
        assertAmount(utilities, "totalAmount", sum(utilities.path("items").valueStream().toList(), "amount"));
        var breakdown = utilities.path("byType").valueStream().toList();
        for (String field : List.of("totalAmount", "paidAmount", "unpaidAmount")) {
            assertAmount(utilities, field, sum(breakdown, field));
        }
        assertAmount(utilities, "paidAmount", BigDecimal.valueOf(900000));
        assertAmount(utilities, "unpaidAmount", BigDecimal.valueOf(120000));
        var paidElectricity = stats("/utilities?" + PERIOD + "&utilityType=DIEN&status=DA_NOP");
        assertThat(paidElectricity.path("items").size()).isEqualTo(1);
        assertThat(paidElectricity.path("items").get(0).path("id").asLong()).isEqualTo(electricity);

        var apartment = stats("/apartments/" + second);
        assertThat(apartment.path("activeMotorbikeCount").asLong()).isEqualTo(1);
        assertThat(apartment.path("activeCarCount").asLong()).isEqualTo(1);
        assertThat(apartment.path("unpaidFees").valueStream().map(row -> row.path("campaignId").asLong()).toList())
                .containsExactlyInAnyOrder(mandatory, parking);
        assertThat(apartment.path("unpaidUtilities").size()).isEqualTo(2);
        assertAmount(apartment, "totalFeeDebt", BigDecimal.valueOf(160000));
        assertAmount(apartment, "totalFeeDebt", sum(apartment.path("unpaidFees").valueStream().toList(), "amountRemaining"));
        assertAmount(apartment, "totalUtilityDebt", sum(apartment.path("unpaidUtilities").valueStream().toList(), "amount"));
        assertAmount(apartment, "totalUtilityDebt", BigDecimal.valueOf(170000));
        assertAmount(apartment, "totalVoluntaryContributed",
                sum(apartment.path("voluntaryContributions").valueStream().toList(), "amountPaid"));
        assertAmount(apartment, "totalVoluntaryContributed", BigDecimal.valueOf(250000));

        for (String path : List.of(DASHBOARD, "/debts?" + PERIOD, "/contributions?year=2027",
                "/contributions/" + donations, "/utilities?" + PERIOD, "/apartments/" + second)) {
            send(401, "GET", STATS + path, null, null);
            mvc.perform(get(STATS + path).with(user("outside-statistics").roles("VISITOR"))).andExpect(status().isForbidden());
            send(200, "GET", STATS + path, manager, null);
            send(200, "GET", STATS + path, admin, null);
        }
        for (String path : List.of("/dashboard?month=7", "/dashboard?year=2027&month=13", "/debts?status=UNKNOWN",
                "/debts?campaignId=" + donations, "/debts?campaignId=" + utilityFee,
                "/contributions/" + mandatory, "/utilities?month=0", "/utilities?year=1999")) {
            send(400, "GET", STATS + path, accountant, null);
        }
        for (String path : List.of("/debts?campaignId=", "/contributions/", "/apartments/")) {
            send(404, "GET", STATS + path + Long.MAX_VALUE, accountant, null);
        }
    }

    private void assertCounters(JsonNode admitted, long absent) throws Exception {
        var dashboard = stats("/dashboard");
        assertThat(dashboard.path("absentResidents").asLong()).isEqualTo(absent);
        for (String metric : List.of("totalResidents", "activeResidents", "permanentResidents", "temporaryResidents")) {
            assertThat(dashboard.path(metric)).as(metric).isEqualTo(admitted.path(metric));
        }
    }

    private void assertPresence(long apartment, LocalDate day, long absent) {
        assertThat(residency.getPresence(apartment, day))
                .isEqualTo(new ApartmentPresenceResponse(apartment, day, 2, 2 - absent, absent));
    }

    private long admit(long apartment, String type) throws Exception {
        return send(201, "POST", "/api/residents", manager, Map.of(
                "apartmentId", apartment, "fullName", "Test " + type,
                "residencyStatus", type, "startDate", TODAY.minusDays(15).toString())).path("id").asLong();
    }

    private void record(long resident, Map<String, ?> event) throws Exception {
        send(201, "POST", "/api/residents/" + resident + "/residency-events", manager, event);
    }

    private long createApartment(String label, long area) throws Exception {
        long id = send(201, "POST", "/api/apartments", manager, Map.of(
                "apartmentCode", label + "-" + suffix, "floor", 14, "areaM2", area)).path("id").asLong();
        apartments.add(id);
        return id;
    }

    private void registerVehicle(long apartment, String type, String label) throws Exception {
        send(201, "POST", "/api/vehicles", accountant, Map.of(
                "apartmentId", apartment, "vehicleType", type, "licensePlate", label + "-" + suffix));
    }

    private long generate(String category, long price, String vehicleType) throws Exception {
        long campaign = createCampaign(createFeeType(category, price, vehicleType), 7);
        send(200, "POST", "/api/fee-campaigns/" + campaign + "/generate-payments", accountant, null);
        return campaign;
    }

    private long createFeeType(String category, long price, String vehicleType) throws Exception {
        var body = new LinkedHashMap<String, Object>(Map.of(
                "name", category + "-" + suffix + "-" + feeTypes.size(), "category", category, "unitPrice", price));
        if (vehicleType != null) body.put("parkingVehicleType", vehicleType);
        long id = send(201, "POST", "/api/fee-types", admin, body).path("id").asLong();
        feeTypes.add(id);
        return id;
    }

    private long createCampaign(long type, Integer month) throws Exception {
        var body = new LinkedHashMap<String, Object>(Map.of("feeTypeId", type, "title", "Test " + suffix,
                "billingYear", 2027, "startDate", "2027-07-01"));
        if (month != null) body.put("billingMonth", month);
        long id = send(201, "POST", "/api/fee-campaigns", manager, body).path("id").asLong();
        campaigns.add(id);
        return id;
    }

    private void pay(long apartment, long campaign, long amount) throws Exception {
        send(200, "POST", "/api/payments/pay", accountant, Map.of("apartmentId", apartment,
                "campaignId", campaign, "amountPaid", amount, "payerName", "Test payment"));
    }

    private long createBill(long apartment, String type, int month, long amount) throws Exception {
        return send(201, "POST", "/api/utility-bills", accountant, Map.of("apartmentId", apartment,
                "utilityType", type, "billingMonth", month, "billingYear", 2027, "amount", amount)).path("id").asLong();
    }

    private List<JsonNode> payments(long campaign) throws Exception {
        return send(200, "GET", "/api/payments?campaignId=" + campaign, accountant, null).valueStream().toList();
    }

    private JsonNode stats(String path) throws Exception {
        return send(200, "GET", STATS + path, accountant, null);
    }

    private BigDecimal sum(List<JsonNode> rows, String field) {
        return rows.stream().map(row -> row.path(field).decimalValue()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void assertAmount(JsonNode row, String field, BigDecimal amount) {
        assertThat(row.path(field).isNumber()).as(field).isTrue();
        assertThat(row.path(field).decimalValue()).as(field).isEqualByComparingTo(amount);
    }

    private String login(String role) throws Exception {
        String username = role + "-" + suffix;
        String password = UUID.randomUUID().toString();
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (?, ?, 'Statistics tester', ?, TRUE)
                """).params(username, encoder.encode(password), role).update();
        accounts.add(username);
        return send(200, "POST", "/api/auth/login", null, Map.of("username", username, "password", password))
                .path("token").asText();
    }

    private JsonNode send(int expected, String method, String path, String token, Map<String, ?> body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if ("POST".equals(method) && "/api/residents".equals(path)) {
            request.header("Idempotency-Key", UUID.randomUUID().toString());
        }
        if (body != null) request.header("Content-Type", "application/json");
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
        var response = http.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(expected);
        return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
    }
}
