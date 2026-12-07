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

    Optional<ResidencyAbsence> findByDepartureResidentIdAndReturnEventIsNull(Long residentId);

    boolean existsByDepartureResidentIdAndReturnEventStartDateAfter(Long residentId, LocalDate date);

    @EntityGraph(attributePaths = "returnEvent")
    List<ResidencyAbsence> findByIdIn(Collection<Long> ids);

    @Query("""
            select count(distinct resident.id)
            from ResidencyAbsence absence
            join absence.departure departed
            join departed.resident resident
            left join absence.returnEvent returned
            where resident.apartment.id = :apartmentId
              and (resident.residencyStatus is null or resident.residencyStatus <> 'DA_CHUYEN_DI')
              and departed.startDate <= :date
              and (returned.id is null or returned.startDate > :date)
            """)
    long countAbsentOn(@Param("apartmentId") Long apartmentId, @Param("date") LocalDate date);
}
