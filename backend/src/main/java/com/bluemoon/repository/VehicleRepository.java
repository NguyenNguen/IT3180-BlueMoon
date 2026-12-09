package com.bluemoon.repository;

import com.bluemoon.entity.Vehicle;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link Vehicle} entities.
 * Handles persistence operations for resident vehicles and parking registrations.
 */
@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    /**
     * Retrieves all vehicles registered to a specific apartment.
     *
     * @param apartmentId the ID of the apartment
     * @return a list of vehicles associated with the apartment
     */
    List<Vehicle> findByApartmentId(Long apartmentId);

    /**
     * Retrieves a vehicle by its unique license plate number.
     *
     * @param licensePlate the vehicle's license plate
     * @return an {@link Optional} containing the matching vehicle, or empty if not found
     */
    Optional<Vehicle> findByLicensePlate(String licensePlate);

    /**
     * Checks whether a vehicle with the specified license plate is already registered.
     *
     * @param licensePlate the license plate to check
     * @return {@code true} if the license plate exists, {@code false} otherwise
     */
    boolean existsByLicensePlate(String licensePlate);

    /**
     * Retrieves all vehicles for a specific apartment filtered by registration status.
     *
     * @param apartmentId the ID of the apartment
     * @param status      the vehicle status (e.g., ACTIVE, INACTIVE)
     * @return a list of matching vehicles
     */
    List<Vehicle> findByApartmentIdAndStatus(Long apartmentId, String status);

    // Additional function
    // Count active vehicles ('ACTIVE') by type ('XE_MAY' or 'O_TO') for a given apartment to automatically calculate monthly parking fees
    long countByApartmentIdAndVehicleTypeAndStatus(Long apartmentId, String vehicleType, String status);

    boolean existsByLicensePlateIgnoreCase(String licensePlate);

    boolean existsByLicensePlateIgnoreCaseAndIdNot(String licensePlate, Long id);

    long countByStatus(String status);

    long countByVehicleTypeAndStatus(String vehicleType, String status);

    @Query("SELECT v FROM Vehicle v JOIN FETCH v.apartment WHERE v.id = :id")
    Optional<Vehicle> findWithApartmentById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Vehicle v WHERE v.id = :id")
    Optional<Vehicle> findForUpdateById(@Param("id") Long id);

    @Query("""
            SELECT v FROM Vehicle v JOIN FETCH v.apartment a
            WHERE (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:apartmentCode IS NULL OR LOWER(a.apartmentCode) = LOWER(:apartmentCode))
              AND (:vehicleType IS NULL OR v.vehicleType = :vehicleType)
              AND (:status IS NULL OR v.status = :status)
              AND (:licensePlate IS NULL OR LOWER(v.licensePlate) LIKE LOWER(CONCAT('%', :licensePlate, '%')))
            ORDER BY v.id DESC
            """)
    List<Vehicle> searchVehicles(
            @Param("apartmentId") Long apartmentId,
            @Param("apartmentCode") String apartmentCode,
            @Param("vehicleType") String vehicleType,
            @Param("status") String status,
            @Param("licensePlate") String licensePlate
    );
}
