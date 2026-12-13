package com.bluemoon.residency;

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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@EnabledIfEnvironmentVariable(named = "BE1_RESIDENCE_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class ResidencyLifecycleHttpTests {

    private static final String APARTMENTS = "/api/apartments";
    private static final String RESIDENTS = "/api/residents";
    private static final String EVENTS = "/residency-events";
    private static final String CCCD = "890000000021";

    @LocalServerPort private int port;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private PasswordEncoder passwords;
    @Autowired private ResidencyEventService residency;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String suffix = UUID.randomUUID().toString().substring(0, 12);
    private final String password = UUID.randomUUID().toString();
    private final List<Long> apartments = new ArrayList<>();
    private final List<String> accounts = new ArrayList<>();
    private String admin;
    private String manager;
    private long managerId;

    @BeforeEach
    void approveManagerThroughHttp() throws Exception {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_RESIDENCE_TEST_DB"));
        String adminName = "admin-" + suffix;
        accounts.add(adminName);
        jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role, is_active)
                VALUES (:name, :hash, 'Test admin', 'ADMIN', TRUE)
                """).param("name", adminName).param("hash", passwords.encode(password)).update();
        admin = login(adminName);
        managerId = registerAndApprove("manager-" + suffix, "MANAGER");
        manager = login("manager-" + suffix);
    }

    @AfterEach
    void removeTestData() {
        if (!apartments.isEmpty()) {
            jdbc.sql("""
                    DELETE a FROM residency_absences a
                    JOIN residency_logs l ON l.id = a.departure_log_id
                    WHERE l.apartment_id IN (:ids) OR l.destination_apartment_id IN (:ids)
                    """).param("ids", apartments).update();
            jdbc.sql("DELETE FROM residency_logs WHERE apartment_id IN (:ids) OR destination_apartment_id IN (:ids)")
                    .param("ids", apartments).update();
            jdbc.sql("DELETE FROM residency_memberships WHERE apartment_id IN (:ids)").param("ids", apartments).update();
            jdbc.sql("DELETE FROM apartments WHERE id IN (:ids)").param("ids", apartments).update();
        }
        if (!accounts.isEmpty()) {
            jdbc.sql("DELETE FROM users WHERE username IN (:accounts)").param("accounts", accounts).update();
        }
    }

    @Test
    void registeredManagerCompletesApartmentResidentAndTransferFlow() throws Exception {
        long a = createApartment("A");
        long b = createApartment("B");
        var apartment = json(200, send("PATCH", APARTMENTS + "/" + a, manager,
                """
                {"floor":30,"apartmentType":"PENTHOUSE","ownerName":"Test owner updated","status":"VACANT"}
                """));
        assertThat(apartment.path("floor").asInt()).isEqualTo(30);
        assertThat(apartment.path("apartmentType").asText()).isEqualTo("PENTHOUSE");
        assertThat(apartment.path("ownerPhone").asText()).isEqualTo("0900000001");
        assertThat(get(APARTMENTS + "?apartmentCode=A-" + suffix, manager).path("items").get(0)).isEqualTo(apartment);

        long id = intake(a, "THUONG_TRU", CCCD);
        String path = RESIDENTS + "/" + id;
        assertThat(get(path + EVENTS, manager).path("items").get(0).path("changeType").asText()).isEqualTo("CHUYEN_DEN");
        var profile = json(200, send("PATCH", path + "/details", manager,
                """
                {"fullName":"Updated resident","gender":"NU","phone":"0900000002","cccd":"890000000022",
                 "relationshipToOwner":"Con","dateOfBirth":"2000-02-02"}
                """));
        assertBasicFields(profile);
        assertThat(profile.path("fullName").asText()).isEqualTo("Updated resident");
        var details = get(path + "/details", manager);
        assertThat(details.path("cccd").asText()).isEqualTo("890000000022");
        assertThat(details.path("relationshipToOwner").asText()).isEqualTo("Con");
        assertThat(details.path("gender").asText()).isEqualTo("NU");
        assertThat(details.path("phone").asText()).isEqualTo("0900000002");
        json(400, send("PATCH", path + "/details", manager,
                mapper.writeValueAsString(Map.of("apartmentId", b, "moveOutDate", "2026-11-03"))));
        assertThat(get(path, manager).path("apartmentId").asLong()).isEqualTo(a);

        assertPresence(a, 1, 0, 0);
        assertPresence(a, 9, 1, 0);
        json(201, event(id, "TAM_VANG", 10, Map.of("expectedReturnDate", "2026-11-11")));
        assertThat(get(APARTMENTS + "/" + a, manager).path("status").asText()).isEqualTo("VACANT");
        json(409, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", b)));
        json(409, event(id, "TAM_VANG", 11, Map.of()));
        json(400, event(id, "QUAY_VE", 9, Map.of()));
        json(201, event(id, "QUAY_VE", 14, Map.of()));
        json(409, event(id, "QUAY_VE", 14, Map.of()));
        json(400, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", a)));
        json(404, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", Long.MAX_VALUE)));
        var transfer = json(201, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", b, "reason", "Đổi căn")));
        assertThat(transfer.path("apartmentId").asLong()).isEqualTo(a);
        assertThat(transfer.path("destinationApartmentId").asLong()).isEqualTo(b);
        assertThat(transfer.path("recordedBy").asLong()).isEqualTo(managerId);
        assertThat(transfer.path("reason").asText()).isEqualTo("Đổi căn");

        var history = get(path + EVENTS, manager).path("items");
        assertThat(history).hasSize(4);
        assertThat(history.get(2).path("endDate").asText()).isEqualTo("2026-11-14");
        assertThat(history.get(2).path("expectedReturnDate").asText()).isEqualTo("2026-11-11");
        assertThat(history.toString()).doesNotContain("cccd", "890000000022");
        assertThat(get(APARTMENTS + "/" + a + EVENTS, manager).path("totalElements").asInt()).isEqualTo(4);
        var bHistory = get(APARTMENTS + "/" + b + EVENTS, manager).path("items");
        assertThat(bHistory).hasSize(1);
        assertThat(bHistory.get(0)).isEqualTo(transfer);
        assertThat(get(RESIDENTS + "?apartmentId=" + a, manager).path("totalElements").asInt()).isZero();
        assertBasicFields(get(RESIDENTS + "?apartmentId=" + b, manager).path("items").get(0));

        assertPresence(a, 10, 1, 1);
        assertPresence(a, 12, 1, 1);
        assertPresence(a, 14, 1, 0);
        assertPresence(b, 14, 0, 0);
        assertPresence(a, 15, 0, 0);
        assertPresence(b, 15, 1, 0);
    }

    @Test
    void rejectsBirthDateAfterTheFirstMembershipEvenAfterTransfer() throws Exception {
        long source = createApartment("A");
        long destination = createApartment("B");
        long id = intake(source, "THUONG_TRU", null);
        String profile = RESIDENTS + "/" + id;
        json(200, send("PATCH", profile, manager, "{\"dateOfBirth\":\"2000-02-02\"}"));

        json(201, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", destination)));
        String inconsistentDate = "{\"dateOfBirth\":\"2026-11-09\",\"fullName\":\"Discard this edit\"}";
        json(400, send("PATCH", profile + "/details", manager, inconsistentDate));
        json(400, send("PATCH", profile, manager, inconsistentDate));
        var details = get(profile + "/details", manager);
        assertThat(details.path("dateOfBirth").asText()).isEqualTo("2000-02-02");
        assertThat(details.path("fullName").asText()).isEqualTo("Test resident");
        assertThat(get(profile + EVENTS, manager).path("totalElements").asInt()).isEqualTo(2);
        assertPresence(source, 14, 1, 0);
        assertPresence(destination, 15, 1, 0);
        json(200, send("PATCH", profile + "/details", manager, "{\"dateOfBirth\":\"2026-11-02\"}"));
    }

    @Test
    void temporarilyAdmittedResidentCanLeaveAndReturnBeforeDeathEndsResidency() throws Exception {
        long a = createApartment("A");
        long b = createApartment("B");
        long id = intake(a, "TAM_TRU", CCCD);
        String path = RESIDENTS + "/" + id;
        assertThat(get(path + EVENTS, manager).path("items").get(0).path("changeType").asText()).isEqualTo("TAM_TRU");
        json(409, event(id, "TAM_TRU", 5, Map.of("apartmentId", b)));
        json(201, event(id, "TAM_VANG", 6, Map.of()));
        json(201, event(id, "CHUYEN_DI", 8, Map.of()));
        var moved = get(path + "/details", manager);
        assertThat(moved.path("residencyStatus").asText()).isEqualTo("DA_CHUYEN_DI");
        assertThat(moved.path("moveOutDate").asText()).isEqualTo("2026-11-08");
        json(409, event(id, "TAM_TRU", 8, Map.of("apartmentId", b)));
        var readmitted = json(201, event(id, "TAM_TRU", 12, Map.of("apartmentId", b)));
        assertThat(readmitted.path("residentId").asLong()).isEqualTo(id);
        assertThat(get(path + "/details", manager).path("cccd").asText()).isEqualTo(CCCD);
        json(201, event(id, "TAM_VANG", 19, Map.of()));
        json(201, event(id, "KHAI_TU", 20, Map.of()));

        var deceased = get(path + "/details", manager);
        assertThat(deceased.path("residencyStatus").asText()).isEqualTo("DA_KHAI_TU");
        assertThat(deceased.path("moveOutDate").asText()).isEqualTo("2026-11-20");
        json(409, event(id, "CHUYEN_DEN", 21, Map.of("apartmentId", a)));
        json(409, event(id, "QUAY_VE", 21, Map.of()));
        var history = get(path + EVENTS, manager).path("items");
        assertThat(history).hasSize(6);
        assertThat(history.toString()).doesNotContain("QUAY_VE", CCCD);
        assertThat(history.get(1).path("absenceEndType").asText()).isEqualTo("KHAI_TU");
        assertThat(history.get(1).path("endDate").asText()).isEqualTo("2026-11-20");
        assertThat(history.get(4).path("absenceEndType").asText()).isEqualTo("CHUYEN_DI");
        assertThat(history.get(4).path("endDate").asText()).isEqualTo("2026-11-08");
        assertPresence(a, 7, 1, 1);
        assertPresence(a, 8, 0, 0);
        assertPresence(b, 11, 0, 0);
        assertPresence(b, 12, 1, 0);
        assertPresence(b, 19, 1, 1);
        assertPresence(b, 20, 0, 0);
    }

    @Test
    void enforcesHttpRolesAndRejectsOldJwtAfterLock() throws Exception {
        long a = createApartment("A");
        long id = intake(a, "THUONG_TRU", CCCD);
        String path = RESIDENTS + "/" + id;
        String accountantName = "accountant-" + suffix;
        registerAndApprove(accountantName, "ACCOUNTANT");
        String accountant = login(accountantName);
        var summary = get(APARTMENTS + "?apartmentCode=A-" + suffix, accountant).path("items").get(0);
        assertThat(summary.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(summary.path("id").asLong()).isEqualTo(a);
        // ACCOUNTANT đọc bản rút gọn của căn, cư dân và biến động; không xem được hồ sơ chi tiết
        assertThat(get(APARTMENTS + "/" + a, accountant).propertyNames())
                .containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");
        assertThat(get(RESIDENTS + "?apartmentId=" + a, accountant).path("items").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "apartmentId", "fullName");
        assertThat(get(path + EVENTS, accountant).path("items").get(0).has("reason")).isFalse();
        assertThat(get(APARTMENTS + "/" + a + EVENTS, accountant).path("items").get(0).has("recordedBy")).isFalse();
        for (String route : List.of(path, path + "/details")) {
            json(403, send("GET", route, accountant, null));
        }
        for (String route : List.of(APARTMENTS + "/" + a, APARTMENTS + "/" + a + EVENTS, path,
                path + "/details", path + EVENTS, RESIDENTS + "?apartmentId=" + a)) {
            json(403, send("GET", route, admin, null));
        }
        for (String roleToken : List.of(accountant, admin)) {
            json(403, send("POST", APARTMENTS, roleToken, "{}"));
            json(403, send("PATCH", APARTMENTS + "/" + a, roleToken, "{}"));
            json(403, send("POST", RESIDENTS, roleToken, "{}"));
            json(403, send("PATCH", path + "/details", roleToken, "{}"));
            json(403, send("POST", path + EVENTS, roleToken, "{}"));
        }
        json(403, send("GET", APARTMENTS, admin, null));
        json(401, send("GET", path + "/details", null, null));
        assertThat(send("POST", "/api/admin/users/" + managerId + "/lock", admin, null).statusCode()).isEqualTo(204);
        json(401, send("GET", path + "/details", manager, null));
        json(401, send("POST", path + EVENTS, manager, "{}"));
    }

    @Test
    void rejectsInvalidFieldsAndSerializesDuplicateAndConcurrentWrites() throws Exception {
        long a = createApartment("A");
        long b = createApartment("B");
        json(409, send("POST", APARTMENTS, manager, apartmentBody("A", 10, 70)));
        json(409, send("PATCH", APARTMENTS + "/" + b, manager, "{\"apartmentCode\":\"A-" + suffix + "\"}"));
        json(400, send("POST", APARTMENTS, manager, apartmentBody("INVALID", 31, 70)));
        json(400, send("POST", APARTMENTS, manager, apartmentBody("INVALID", 1, 0)));
        json(404, send("GET", APARTMENTS + "/" + Long.MAX_VALUE, manager, null));
        json(404, send(intakeRequest(Long.MAX_VALUE, "TAM_TRU", null, UUID.randomUUID())));

        var first = intakeRequest(a, "TAM_TRU", CCCD, UUID.randomUUID());
        var second = intakeRequest(a, "TAM_TRU", CCCD, UUID.randomUUID());
        var winner = race(first, second);
        long id = json(201, winner).path("id").asLong();
        var duplicate = json(409, send(intakeRequest(a, "TAM_TRU", CCCD, UUID.randomUUID())));
        assertThat(duplicate.toString()).doesNotContain(CCCD);

        var replay = intakeRequest(a, "THUONG_TRU", null, UUID.randomUUID());
        long noCccd = json(201, race(replay, replay)).path("id").asLong();
        assertThat(get(RESIDENTS + "/" + noCccd + EVENTS, manager).path("totalElements").asInt()).isEqualTo(1);
        long another = intake(a, "THUONG_TRU", null);
        json(409, send("PATCH", RESIDENTS + "/" + another + "/details", manager,
                mapper.writeValueAsString(Map.of("cccd", CCCD))));
        assertThat(get(RESIDENTS + "/" + another + "/details", manager).path("cccd").isNull()).isTrue();

        var absence = eventRequest(id, "TAM_VANG", 5, Map.of());
        race(absence, absence);
        json(201, event(id, "QUAY_VE", 5, Map.of()));
        json(409, event(id, "TAM_VANG", 5, Map.of()));
        json(409, event(id, "CHUYEN_CAN", 4, Map.of("apartmentId", b)));
        var transfer = eventRequest(id, "CHUYEN_CAN", 7, Map.of("apartmentId", b));
        race(transfer, transfer);
        assertThat(get(RESIDENTS + "/" + id + EVENTS, manager).path("totalElements").asInt()).isEqualTo(4);
        assertPresence(a, 7, 2, 0);
        assertPresence(b, 7, 1, 0);
    }

    @Test
    void failedDestinationInsertRollsBackTransferAndPermitsRetry() throws Exception {
        long a = createApartment("A");
        long b = createApartment("B");
        long id = intake(a, "THUONG_TRU", null);
        // The destination insert runs after the source interval has been closed and flushed.
        jdbc.sql("""
                CREATE TRIGGER test_reject_destination BEFORE INSERT ON residency_memberships
                FOR EACH ROW BEGIN
                  IF NEW.apartment_id = %d THEN
                    SIGNAL SQLSTATE '23000' SET MESSAGE_TEXT = 'test: reject destination membership';
                  END IF;
                END
                """.formatted(b)).update();
        try {
            json(409, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", b)));
        } finally {
            jdbc.sql("DROP TRIGGER test_reject_destination").update();
        }
        assertPresence(a, 15, 1, 0);
        assertPresence(b, 15, 0, 0);
        assertThat(get(RESIDENTS + "/" + id, manager).path("apartmentId").asLong()).isEqualTo(a);
        assertThat(get(RESIDENTS + "/" + id + EVENTS, manager).path("totalElements").asInt()).isEqualTo(1);
        assertThat(get(APARTMENTS + "/" + b + EVENTS, manager).path("totalElements").asInt()).isZero();
        json(201, event(id, "CHUYEN_CAN", 15, Map.of("apartmentId", b)));
        assertPresence(a, 15, 0, 0);
        assertPresence(b, 15, 1, 0);
    }

    private long registerAndApprove(String username, String role) throws Exception {
        accounts.add(username);
        json(202, send("POST", "/api/auth/register", null, mapper.writeValueAsString(
                Map.of("username", username, "password", password, "fullName", "Test staff"))));
        json(401, send("POST", "/api/auth/login", null, credentials(username)));
        var pending = get("/api/admin/users/pending", admin).path("items");
        var user = pending.valueStream().filter(row -> row.path("username").asText().equals(username)).findFirst();
        long id = user.orElseThrow().path("id").asLong();
        assertThat(send("POST", "/api/admin/users/" + id + "/approval", admin,
                mapper.writeValueAsString(Map.of("role", role))).statusCode()).isEqualTo(204);
        return id;
    }

    private String login(String username) throws Exception {
        var response = json(200, send("POST", "/api/auth/login", null, credentials(username)));
        assertThat(response.path("token").asText()).isNotBlank();
        return response.path("token").asText();
    }

    private String credentials(String username) {
        return mapper.writeValueAsString(Map.of("username", username, "password", password));
    }

    private long createApartment(String label) throws Exception {
        long id = json(201, send("POST", APARTMENTS, manager, apartmentBody(label, 10, 70))).path("id").asLong();
        apartments.add(id);
        return id;
    }

    private String apartmentBody(String label, int floor, int area) {
        return mapper.writeValueAsString(Map.of("apartmentCode", label + "-" + suffix, "floor", floor,
                "areaM2", area, "apartmentType", "RESIDENTIAL", "status", "OCCUPIED",
                "ownerName", "Test owner", "ownerPhone", "0900000001"));
    }

    private long intake(long apartmentId, String type, String cccd) throws Exception {
        var resident = json(201, send(intakeRequest(apartmentId, type, cccd, UUID.randomUUID())));
        assertBasicFields(resident);
        return resident.path("id").asLong();
    }

    private HttpRequest intakeRequest(long apartmentId, String type, String cccd, UUID key) {
        var body = mapper.createObjectNode().put("apartmentId", apartmentId).put("fullName", "Test resident")
                .put("startDate", "2026-11-02").put("residencyStatus", type).put("cccd", cccd);
        return request("POST", RESIDENTS, manager, body.toString()).header("Idempotency-Key", key.toString()).build();
    }

    private HttpRequest eventRequest(long id, String type, int day, Map<String, Object> extra) {
        var event = mapper.createObjectNode().put("changeType", type)
                .put("startDate", LocalDate.of(2026, 11, day).toString());
        mapper.<JsonNode>valueToTree(extra).properties().forEach(entry -> event.set(entry.getKey(), entry.getValue()));
        return request("POST", RESIDENTS + "/" + id + EVENTS, manager, event.toString()).build();
    }

    private HttpResponse<String> event(long id, String type, int day, Map<String, Object> extra) throws Exception {
        return send(eventRequest(id, type, day, extra));
    }

    private HttpResponse<String> race(HttpRequest first, HttpRequest second) {
        var a = client.sendAsync(first, HttpResponse.BodyHandlers.ofString());
        var b = client.sendAsync(second, HttpResponse.BodyHandlers.ofString());
        var results = List.of(a.join(), b.join());
        assertThat(results).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
        return results.stream().filter(response -> response.statusCode() == 201).findFirst().orElseThrow();
    }

    private void assertPresence(long apartmentId, int day, long members, long absent) {
        var date = LocalDate.of(2026, 11, day);
        assertThat(residency.getPresence(apartmentId, date))
                .isEqualTo(new ApartmentPresenceResponse(apartmentId, date, members, members - absent, absent));
    }

    private void assertBasicFields(JsonNode profile) {
        assertThat(profile.propertyNames()).containsExactlyInAnyOrder("id", "apartmentId", "fullName", "dateOfBirth");
    }

    private JsonNode get(String path, String token) throws Exception {
        return json(200, send("GET", path, token, null));
    }

    private JsonNode json(int status, HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        if (response.body() == null || response.body().isBlank()) {
            return mapper.nullNode();
        }
        return mapper.readTree(response.body());
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        return send(request(method, path, token, body).build());
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String method, String path, String token, String body) {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(12));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
    }
}
