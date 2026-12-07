package com.bluemoon.repository;

import com.bluemoon.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing {@link FeeType} entities.
 * Manages definitions of mandatory service fees, management fees, and voluntary funds.
 */
@Repository
public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {

    /**
     * Retrieves all fee types belonging to a specific category.
     *
     * @param category the fee category (e.g., MANDATORY, VOLUNTARY)
     * @return a list of fee types in the given category
     */
    List<FeeType> findByCategory(String category);

    /**
     * Retrieves all currently active fee types available for billing campaigns.
     *
     * @return a list of active fee types
     */
    List<FeeType> findByIsActiveTrue();

    // Additional function
    // Check if a fee type name already exists (case-insensitive) before creating a new one to prevent duplicates
    boolean existsByNameIgnoreCase(String name);
}