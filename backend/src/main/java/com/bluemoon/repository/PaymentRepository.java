package com.bluemoon.repository;

import com.bluemoon.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Repository interface for managing {@link Payment} entities.
 * Handles fee collection records, payment statuses, and transaction receipts.
 */
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /**
     * Retrieves the specific payment record for an apartment within a given fee campaign.
     *
     * @param apartmentId the ID of the apartment
     * @param campaignId  the ID of the fee campaign
     * @return an {@link Optional} containing the payment record, or empty if not found
     */
    Optional<Payment> findByApartmentIdAndCampaignId(Long apartmentId, Long campaignId);

    @Query("SELECT p.apartment.id FROM Payment p WHERE p.campaign.id = :campaignId")
    Set<Long> findBilledApartmentIds(@Param("campaignId") Long campaignId);

    boolean existsByCampaignId(Long campaignId);

    @Query("""
            SELECT p FROM Payment p
            JOIN FETCH p.apartment
            JOIN FETCH p.campaign
            LEFT JOIN FETCH p.collectedBy
            WHERE (:campaignId IS NULL OR p.campaign.id = :campaignId)
              AND (:apartmentId IS NULL OR p.apartment.id = :apartmentId)
              AND (:status IS NULL OR p.status = :status)
            ORDER BY p.id
            """)
    List<Payment> search(@Param("campaignId") Long campaignId, @Param("apartmentId") Long apartmentId,
                         @Param("status") String status);

    @Query("""
            SELECT p FROM Payment p
            JOIN FETCH p.apartment a
            JOIN FETCH p.campaign c
            JOIN FETCH c.feeType ft
            LEFT JOIN FETCH p.collectedBy
            WHERE ft.category IN :feeCategories
              AND (:campaignId IS NULL OR c.id = :campaignId)
              AND (:billingYear IS NULL OR c.billingYear = :billingYear)
              AND (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
              AND (:status IS NULL OR p.status = :status)
              AND (:apartmentCode IS NULL OR LOWER(a.apartmentCode) = LOWER(:apartmentCode))
            ORDER BY c.billingYear DESC, c.billingMonth DESC, a.apartmentCode ASC
            """)
    List<Payment> findMandatoryPaymentsForStatistics(
            @Param("feeCategories") Set<String> feeCategories,
            @Param("campaignId") Long campaignId,
            @Param("billingYear") Integer billingYear,
            @Param("billingMonth") Integer billingMonth,
            @Param("status") String status,
            @Param("apartmentCode") String apartmentCode
    );

    @Query("""
            SELECT p FROM Payment p
            JOIN FETCH p.apartment a
            JOIN FETCH p.campaign c
            JOIN FETCH c.feeType ft
            LEFT JOIN FETCH p.collectedBy
            WHERE c.id = :campaignId
            ORDER BY p.paymentDate DESC, p.id DESC
            """)
    List<Payment> findDetailedByCampaignId(@Param("campaignId") Long campaignId);

    @Query("""
            SELECT p FROM Payment p
            JOIN FETCH p.apartment a
            JOIN FETCH p.campaign c
            JOIN FETCH c.feeType ft
            LEFT JOIN FETCH p.collectedBy
            WHERE a.id = :apartmentId
            ORDER BY c.billingYear DESC, c.billingMonth DESC, p.id DESC
            """)
    List<Payment> findDetailedByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("""
            SELECT p FROM Payment p
            JOIN FETCH p.campaign c
            WHERE (:billingYear IS NULL OR c.billingYear = :billingYear)
              AND (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
            """)
    List<Payment> findByBillingPeriod(
            @Param("billingYear") Integer billingYear,
            @Param("billingMonth") Integer billingMonth
    );
}
