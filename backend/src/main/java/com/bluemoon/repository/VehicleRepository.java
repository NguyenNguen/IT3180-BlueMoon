package com.bluemoon.repository;

import com.bluemoon.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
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
}