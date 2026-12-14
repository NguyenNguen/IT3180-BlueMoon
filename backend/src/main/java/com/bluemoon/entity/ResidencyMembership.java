package com.bluemoon.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "residency_memberships")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResidencyMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id")
    private Resident resident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id")
    private Apartment apartment;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    public ResidencyMembership(Resident resident, Apartment apartment, LocalDate startDate) {
        this.resident = resident;
        this.apartment = apartment;
        this.startDate = startDate;
    }

    public void close(LocalDate endDate) {
        this.endDate = endDate;
    }
}
