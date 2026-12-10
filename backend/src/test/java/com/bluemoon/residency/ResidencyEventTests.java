package com.bluemoon.residency;

import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.dto.residency.ResidencyEventRequest;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.service.ResidencyEventService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "BE1_RESIDENCE_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}")
class ResidencyEventTests {

    @Autowired private ResidencyEventService events;
    @Autowired private JdbcClient jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void requireIsolatedDatabase(TestInfo testInfo) {
        assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                .isEqualTo(System.getenv("BE1_RESIDENCE_TEST_DB"));

        if (testInfo.getDisplayName().contains("rollsBackHistoryAndPresenceStateAfterWritesHaveReachedMysql")) {
            return;
        }

        jdbc.sql("""
                INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES
                (201, 'EVENT-1', 2, 50), (202, 'EVENT-2', 2, 50),
                (203, 'EVENT-3', 2, 50), (204, 'EVENT-4', 2, 50)
                """).update();

        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, residency_status, move_in_date, move_out_date) VALUES
                (101, 201, 'Resident 1', 'THUONG_TRU',   '2024-01-10', NULL),
                (102, 202, 'Resident 2', 'THUONG_TRU',   '2024-03-01', NULL),
                (107, 203, 'Resident 7', 'TAM_VANG',     '2024-03-01', NULL),
                (108, 204, 'Resident 8', 'THUONG_TRU',   '2024-03-01', NULL),
                (109, 204, 'Resident 9', 'DA_CHUYEN_DI', '2024-03-01', '2026-08-15')
                """).update();

        jdbc.sql("""
                INSERT INTO residency_memberships (resident_id, apartment_id, start_date, end_date) VALUES
                (101, 201, '2024-01-10', NULL),
                (102, 202, '2024-03-01', NULL),
                (107, 203, '2024-03-01', NULL),
                (108, 204, '2024-03-01', NULL),
                (109, 204, '2024-03-01', '2026-08-15')
                """).update();

        jdbc.sql("""
                INSERT INTO residency_logs (resident_id, apartment_id, change_type, start_date, end_date, reason) VALUES
                (107, 203, 'TAM_VANG', '2026-09-05', '2027-06-30', 'Legacy absence')
                """).update();
    }

    @Test
    void countsPresenceByActualDatesWithoutRewritingPastDaysOrChangingResidencyType() {
        jdbc.sql("INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES (42, '1002', 10, 70.50)").update();
        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, residency_status, move_in_date)
                VALUES (81, 42, 'Temporary resident', 'TAM_TRU', '2026-11-01'),
                       (82, 42, 'Permanent resident', 'THUONG_TRU', '2026-11-01')
                """).update();
        jdbc.sql("""
                INSERT INTO residency_memberships (resident_id, apartment_id, start_date)
                SELECT id, apartment_id, move_in_date FROM residents WHERE id IN (81, 82)
                """).update();

        var departure = recordEvent(81L, absence(10, 11));
        assertThat(departure.expectedReturnDate()).isEqualTo(day(11));
        assertThat(departure.endDate()).isNull();
        assertThat(events.getPresence(42L, day(9))).isEqualTo(new ApartmentPresenceResponse(42L, day(9), 2, 2, 0));
        assertThat(events.getPresence(42L, day(10))).isEqualTo(new ApartmentPresenceResponse(42L, day(10), 2, 1, 1));
        assertThat(events.getPresence(42L, day(12))).isEqualTo(new ApartmentPresenceResponse(42L, day(12), 2, 1, 1));

        var returned = recordEvent(81L, returning(15));
        entityManager.flush();
        entityManager.clear();
        assertThat(returned.changeType()).isEqualTo("QUAY_VE");
        assertThat(returned.startDate()).isEqualTo(day(15));
        assertThat(events.getPresence(42L, day(15))).isEqualTo(new ApartmentPresenceResponse(42L, day(15), 2, 2, 0));
        assertThat(events.getPresence(42L, day(12))).isEqualTo(new ApartmentPresenceResponse(42L, day(12), 2, 1, 1));
        assertThat(events.getPresence(42L, day(10))).isEqualTo(new ApartmentPresenceResponse(42L, day(10), 2, 1, 1));
        assertThat(jdbc.sql("SELECT residency_status FROM residents WHERE id = 81").query(String.class).single())
                .isEqualTo("TAM_TRU");
        assertThat(jdbc.sql("SELECT apartment_id FROM residents WHERE id = 81").query(Long.class).single())
                .isEqualTo(42L);

        var history = events.listEvents(81L, Pageable.unpaged());
        assertThat(history.items()).extracting(ResidencyEventResponse::changeType).containsExactly("QUAY_VE", "TAM_VANG");
        var closedDeparture = history.items().get(1);
        assertThat(closedDeparture.endDate()).isEqualTo(day(15));
        assertThat(closedDeparture.expectedReturnDate()).isEqualTo(day(11));
        assertThat(closedDeparture.legacyAbsence()).isNull();
    }

    @Test
    void distinguishesUnknownResidentFromEmptyHistory() {
        assertThat(events.listEvents(101L, Pageable.unpaged()).items()).isEmpty();
        assertThatThrownBy(() -> events.listEvents(999L, Pageable.unpaged()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void ordersSameDayEventsAndPaginatesByCreationTimeThenId() {
        var departure = recordEvent(101L, absence(10, null));
        var returned = recordEvent(101L, returning(10));
        entityManager.flush();
        jdbc.sql("""
                UPDATE residency_logs SET created_at = '2026-11-10 08:00:00'
                WHERE id IN (:departed, :returned)
                """).param("departed", departure.id()).param("returned", returned.id()).update();
        entityManager.clear();

        var firstPage = events.listEvents(101L, PageRequest.of(0, 1));
        var secondPage = events.listEvents(101L, PageRequest.of(1, 1));
        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(firstPage.items()).extracting(ResidencyEventResponse::id).containsExactly(returned.id());
        assertThat(secondPage.items()).extracting(ResidencyEventResponse::id).containsExactly(departure.id());
        assertThat(events.getPresence(201L, day(10)).absent()).isZero();
    }

    @Test
    void rejectsReturnWithoutAnOpenAbsence() {
        assertThatThrownBy(() -> recordEvent(101L, returning(15)))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(events.listEvents(101L, Pageable.unpaged()).items()).isEmpty();
    }

    @Test
    void rejectsOverlapsAndInvalidDates() {
        recordEvent(101L, absence(10, null));
        assertThatThrownBy(() -> recordEvent(101L, absence(11, null)))
                .isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> recordEvent(101L, returning(9))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> recordEvent(102L, absence(10, 9))).isInstanceOf(BadRequestException.class);
        recordEvent(101L, returning(15));
        assertThatThrownBy(() -> recordEvent(101L, absence(12, null)))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(events.listEvents(101L, Pageable.unpaged()).totalElements()).isEqualTo(2);
    }

    @Test
    void preservesLegacyLogsAndDoesNotGuessWhetherTheirEndDateIsActual() {
        var legacy = events.listEvents(107L, Pageable.unpaged()).items().getFirst();
        assertThat(legacy.startDate()).isEqualTo(LocalDate.of(2026, 9, 5));
        assertThat(legacy.endDate()).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(legacy.expectedReturnDate()).isNull();
        assertThat(legacy.legacyAbsence()).isTrue();
        assertThat(events.getPresence(203L, legacy.startDate().minusDays(1)).present()).isEqualTo(1);
        assertThatThrownBy(() -> events.getPresence(203L, legacy.endDate().plusDays(1)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void honorsImportedMoveOutDateAndRequiresReconciliationWhenTheStartDateIsUnknown() {
        var beforeMove = LocalDate.of(2026, 8, 14);
        var moveOut = beforeMove.plusDays(1);
        assertThat(events.getPresence(204L, beforeMove))
                .isEqualTo(new ApartmentPresenceResponse(204L, beforeMove, 2, 2, 0));
        assertThat(events.getPresence(204L, moveOut))
                .isEqualTo(new ApartmentPresenceResponse(204L, moveOut, 1, 1, 0));

        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, residency_status)
                VALUES (81, 204, 'Legacy resident with unknown start date', 'THUONG_TRU')
                """).update();
        assertThat(events.listEvents(81L, Pageable.unpaged()).items()).isEmpty();
        assertThatThrownBy(() -> events.getPresence(204L, moveOut)).isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> recordEvent(81L, absence(10, null))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollsBackHistoryAndPresenceStateAfterWritesHaveReachedMysql() {
        long beforeAbsences = jdbc.sql("SELECT COUNT(*) FROM residency_absences").query(Long.class).single();
        jdbc.sql("INSERT INTO apartments (id, apartment_code, floor, area_m2) VALUES (205, 'ROLLBACK-UNIT', 2, 50)")
                .update();
        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, residency_status, move_in_date)
                VALUES (81, 205, 'Rollback test resident', 'THUONG_TRU', '2024-01-10')
                """).update();
        jdbc.sql("""
                INSERT INTO residency_memberships (resident_id, apartment_id, start_date)
                VALUES (81, 205, '2024-01-10')
                """).update();

        try {
            var transaction = new TransactionTemplate(transactionManager);
            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                var departure = recordEvent(81L, absence(10, null));
                var returned = recordEvent(81L, returning(15));
                entityManager.flush();

                assertThat(jdbc.sql("SELECT COUNT(*) FROM residency_logs WHERE resident_id = 81")
                        .query(Long.class).single()).isEqualTo(2L);
                assertThat(jdbc.sql("SELECT return_log_id FROM residency_absences WHERE departure_log_id = :id")
                        .param("id", departure.id()).query(Long.class).single()).isEqualTo(returned.id());
                throw new IllegalStateException("Simulated failure before commit");
            })).isInstanceOf(IllegalStateException.class).hasMessage("Simulated failure before commit");

            assertThat(events.listEvents(81L, Pageable.unpaged()).items()).isEmpty();
            assertThat(jdbc.sql("SELECT COUNT(*) FROM residency_absences").query(Long.class).single())
                    .isEqualTo(beforeAbsences);
            assertThat(events.getPresence(205L, day(12))).isEqualTo(new ApartmentPresenceResponse(205L, day(12), 1, 1, 0));
            assertThatThrownBy(() -> recordEvent(81L, returning(15))).isInstanceOf(DuplicateResourceException.class);
        } finally {
            jdbc.sql("DELETE FROM residency_memberships WHERE resident_id = 81").update();
            jdbc.sql("DELETE FROM residents WHERE id = 81").update();
            jdbc.sql("DELETE FROM apartments WHERE id = 205").update();
        }
    }

    private ResidencyEventResponse recordEvent(Long residentId, ResidencyEventRequest request) {
        return events.recordEvent(residentId, request, "manager1");
    }

    private static LocalDate day(int value) {
        return LocalDate.of(2026, 11, value);
    }

    private static ResidencyEventRequest absence(int start, Integer expectedReturn) {
        return new ResidencyEventRequest("TAM_VANG", day(start), null, null,
                expectedReturn == null ? null : day(expectedReturn));
    }

    private static ResidencyEventRequest returning(int actualReturn) {
        return new ResidencyEventRequest("QUAY_VE", day(actualReturn), null, null);
    }
}
