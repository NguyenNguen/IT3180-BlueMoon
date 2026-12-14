package com.bluemoon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "residency_absences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResidencyAbsence {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "departure_log_id")
    private ResidencyLog departure;

    @Column(name = "expected_return_date")
    private LocalDate expectedReturnDate;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_log_id", unique = true)
    private ResidencyLog returnEvent;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "termination_log_id", unique = true)
    private ResidencyLog terminationEvent;

    public ResidencyAbsence(ResidencyLog departure, LocalDate expectedReturnDate) {
        this.departure = departure;
        this.expectedReturnDate = expectedReturnDate;
    }

    public void close(ResidencyLog returnEvent) {
        this.returnEvent = returnEvent;
    }

    public void terminate(ResidencyLog terminationEvent) {
        this.terminationEvent = terminationEvent;
    }
}
