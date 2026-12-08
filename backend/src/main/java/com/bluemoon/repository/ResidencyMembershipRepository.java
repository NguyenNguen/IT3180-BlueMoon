package com.bluemoon.repository;

import com.bluemoon.entity.ResidencyMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface ResidencyMembershipRepository extends JpaRepository<ResidencyMembership, Long> {

    Optional<ResidencyMembership> findByResidentIdAndEndDateIsNull(Long residentId);

    boolean existsByResidentId(Long residentId);

    @Query("select min(m.startDate) from ResidencyMembership m where m.resident.id = :residentId")
    Optional<LocalDate> findEarliestStartDate(Long residentId);

    @Query("""
            select count(m) from ResidencyMembership m
            where m.apartment.id = :apartmentId and m.startDate <= :date
              and (m.endDate is null or m.endDate > :date)
            """)
    long countMembersOn(Long apartmentId, LocalDate date);

    @Query("""
            select count(r) > 0 from Resident r
            where r.apartment.id = :apartmentId
              and not exists (select m.id from ResidencyMembership m where m.resident = r)
              and (r.moveInDate is null or r.moveOutDate <= r.moveInDate or r.moveInDate <= :date)
              and (r.moveOutDate is null or r.moveOutDate > :date
                   or r.residencyStatus is null or r.residencyStatus <> 'DA_CHUYEN_DI')
            """)
    boolean hasUnresolvedMembership(Long apartmentId, LocalDate date);
}
