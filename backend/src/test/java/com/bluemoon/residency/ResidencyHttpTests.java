package com.bluemoon.residency;

import com.bluemoon.security.CustomUserDetailsService;
import com.bluemoon.security.JwtService;
import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.service.ResidencyEventService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@EnabledIfEnvironmentVariable(named = "BE1_RESIDENCE_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class ResidencyHttpTests {

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private CustomUserDetailsService userDetails;
    @Autowired private JwtService jwt;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ResidencyEventService events;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private boolean fixtureInserted;

    @BeforeEach
    void insertFixture() {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_RESIDENCE_TEST_DB"));
        jdbc.sql("INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES (42, '1002', 10, 70.50)")
                .update();
        fixtureInserted = true;
        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, cccd, relationship_to_owner, residency_status, move_in_date)
                VALUES (81, 42, 'Resident A', '000000000081', 'Con', 'TAM_TRU', '2026-11-01'),
                       (82, 42, 'Resident B', NULL, 'Chủ hộ', 'THUONG_TRU', '2026-11-01')
                """).update();
        jdbc.sql("""
                INSERT INTO residency_memberships (resident_id, apartment_id, start_date)
                SELECT id, apartment_id, move_in_date FROM residents WHERE apartment_id = 42
                """).update();
    }

    @AfterEach
    void removeFixture() {
        if (fixtureInserted) {
            jdbc.sql("""
                    DELETE a FROM residency_absences a
                    JOIN residency_logs departure ON departure.id = a.departure_log_id
                    JOIN residents r ON r.id = departure.resident_id
                    WHERE r.apartment_id = 42
                    """).update();
            jdbc.sql("DELETE FROM residency_logs WHERE apartment_id = 42").update();
            jdbc.sql("DELETE FROM residency_memberships WHERE apartment_id = 42").update();
            jdbc.sql("DELETE FROM apartments WHERE id = 42").update();
        }
    }

    @Test
    void accountantCanLookUpExactCodeAndOnlyReceivesBillingFields() throws Exception {
        var response = request("GET", "/api/apartments?apartmentCode=1002&page=0&size=20", "ketoan1", null);
        assertThat(response.statusCode()).isEqualTo(200);
        var page = mapper.readTree(response.body());
        assertThat(page.get("totalElements").asInt()).isEqualTo(1);
        var apartment = page.get("items").get(0);
        assertThat(apartment.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(apartment.get("id").asLong()).isEqualTo(42);
        assertThat(apartment.get("apartmentCode").asText()).isEqualTo("1002");
        assertThat(apartment.get("areaM2").decimalValue()).isEqualByComparingTo(new BigDecimal("70.50"));

        var noMatch = request("GET", "/api/apartments?apartmentCode=100", "ketoan1", null);
        assertThat(noMatch.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(noMatch.body()).get("items").isEmpty()).isTrue();
        assertError(400, request("GET", "/api/apartments?size=101", "ketoan1", null));
    }

    @Test
    void filterChainRejectsMissingAndDisabledUsersAndEnforcesD2Roles() throws Exception {
        assertError(401, request("GET", "/api/apartments", null, null));
        assertError(401, request("GET", "/api/apartments", "pending_user", null));
        assertError(401, request("PATCH", "/api/residents/81", null, "{\"fullName\":\"Edited\"}"));
        assertThat(request("GET", "/api/apartments", "manager1", null).statusCode()).isEqualTo(200);
        assertError(403, request("GET", "/api/apartments", "admin", null));
        assertError(403, request("GET", "/api/residents/81", "ketoan1", null));
        assertError(403, request("GET", "/api/residents?apartmentId=42", "admin", null));
        assertError(403, request("PATCH", "/api/residents/81", "ketoan1", "{\"fullName\":\"Edited\"}"));
        assertError(403, request("POST", "/api/residents/81/residency-events", "admin",
                "{\"changeType\":\"TAM_VANG\",\"startDate\":\"2026-11-10\"}"));
    }

    @Test
    void managerReadsAndEditsOnlyTheApprovedProfileFields() throws Exception {
        var list = request("GET", "/api/residents?apartmentId=42", "manager1", null);
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(list.body()).get("totalElements").asInt()).isEqualTo(2);
        var profile = request("GET", "/api/residents/81", "manager1", null);
        assertThat(profile.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(profile.body()).propertyNames())
                .containsExactlyInAnyOrder("id", "apartmentId", "fullName", "dateOfBirth");

        var edited = request("PATCH", "/api/residents/81", "manager1",
                """
                {"fullName":"Edited","dateOfBirth":"2000-02-01","id":82,"apartmentId":3,
                 "relationshipToOwner":"Chủ hộ","residencyStatus":"DA_CHUYEN_DI"}
                """);
        assertThat(edited.statusCode()).isEqualTo(200);
        var body = mapper.readTree(edited.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("id", "apartmentId", "fullName", "dateOfBirth");
        assertThat(body.get("id").asLong()).isEqualTo(81);
        assertThat(body.get("apartmentId").asLong()).isEqualTo(42);
        assertThat(body.get("fullName").asText()).isEqualTo("Edited");
        assertThat(body.get("dateOfBirth").asText()).isEqualTo("2000-02-01");
        assertError(400, request("PATCH", "/api/residents/81", "manager1", "{\"cccd\":\"999\"}"));
        assertThat(jdbc.sql("SELECT cccd FROM residents WHERE id = 81").query(String.class).single())
                .isEqualTo("000000000081");
        assertThat(jdbc.sql("SELECT residency_status FROM residents WHERE id = 81").query(String.class).single())
                .isEqualTo("TAM_TRU");
        assertThat(jdbc.sql("SELECT relationship_to_owner FROM residents WHERE id = 81").query(String.class).single())
                .isEqualTo("Con");

        assertError(400, request("GET", "/api/residents", "manager1", null));
        assertError(400, request("GET", "/api/residents/0", "manager1", null));
        assertError(404, request("GET", "/api/residents/999", "manager1", null));
        assertError(404, request("GET", "/api/residents?apartmentId=999", "manager1", null));
        assertError(404, request("PATCH", "/api/residents/999", "manager1", "{\"fullName\":\"Missing\"}"));
    }

    @Test
    void loginTokenRespectsResidencyPermissionsAfterApprovalAndLock() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String admin = "admin-" + suffix;
        String manager = "manager-" + suffix;
        String accountant = "accountant-" + suffix;
        String password = UUID.randomUUID().toString();
        String residents = "/api/residents?apartmentId=42";

        try {
            insertActiveAccount(admin, password, "ADMIN");
            insertActiveAccount(accountant, password, "ACCOUNTANT");
            String adminToken = loginToken(admin, password);

            var registered = requestWithToken("POST", "/api/auth/register", null,
                    mapper.writeValueAsString(Map.of(
                            "username", manager, "password", password, "fullName", "Residence manager")));
            assertThat(registered.statusCode()).isEqualTo(202);
            assertThat(mapper.readTree(registered.body()).get("username").asText()).isEqualTo(manager);
            assertError(401, login(manager, password));

            long userId = jdbc.sql("SELECT id FROM users WHERE username = :username")
                    .param("username", manager).query(Long.class).single();
            String adminUserPath = "/api/admin/users/" + userId;
            assertThat(requestWithToken("POST", adminUserPath + "/approval", adminToken, "{\"role\":\"MANAGER\"}")
                    .statusCode()).isEqualTo(204);

            String managerToken = loginToken(manager, password);
            var response = requestWithToken("GET", residents, managerToken, null);
            assertThat(response.statusCode()).isEqualTo(200);
            var page = mapper.readTree(response.body());
            assertThat(page.get("totalElements").asInt()).isEqualTo(2);
            var profiles = page.get("items");
            assertThat(profiles.size()).isEqualTo(2);
            assertThat(profiles.get(0).get("id").asLong()).isEqualTo(81);
            assertThat(profiles.get(1).get("id").asLong()).isEqualTo(82);
            for (var profile : profiles) {
                assertThat(profile.propertyNames()).containsExactlyInAnyOrder("id", "apartmentId", "fullName", "dateOfBirth");
                assertThat(profile.get("apartmentId").asLong()).isEqualTo(42);
            }

            String accountantToken = loginToken(accountant, password);
            var summaries = mapper.readTree(requestWithToken("GET", residents, accountantToken, null).body()).get("items");
            assertThat(summaries.size()).isEqualTo(2);
            for (var summary : summaries) {
                assertThat(summary.propertyNames()).containsExactlyInAnyOrder("id", "apartmentId", "fullName");
            }

            assertThat(requestWithToken("POST", adminUserPath + "/lock", adminToken, null).statusCode()).isEqualTo(204);
            assertError(401, requestWithToken("GET", residents, managerToken, null));
        } finally {
            jdbc.sql("DELETE FROM users WHERE username IN (:admin, :manager, :accountant)")
                    .params(Map.of("admin", admin, "manager", manager, "accountant", accountant)).update();
        }
    }

    @Test
    void managerRecordsDepartureAndReturnAndBe3ReadsTheirEffectiveDates() throws Exception {
        String path = "/api/residents/81/residency-events";
        String departure = """
                {"changeType":"TAM_VANG","startDate":"2026-11-10","expectedReturnDate":"2026-11-11"}
                """;
        String arrival = "{\"changeType\":\"QUAY_VE\",\"startDate\":\"2026-11-15\"}";
        var departed = request("POST", path, "manager1", departure);
        assertThat(departed.statusCode()).isEqualTo(201);
        var payload = mapper.readTree(departed.body());
        assertThat(payload.get("changeType").asText()).isEqualTo("TAM_VANG");
        assertThat(payload.get("expectedReturnDate").asText()).isEqualTo("2026-11-11");
        assertThat(payload.get("endDate") == null || payload.get("endDate").isNull()).isTrue();
        assertError(409, request("POST", path, "manager1", departure));
        assertError(400, request("POST", path, "manager1",
                "{\"changeType\":\"QUAY_VE\",\"startDate\":\"2026-11-09\"}"));
        assertError(404, request("POST", "/api/residents/999/residency-events", "manager1", departure));

        var returned = request("POST", path, "manager1", arrival);
        assertThat(returned.statusCode()).isEqualTo(201);
        assertThat(mapper.readTree(returned.body()).get("startDate").asText()).isEqualTo("2026-11-15");
        assertError(409, request("POST", path, "manager1", arrival));
        assertThat(events.listEvents(81L, Pageable.unpaged()).items()).hasSize(2);
        assertPresence(9, 2, 0);
        assertPresence(10, 1, 1);
        assertPresence(12, 1, 1);
        assertPresence(15, 2, 0);
    }

    @Test
    void managerCanReadAndPatchApartmentAndReadHistoryWhileAccountantOnlyReadsSummaries() throws Exception {
        assertError(403, request("POST", "/api/apartments", "admin", "{}"));
        assertError(403, request("GET", "/api/apartments/42", "admin", null));
        assertError(403, request("PATCH", "/api/apartments/42", "ketoan1", "{}"));
        assertError(403, request("POST", "/api/residents", "ketoan1", "{}"));
        assertError(403, request("GET", "/api/residents/81/residency-events", "admin", null));
        // ACCOUNTANT chỉ đọc bản rút gọn
        var apartmentSummary = request("GET", "/api/apartments/42", "ketoan1", null);
        assertThat(apartmentSummary.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(apartmentSummary.body()).propertyNames())
                .containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(request("GET", "/api/residents/81/residency-events", "ketoan1", null).statusCode()).isEqualTo(200);
        assertThat(request("GET", "/api/apartments/42", "manager1", null).statusCode()).isEqualTo(200);
        assertThat(request("PATCH", "/api/apartments/42", "manager1", "{\"floor\":11}").statusCode()).isEqualTo(200);
        assertThat(request("GET", "/api/residents/81/residency-events", "manager1", null).statusCode()).isEqualTo(200);
        assertThat(events.listEvents(81L, Pageable.unpaged()).items()).isEmpty();
    }

    private void assertPresence(int day, long present, long absent) {
        LocalDate date = LocalDate.of(2026, 11, day);
        assertThat(events.getPresence(42L, date)).isEqualTo(new ApartmentPresenceResponse(42L, date, 2, present, absent));
    }

    private void assertError(int status, HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(mapper.readTree(response.body()).get("status").asInt()).isEqualTo(status);
    }

    private void insertActiveAccount(String username, String password, String role) {
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (:username, :hash, :fullName, :role, TRUE)
                """).params(Map.of("username", username, "hash", passwordEncoder.encode(password),
                "fullName", username, "role", role)).update();
    }

    private HttpResponse<String> login(String username, String password) throws IOException, InterruptedException {
        return requestWithToken("POST", "/api/auth/login", null,
                mapper.writeValueAsString(Map.of("username", username, "password", password)));
    }

    private String loginToken(String username, String password) throws IOException, InterruptedException {
        var response = login(username, password);
        assertThat(response.statusCode()).isEqualTo(200);
        String token = mapper.readTree(response.body()).get("token").asText();
        assertThat(token).isNotBlank();
        return token;
    }

    private HttpResponse<String> request(String method, String path, String username, String body)
            throws IOException, InterruptedException {
        String token = username == null ? null : jwt.generateToken(userDetails.loadUserByUsername(username));
        return requestWithToken(method, path, token, body);
    }

    private HttpResponse<String> requestWithToken(String method, String path, String token, String body)
            throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return http.send(request.method(method,
                        body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
