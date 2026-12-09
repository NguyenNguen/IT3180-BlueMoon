package com.bluemoon.repository;

import com.bluemoon.entity.Apartment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link Apartment} entities.
 * Handles persistence operations for apartment units within the BlueMoon building.
 */
@Repository
public interface ApartmentRepository extends JpaRepository<Apartment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.id = :id")
    Optional<Apartment> findForCollectionById(Long id);

    /**
     * Retrieves an apartment by its unique unit code (e.g., "P1002").
     *
     * @param apartmentCode the unique apartment code
     * @return an {@link Optional} containing the matching apartment, or empty if not found
     */
    Optional<Apartment> findByApartmentCode(String apartmentCode);

    Page<Apartment> findByApartmentCode(String apartmentCode, Pageable pageable);

    /**
     * Checks whether an apartment with the specified unit code exists.
     *
     * @param apartmentCode the unique apartment code to verify
     * @return {@code true} if the apartment code is already registered, {@code false} otherwise
     */
    boolean existsByApartmentCode(String apartmentCode);

    /**
     * Retrieves all apartments located on a specific floor.
     *
     * @param floor the floor number
     * @return a list of apartments on the specified floor
     */
    List<Apartment> findByFloor(Integer floor);

    /**
     * Retrieves all apartments matching a specific occupancy status.
     *
     * @param status the occupancy status (e.g., OCCUPIED, VACANT)
     * @return a list of apartments with the given status
     */
    List<Apartment> findByStatus(String status);

    long countByStatus(String status);
}
