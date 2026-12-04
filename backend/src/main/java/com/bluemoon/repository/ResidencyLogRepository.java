package com.bluemoon.repository;

import com.bluemoon.entity.ResidencyLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

    /**
     * Retrieves all residency logs filtered by the type of residency change.
     *
     * @param changeType the type of change (e.g., TEMPORARY_RESIDENCE, TEMPORARY_ABSENCE, DECEASED)
     * @return a list of residency logs matching the specified change type
     */
    List<ResidencyLog> findByChangeType(String changeType);
}