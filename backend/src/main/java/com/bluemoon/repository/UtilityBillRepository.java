package com.bluemoon.repository;

import com.bluemoon.entity.UtilityBill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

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

    boolean existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYear(
            Long apartmentId, String utilityType, Integer billingMonth, Integer billingYear
    );

    boolean existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYearAndIdNot(
            Long apartmentId, String utilityType, Integer billingMonth, Integer billingYear, Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UtilityBill u JOIN FETCH u.apartment WHERE u.id = :id")
    Optional<UtilityBill> findForUpdateById(@Param("id") Long id);

    @Query("SELECT u FROM UtilityBill u JOIN FETCH u.apartment WHERE u.id = :id")
    Optional<UtilityBill> findWithApartmentById(@Param("id") Long id);

    @Query("""
            SELECT u FROM UtilityBill u JOIN FETCH u.apartment a
            WHERE (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:apartmentCode IS NULL OR LOWER(a.apartmentCode) = LOWER(:apartmentCode))
              AND (:utilityType IS NULL OR u.utilityType = :utilityType)
              AND (:billingMonth IS NULL OR u.billingMonth = :billingMonth)
              AND (:billingYear IS NULL OR u.billingYear = :billingYear)
              AND (:status IS NULL OR u.status = :status)
            ORDER BY u.billingYear DESC, u.billingMonth DESC, u.id DESC
            """)
    List<UtilityBill> searchBills(
            @Param("apartmentId") Long apartmentId,
            @Param("apartmentCode") String apartmentCode,
            @Param("utilityType") String utilityType,
            @Param("billingMonth") Integer billingMonth,
            @Param("billingYear") Integer billingYear,
            @Param("status") String status
    );
}