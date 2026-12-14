package com.bluemoon.repository;

import com.bluemoon.entity.Resident;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link Resident} entities.
 * Provides data access operations for household members and building residents.
 */
@Repository
public interface ResidentRepository extends JpaRepository<Resident, Long> {

    /**
     * Retrieves all residents belonging to a specific apartment.
     *
     * @param apartmentId the ID of the apartment
     * @return a list of residents residing in the specified apartment
     */
    List<Resident> findByApartmentId(Long apartmentId);

    Page<Resident> findByApartmentId(Long apartmentId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r where r.id = :id")
    Optional<Resident> findForUpdateById(@Param("id") Long id);

    @Query("""
            select r from Resident r where r.apartment.id = :apartmentId
              and (r.residencyStatus is null or r.residencyStatus not in ('DA_CHUYEN_DI', 'DA_KHAI_TU'))
            """)
    Page<Resident> findAssignedResidents(Long apartmentId, Pageable pageable);

    /**
     * Retrieves a resident by their Citizen Identity Card (CCCD) number.
     *
     * @param cccd the citizen identification number
     * @return an {@link Optional} containing the matching resident, or empty if not found
     */
    Optional<Resident> findByCccd(String cccd);

    /**
     * Searches for residents whose full name contains the given keyword, ignoring case.
     *
     * @param fullName the search keyword for the resident's name
     * @return a list of matching residents
     */
    List<Resident> findByFullNameContainingIgnoreCase(String fullName);

    /**
     * Retrieves all residents with a specific residency status.
     *
     * @param residencyStatus the residency status (e.g., PERMANENT, TEMPORARY, MOVED_OUT)
     * @return a list of residents matching the given status
     */
    List<Resident> findByResidencyStatus(String residencyStatus);

    long countByResidencyStatus(String residencyStatus);
}
