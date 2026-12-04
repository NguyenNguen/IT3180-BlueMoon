package com.bluemoon.repository;

import com.bluemoon.entity.UtilityBill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing {@link UtilityBill} entities.
 * Handles third-party utility bills (electricity, water, internet) collected on behalf of providers.
 */
@Repository
public interface UtilityBillRepository extends JpaRepository<UtilityBill, Long> {

    /**
     * Retrieves all utility bills associated with a specific apartment.
     *
     * @param apartmentId the ID of the apartment
     * @return a list of utility bills for the apartment
     */
    List<UtilityBill> findByApartmentId(Long apartmentId);

    /**
     * Retrieves all utility bills for a given billing month and year.
     *
     * @param billingMonth the billing month (1-12)
     * @param billingYear  the billing year
     * @return a list of utility bills for the specified billing period
     */
    List<UtilityBill> findByBillingMonthAndBillingYear(Integer billingMonth, Integer billingYear);

    /**
     * Retrieves utility bills for a specific apartment within a given billing month and year.
     *
     * @param apartmentId  the ID of the apartment
     * @param billingMonth the billing month (1-12)
     * @param billingYear  the billing year
     * @return a list of matching utility bills
     */
    List<UtilityBill> findByApartmentIdAndBillingMonthAndBillingYear(
            Long apartmentId, Integer billingMonth, Integer billingYear
    );

    /**
     * Retrieves all utility bills matching a specific payment status.
     *
     * @param status the payment status (e.g., PAID, UNPAID)
     * @return a list of utility bills with the given status
     */
    List<UtilityBill> findByStatus(String status);
}