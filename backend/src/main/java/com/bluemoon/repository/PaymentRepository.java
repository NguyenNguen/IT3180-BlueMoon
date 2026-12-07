package com.bluemoon.repository;

import com.bluemoon.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing {@link Payment} entities.
 * Handles fee collection records, payment statuses, and transaction receipts.
 */
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /**
     * Retrieves all payment records belonging to a specific apartment.
     *
     * @param apartmentId the ID of the apartment
     * @return a list of payments made by or billed to the apartment
     */
    List<Payment> findByApartmentId(Long apartmentId);

    /**
     * Retrieves all payment records associated with a specific fee campaign.
     *
     * @param campaignId the ID of the fee campaign
     * @return a list of payments under the specified campaign
     */
    List<Payment> findByCampaignId(Long campaignId);

    /**
     * Retrieves the specific payment record for an apartment within a given fee campaign.
     *
     * @param apartmentId the ID of the apartment
     * @param campaignId  the ID of the fee campaign
     * @return an {@link Optional} containing the payment record, or empty if not found
     */
    Optional<Payment> findByApartmentIdAndCampaignId(Long apartmentId, Long campaignId);

    /**
     * Retrieves all payment records matching a specific payment status.
     *
     * @param status the payment status (e.g., PAID, UNPAID, PARTIAL)
     * @return a list of payments with the given status
     */
    List<Payment> findByStatus(String status);

    //Additional function
    // Check if an apartment already has a generated payment record in this campaign (prevents duplicates on repeated clicks)
    boolean existsByApartmentIdAndCampaignId(Long apartmentId, Long campaignId);

    // Check if a campaign already has any generated debts or payment transactions (prevents accidental deletion of active campaigns)
    boolean existsByCampaignId(Long campaignId);

    // Filter apartment payment records within a campaign by payment status (CHUA_NOP, NOP_MOT_PHAN, DA_NOP)
    List<Payment> findByCampaignIdAndStatus(Long campaignId, String status);
}