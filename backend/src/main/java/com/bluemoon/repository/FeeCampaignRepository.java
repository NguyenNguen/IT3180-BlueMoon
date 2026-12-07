package com.bluemoon.repository;

import com.bluemoon.entity.FeeCampaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing {@link FeeCampaign} entities.
 * Provides data access operations for monthly billing cycles and donation campaigns.
 */
@Repository
public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {

    /**
     * Retrieves all fee campaigns scheduled for a specific billing month and year.
     *
     * @param billingMonth the billing month (1-12)
     * @param billingYear  the billing year (e.g., 2026)
     * @return a list of fee campaigns for the specified period
     */
    List<FeeCampaign> findByBillingYearAndBillingMonth(Integer billingYear, Integer billingMonth);

    /**
     * Retrieves all fee campaigns associated with a specific fee type.
     *
     * @param feeTypeId the ID of the fee type
     * @return a list of fee campaigns under the specified fee type
     */
    List<FeeCampaign> findByFeeTypeId(Long feeTypeId);
}