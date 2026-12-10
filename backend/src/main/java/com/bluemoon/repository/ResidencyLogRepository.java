package com.bluemoon.repository;

import com.bluemoon.entity.ResidencyLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository interface for managing {@link ResidencyLog} entities.
 * Tracks historical residency changes such as temporary residence, absence, and registration updates.
 */
@Repository
public interface ResidencyLogRepository extends JpaRepository<ResidencyLog, Long> {

    /**
     * Retrieves the residency change history for a specific resident, ordered by newest first.
     *
     * @param residentId the ID of the resident
     * @return a list of residency logs sorted by creation timestamp descending
     */
    List<ResidencyLog> findByResidentIdOrderByCreatedAtDesc(Long residentId);

    Page<ResidencyLog> findByResidentId(Long residentId, Pageable pageable);

    Page<ResidencyLog> findByApartmentIdOrDestinationApartmentId(Long source, Long destination, Pageable pageable);

    @Query("select max(log.startDate) from ResidencyLog log where log.resident.id = :residentId")
    LocalDate latestEffectiveDate(Long residentId);

    boolean existsByResidentIdAndChangeTypeAndStartDate(Long residentId, String changeType, LocalDate startDate);

    @Query("""
            select case when count(log) > 0 then true else false end
            from ResidencyLog log
            where log.resident.id = :residentId and log.changeType = 'TAM_VANG'
              and not exists (select a.id from ResidencyAbsence a where a.departure.id = log.id)
            """)
    boolean hasLegacyAbsence(@Param("residentId") Long residentId);

    @Query("""
            select count(m) > 0 from ResidencyMembership m
            where m.apartment.id = :apartmentId and m.startDate <= :date
              and (m.endDate is null or m.endDate > :date)
              and (m.resident.residencyStatus = 'TAM_VANG' and not exists (
                  select log.id from ResidencyLog log
                  where log.resident = m.resident and log.changeType = 'TAM_VANG'
              ) or exists (
                  select log.id from ResidencyLog log
                  where log.resident = m.resident and log.changeType = 'TAM_VANG'
                    and (log.apartment is null or log.apartment.id = :apartmentId)
                    and log.startDate <= :date
                    and (m.endDate is null or log.startDate < m.endDate)
                    and (not exists (select a.id from ResidencyAbsence a where a.departure = log)
                      or (log.apartment is null and not exists (
                        select a.id from ResidencyAbsence a
                        left join a.returnEvent returned left join a.terminationEvent terminated
                        where a.departure = log and (returned.startDate <= :date or terminated.startDate <= :date)
                      ))
                    )
              ))
            """)
    boolean hasUnresolvedAbsence(@Param("apartmentId") Long apartmentId, @Param("date") LocalDate date);

    /**
     * Retrieves all residency logs filtered by the type of residency change.
     *
     * @param changeType the type of change (e.g., TEMPORARY_RESIDENCE, TEMPORARY_ABSENCE, DECEASED)
     * @return a list of residency logs matching the specified change type
     */
    List<ResidencyLog> findByChangeType(String changeType);
}
