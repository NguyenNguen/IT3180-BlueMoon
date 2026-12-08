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

    @Query("""
            select case when count(log) > 0 then true else false end
            from ResidencyLog log
            where log.resident.id = :residentId and log.changeType = 'TAM_VANG'
              and not exists (select a.id from ResidencyAbsence a where a.departure.id = log.id)
            """)
    boolean hasLegacyAbsence(@Param("residentId") Long residentId);

    @Query("""
            select case when count(resident) > 0 then true else false end
            from Resident resident
            where resident.apartment.id = :apartmentId
              and (resident.residencyStatus is null or resident.residencyStatus <> 'DA_CHUYEN_DI')
              and (resident.residencyStatus = 'TAM_VANG' or exists (
                  select log.id from ResidencyLog log
                  where log.resident.id = resident.id and log.changeType = 'TAM_VANG' and log.startDate <= :date
                    and not exists (select a.id from ResidencyAbsence a where a.departure.id = log.id)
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
