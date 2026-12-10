package com.bluemoon.repository;

import com.bluemoon.entity.ResidencyAbsence;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ResidencyAbsenceRepository extends JpaRepository<ResidencyAbsence, Long> {

    Optional<ResidencyAbsence> findByDepartureResidentIdAndReturnEventIsNullAndTerminationEventIsNull(Long residentId);

    @EntityGraph(attributePaths = {"returnEvent", "terminationEvent"})
    List<ResidencyAbsence> findByIdIn(Collection<Long> ids);

    @Query("""
            select count(distinct resident.id)
            from ResidencyAbsence absence
            join absence.departure departed
            join departed.resident resident
            left join absence.returnEvent returned
            left join absence.terminationEvent terminated
            where departed.apartment is not null
              and (:apartmentId is null or departed.apartment.id = :apartmentId)
              and departed.startDate <= :date
              and (returned.id is null or returned.startDate > :date)
              and (terminated.id is null or terminated.startDate > :date)
              and exists (select m.id from ResidencyMembership m
                  where m.resident = resident and m.apartment = departed.apartment and m.startDate <= :date
                    and (m.endDate is null or m.endDate > :date))
            """)
    long countAbsentOn(@Param("apartmentId") Long apartmentId, @Param("date") LocalDate date);
}
