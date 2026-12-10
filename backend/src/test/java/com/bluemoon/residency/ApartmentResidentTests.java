package com.bluemoon.residency;

import com.bluemoon.dto.apartment.ApartmentCreateRequest;
import com.bluemoon.dto.apartment.ApartmentResponse;
import com.bluemoon.dto.apartment.ApartmentUpdateRequest;
import com.bluemoon.dto.residency.ResidentCreateRequest;
import com.bluemoon.dto.residency.ResidentResponse;
import com.bluemoon.dto.residency.ResidentUpdateRequest;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.service.ApartmentService;
import com.bluemoon.service.ResidentService;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "BE1_RESIDENCE_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class ApartmentResidentTests {

    @Autowired private ApartmentService apartments;
    @Autowired private ResidentService residents;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;

    @BeforeEach
    void addIntegrationExample() {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_RESIDENCE_TEST_DB"));
        jdbc.sql("""
                INSERT INTO apartments (id, apartment_code, floor, area_m2, status)
                VALUES (42, '1002', 10, 70.50, 'VACANT')
                """).update();
    }

    @Test
    void findsTheExactCodeAndSeparatesTheBillingSummary() {
        var match = apartments.listApartments("1002", Pageable.unpaged());
        assertThat(match.items()).containsExactly(new ApartmentResponse(
                42L, "1002", 10, new BigDecimal("70.50"), "RESIDENTIAL", "VACANT", null, null));
        assertThat(match.page()).isZero();
        assertThat(match.size()).isEqualTo(20);
        assertThat(match.totalElements()).isEqualTo(1);
        var summary = mapper.valueToTree(apartments.getSummary(42L));
        assertThat(summary.propertyNames()).containsExactlyInAnyOrder("id", "apartmentCode", "areaM2");

        var beyondMatch = apartments.listApartments("1002", PageRequest.of(1, 20));
        assertThat(beyondMatch.items()).isEmpty();
        assertThat(beyondMatch.totalElements()).isEqualTo(1);
        assertThat(apartments.listApartments("100", PageRequest.of(0, 20)).totalElements()).isZero();
        var similarCode = apartments.createApartment(new ApartmentCreateRequest("P-1002", 10, BigDecimal.TEN));
        assertThat(apartments.listApartments("P-1002", PageRequest.of(0, 20)).items())
                .extracting(ApartmentResponse::id).containsExactly(similarCode.id());
    }

    @Test
    void listsApartmentsInStableOrderAndValidatesQuery() {
        apartments.createApartment(new ApartmentCreateRequest("PAGE-A", 10, BigDecimal.TEN));
        apartments.createApartment(new ApartmentCreateRequest("PAGE-B", 10, BigDecimal.TEN));
        apartments.createApartment(new ApartmentCreateRequest("PAGE-C", 10, BigDecimal.TEN));
        var orderedIds = jdbc.sql("SELECT id FROM apartments ORDER BY id").query(Long.class).list();
        var first = apartments.listApartments(null, PageRequest.of(0, 2, Sort.by("id").descending()));
        var second = apartments.listApartments(null, PageRequest.of(1, 2));
        assertThat(first.items()).extracting(ApartmentResponse::id).containsExactlyElementsOf(orderedIds.subList(0, 2));
        assertThat(second.items()).extracting(ApartmentResponse::id).containsExactlyElementsOf(orderedIds.subList(2, 4));
        assertThat(first.totalElements()).isEqualTo(second.totalElements()).isEqualTo(orderedIds.size());
        assertThatThrownBy(() -> apartments.listApartments(null, PageRequest.of(0, 101)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> apartments.listApartments(" ", PageRequest.of(0, 20)))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void createsAndEditsApartmentWithoutChangingStoredOccupancy() {
        var created = apartments.createApartment(new ApartmentCreateRequest("NEW-UNIT", 4, new BigDecimal("89.25")));
        var updated = apartments.updateApartment(created.id(),
                new ApartmentUpdateRequest("NEW-UNIT-EDIT", null, new BigDecimal("89.26")));
        entityManager.flush();
        entityManager.clear();
        assertThat(apartments.getApartment(created.id())).isEqualTo(updated);
        assertThat(updated.floor()).isEqualTo(4);
        assertThat(updated.areaM2()).isEqualByComparingTo("89.26");
        assertThat(jdbc.sql("SELECT status FROM apartments WHERE id = :id").param("id", created.id())
                .query(String.class).single()).isEqualTo("OCCUPIED");
        apartments.updateApartment(42L, new ApartmentUpdateRequest(null, null, new BigDecimal("71.00")));
        entityManager.flush();
        assertThat(jdbc.sql("SELECT status FROM apartments WHERE id = 42").query(String.class).single())
                .isEqualTo("VACANT");
    }

    @Test
    void databaseRejectsDuplicateApartmentCodes() {
        assertThatThrownBy(() -> apartments.createApartment(new ApartmentCreateRequest("1002", 10, new BigDecimal("50"))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsMissingApartmentsAndInvalidArea() {
        assertThatThrownBy(() -> apartments.getApartment(999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> apartments.updateApartment(999L, new ApartmentUpdateRequest(null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        for (String invalid : new String[]{"-1", "0", "1.001", "1000000"}) {
            var request = new ApartmentUpdateRequest(null, null, new BigDecimal(invalid));
            assertThatThrownBy(() -> apartments.updateApartment(42L, request))
                    .isInstanceOf(ConstraintViolationException.class);
        }
    }

    @Test
    void acceptsFloorBoundariesAndRejectsValuesOutsideThem() {
        var first = apartments.createApartment(new ApartmentCreateRequest("FIRST", 1, new BigDecimal("30.00")));
        assertThat(apartments.updateApartment(first.id(), new ApartmentUpdateRequest(null, 30, null)).floor())
                .isEqualTo(30);
        assertThatThrownBy(() -> apartments.createApartment(new ApartmentCreateRequest("ZERO", 0, BigDecimal.ONE)))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> apartments.updateApartment(first.id(), new ApartmentUpdateRequest(null, 31, null)))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void createsAndEditsResidentsAndKeepsCccdOutOfResponses() {
        var dateOfBirth = LocalDate.of(1994, 1, 1);
        var first = createResident(42L, "Resident A", dateOfBirth, "0000123", "Con", "TAM_TRU");
        var second = createResident(42L, "Resident B", null, null, null, null);
        createResident(42L, "Resident C", null, null, null, null);
        var updated = residents.updateResident(first.id(), new ResidentUpdateRequest("Updated A", null, "0000456"));
        residents.updateResident(first.id(), new ResidentUpdateRequest(null, null, null));
        entityManager.flush();
        entityManager.clear();

        assertThat(residents.getResident(first.id())).isEqualTo(updated);
        assertThat(updated.apartmentId()).isEqualTo(42L);
        assertThat(updated.dateOfBirth()).isEqualTo(dateOfBirth);
        assertThat(mapper.valueToTree(updated).has("cccd")).isFalse();
        assertThat(jdbc.sql("SELECT cccd FROM residents WHERE id = :id").param("id", first.id())
                .query(String.class).single()).isEqualTo("0000456");
        assertThat(jdbc.sql("SELECT relationship_to_owner FROM residents WHERE id = :id").param("id", first.id())
                .query(String.class).single()).isEqualTo("Con");
        assertThat(jdbc.sql("SELECT residency_status FROM residents WHERE id = :id").param("id", first.id())
                .query(String.class).single()).isEqualTo("TAM_TRU");
        assertThat(jdbc.sql("SELECT residency_status FROM residents WHERE id = :id").param("id", second.id())
                .query(String.class).single()).isEqualTo("THUONG_TRU");

        var page = residents.listResidents(42L, PageRequest.of(1, 1, Sort.by("id").descending()));
        assertThat(page.items()).extracting(ResidentResponse::id).containsExactly(second.id());
        assertThat(page.totalElements()).isEqualTo(3);
        var otherApartment = apartments.createApartment(new ApartmentCreateRequest("OTHER-UNIT", 11, BigDecimal.TEN));
        var otherResident = createResident(otherApartment.id(), "Resident D", null, null, null, null);
        assertThat(residents.listResidents(otherApartment.id(), Pageable.unpaged()).items()).containsExactly(otherResident);
    }

    @Test
    void rejectsMissingResidentAndWrongApartmentAndReturnsEmptyListForKnownVacantUnit() {
        assertThat(residents.listResidents(42L, Pageable.unpaged()).items()).isEmpty();
        assertThatThrownBy(() -> residents.listResidents(999L, Pageable.unpaged()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> createResident(999L, "Wrong unit", null, null, null, null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> residents.getResident(999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> residents.updateResident(999L, new ResidentUpdateRequest("Missing", null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void databaseRejectsResidentForeignKeyToMissingApartment() {
        assertThatThrownBy(() -> jdbc.sql("""
                INSERT INTO residents (apartment_id, full_name) VALUES (999, 'Wrong apartment')
                """).update()).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsEventOnlyStatusAndBlankRelationshipOnResidentCreation() {
        assertThatThrownBy(() -> createResident(42L, "Invalid status", null, null, null, "TAM_VANG"))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> createResident(42L, "Blank relationship", null, null, "  ", null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void databaseRejectsDuplicateCccd() {
        String cccd = "980000000142";
        createResident(42L, "Existing CCCD", null, cccd, null, null);
        assertThatThrownBy(() -> createResident(42L, "Duplicate CCCD", null, cccd, null, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private ResidentResponse createResident(Long apartmentId, String name, LocalDate birthDate, String cccd,
                                            String relationship, String status) {
        var request = new ResidentCreateRequest(apartmentId, name, birthDate, cccd, relationship, status,
                LocalDate.of(2026, 11, 1), null, null, null);
        return residents.createResident(request, UUID.randomUUID(), "manager1");
    }
}
