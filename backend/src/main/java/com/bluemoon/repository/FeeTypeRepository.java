package com.bluemoon.repository;

import com.bluemoon.entity.FeeType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link FeeType} entities.
 * Manages definitions of mandatory service fees, management fees, and voluntary funds.
 */
@Repository
public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {

    @Query("""
            SELECT f FROM FeeType f
            WHERE (:category IS NULL OR f.category = :category)
              AND (:activeOnly = false OR f.isActive = true)
            ORDER BY f.id
            """)
    List<FeeType> search(@Param("category") String category, @Param("activeOnly") boolean activeOnly);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT f FROM FeeType f WHERE f.id = :id")
    Optional<FeeType> findForCampaignCreation(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FeeType f WHERE f.id = :id")
    Optional<FeeType> findForUpdateById(@Param("id") Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
