package com.bluemoon.repository;

import com.bluemoon.entity.FeeCampaign;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link FeeCampaign} entities.
 * Provides data access operations for monthly billing cycles and donation campaigns.
 */
@Repository
public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {

    @Query("""
            SELECT c FROM FeeCampaign c
            JOIN FETCH c.feeType
            LEFT JOIN FETCH c.createdBy
            WHERE (:year IS NULL OR c.billingYear = :year)
              AND (:month IS NULL OR c.billingMonth = :month)
              AND (:feeTypeId IS NULL OR c.feeType.id = :feeTypeId)
            ORDER BY c.id
            """)
    List<FeeCampaign> search(@Param("year") Integer year, @Param("month") Integer month,
                             @Param("feeTypeId") Long feeTypeId);

    boolean existsByFeeTypeId(Long feeTypeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FeeCampaign c WHERE c.id = :id")
    Optional<FeeCampaign> findForUpdateById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM FeeCampaign c WHERE c.id = :id")
    Optional<FeeCampaign> findForCollectionById(@Param("id") Long id);

    @Query("""
            SELECT c FROM FeeCampaign c JOIN FETCH c.feeType ft
            WHERE UPPER(ft.category) = UPPER(:category)
              AND (:year IS NULL OR c.billingYear = :year)
            ORDER BY c.billingYear DESC, c.id DESC
            """)
    List<FeeCampaign> findByFeeTypeCategoryAndOptionalYear(
            @Param("category") String category,
            @Param("year") Integer year
    );
}
