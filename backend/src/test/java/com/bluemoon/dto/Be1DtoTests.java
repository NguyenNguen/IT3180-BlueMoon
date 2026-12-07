package com.bluemoon.dto;

import com.bluemoon.dto.account.ChangePasswordRequest;
import com.bluemoon.dto.account.LoginRequest;
import com.bluemoon.dto.account.LoginResponse;
import com.bluemoon.dto.account.ProfileResponse;
import com.bluemoon.dto.account.RegisterRequest;
import com.bluemoon.dto.account.RegistrationResponse;
import com.bluemoon.dto.account.UpdateProfileRequest;
import com.bluemoon.dto.apartment.ApartmentCreateRequest;
import com.bluemoon.dto.apartment.ApartmentResponse;
import com.bluemoon.dto.apartment.ApartmentUpdateRequest;
import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ResidencyEventRequest;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.dto.residency.ResidentCreateRequest;
import com.bluemoon.dto.residency.ResidentResponse;
import com.bluemoon.dto.residency.ResidentUpdateRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Be1DtoTests {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();
    private static final ValidatorFactory VALIDATION = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATION.getValidator();

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATION.close();
    }

    @Test
    void rejectsMissingRequiredFieldsAfterDeserialization() {
        assertInvalidFields(LoginRequest.class, "username", "password");
        assertInvalidFields(RegisterRequest.class, "username", "password", "fullName");
        assertInvalidFields(ChangePasswordRequest.class, "currentPassword", "newPassword");
        assertInvalidFields(ApartmentCreateRequest.class, "apartmentCode", "floor", "areaM2");
        assertInvalidFields(ResidentCreateRequest.class, "apartmentId", "fullName");
        assertInvalidFields(ResidencyEventRequest.class, "changeType", "startDate");
    }

    @Test
    void readsDecimalAreaAndDatesAndValidatesBounds() {
        var valid = JSON.readValue("""
                {"apartmentCode":"P1002","floor":10,"areaM2":70.50}
                """, ApartmentCreateRequest.class);
        assertEquals(new BigDecimal("70.50"), valid.areaM2());
        assertTrue(VALIDATOR.validate(valid).isEmpty());

        var invalid = JSON.readValue("""
                {"apartmentCode":" ","floor":10,"areaM2":0.001}
                """, ApartmentCreateRequest.class);
        assertEquals(Set.of("apartmentCode", "areaM2"), invalidFields(invalid));

        var resident = JSON.readValue("""
                {"apartmentId":42,"fullName":"Cư dân mẫu","dateOfBirth":"2000-04-18"}
                """, ResidentCreateRequest.class);
        assertEquals(LocalDate.of(2000, 4, 18), resident.dateOfBirth());
        assertTrue(VALIDATOR.validate(resident).isEmpty());
        assertThrows(JacksonException.class, () -> JSON.readValue("""
                {"apartmentId":42,"fullName":"Cư dân mẫu","dateOfBirth":"18/04/2000"}
                """, ResidentCreateRequest.class));
    }

    @Test
    void profileAcceptsOnlySelfServiceFields() {
        var profile = JSON.readValue("""
                {"fullName":"Cán bộ mẫu","email":"staff@example.invalid","phone":null}
                """, UpdateProfileRequest.class);
        assertTrue(VALIDATOR.validate(profile).isEmpty());

        var invalid = JSON.readValue("""
                {"fullName":" ","email":"invalid"}
                """, UpdateProfileRequest.class);
        assertEquals(Set.of("fullName", "email"), invalidFields(invalid));

        for (String field : List.of("id", "username", "role", "isActive", "approvalStatus", "recordedBy")) {
            assertThrows(JacksonException.class,
                    () -> JSON.readValue("{\"%s\":\"mock\"}".formatted(field), UpdateProfileRequest.class));
        }
        assertThrows(JacksonException.class, () -> JSON.readValue("""
                {"changeType":"TAM_VANG","startDate":"2026-12-07","recordedBy":1}
                """, ResidencyEventRequest.class));
    }

    @Test
    void credentialsAreReadFromRequestsAndOmittedFromSerializationAndLogs() {
        String secret = UUID.randomUUID().toString();
        var login = JSON.readValue("""
                {"username":"staff-mock","password":"%s"}
                """.formatted(secret), LoginRequest.class);
        var register = JSON.readValue("""
                {"username":"staff-mock","password":"%s","fullName":"Cán bộ mẫu"}
                """.formatted(secret), RegisterRequest.class);
        var change = JSON.readValue("""
                {"currentPassword":"%s","newPassword":"%s"}
                """.formatted(secret, secret), ChangePasswordRequest.class);
        assertEquals(secret, login.password());
        assertEquals(secret, register.password());
        assertEquals(secret, change.currentPassword());
        assertEquals(secret, change.newPassword());
        for (Record request : List.of(login, register, change)) {
            assertFalse(JSON.writeValueAsString(request).contains(secret));
            assertFalse(request.toString().contains(secret));
        }
        var response = new LoginResponse(secret);
        assertEquals(secret, JSON.readTree(JSON.writeValueAsString(response)).path("token").asString());
        assertFalse(response.toString().contains(secret));
    }

    @Test
    void readsPartialUpdatesAndResidencyEvent() {
        var apartment = JSON.readValue("""
                {"areaM2":72.00}
                """, ApartmentUpdateRequest.class);
        assertTrue(VALIDATOR.validate(apartment).isEmpty());
        var resident = JSON.readValue("""
                {"fullName":"Cư dân mẫu đã sửa"}
                """, ResidentUpdateRequest.class);
        assertTrue(VALIDATOR.validate(resident).isEmpty());
        assertThrows(JacksonException.class, () -> JSON.readValue("""
                {"apartmentId":54}
                """, ResidentUpdateRequest.class));

        var event = JSON.readValue("""
                {"changeType":"TAM_VANG","startDate":"2026-12-07","endDate":"2026-12-10"}
                """, ResidencyEventRequest.class);
        assertTrue(VALIDATOR.validate(event).isEmpty());
        var response = new ResidencyEventResponse(114L, 73L, event.changeType(),
                event.startDate(), event.endDate(), null, LocalDateTime.of(2026, 12, 7, 9, 30));
        var body = JSON.readTree(JSON.writeValueAsString(response));
        assertEquals(7, body.size());
        assertEquals("2026-12-07", body.path("startDate").asString());
        assertEquals("2026-12-07T09:30:00", body.path("createdAt").asString());
        assertFalse(body.has("recordedBy"));
    }

    @Test
    void responseSerializesOnlyContractFields() {
        var registration = JSON.readTree(JSON.writeValueAsString(new RegistrationResponse("staff-mock")));
        assertEquals(1, registration.size());
        assertEquals("staff-mock", registration.path("username").asString());

        var profile = JSON.readTree(JSON.writeValueAsString(
                new ProfileResponse(7L, "staff-mock", "Cán bộ mẫu", "staff@example.invalid", null)));
        assertEquals(5, profile.size());
        assertEquals("staff-mock", profile.path("username").asString());
        assertFalse(profile.has("passwordHash"));
        assertFalse(profile.has("role"));
        assertFalse(profile.has("isActive"));

        var resident = JSON.readTree(JSON.writeValueAsString(
                new ResidentResponse(73L, 42L, "Cư dân mẫu", LocalDate.of(2000, 4, 18))));
        assertEquals(4, resident.size());
        assertFalse(resident.has("cccd"));
        assertFalse(resident.has("phone"));

        var page = JSON.readTree(JSON.writeValueAsString(new PageResponse<>(
                List.of(new ApartmentResponse(42L, "P1002", 10, new BigDecimal("70.50"))),
                0, 20, 1)));
        assertEquals(4, page.size());
        var apartment = page.path("items").get(0);
        assertEquals(4, apartment.size());
        assertEquals(42L, apartment.path("id").asLong());
        assertEquals("P1002", apartment.path("apartmentCode").asString());
        assertFalse(apartment.has("ownerPhone"));
        assertFalse(apartment.has("status"));
    }

    private <T> void assertInvalidFields(Class<T> type, String... fields) {
        assertEquals(Set.of(fields), invalidFields(JSON.readValue("{}", type)));
    }

    private Set<String> invalidFields(Object value) {
        return VALIDATOR.validate(value).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }
}
