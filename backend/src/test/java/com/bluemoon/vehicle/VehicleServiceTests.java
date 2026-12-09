package com.bluemoon.vehicle;

import com.bluemoon.dto.vehicle.VehicleRequest;
import com.bluemoon.dto.vehicle.VehicleResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.Vehicle;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.VehicleRepository;
import com.bluemoon.service.VehicleService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTests {

    @Mock private VehicleRepository vehicleRepository;
    @Mock private ApartmentRepository apartmentRepository;

    @InjectMocks private VehicleService vehicleService;

    @Test
    void createsVehicleWithNormalizedPlateAndDefaultActiveStatus() {
        Apartment apartment = Apartment.builder()
                .id(1L)
                .apartmentCode("P1002")
                .status("OCCUPIED")
                .build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(vehicleRepository.existsByLicensePlateIgnoreCase("29A-123.45")).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> {
            Vehicle v = inv.getArgument(0);
            v.setId(10L);
            return v;
        });

        VehicleRequest request = new VehicleRequest();
        request.setApartmentId(1L);
        request.setLicensePlate("  29a-123.45 ");
        request.setVehicleType("xe_may");
        request.setOwnerName("  Trần Văn Nam ");

        VehicleResponse response = vehicleService.create(request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getApartmentCode()).isEqualTo("P1002");
        assertThat(response.getLicensePlate()).isEqualTo("29A-123.45");
        assertThat(response.getVehicleType()).isEqualTo("XE_MAY");
        assertThat(response.getOwnerName()).isEqualTo("Trần Văn Nam");
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getRegisteredDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void rejectsDuplicateLicensePlate() {
        Apartment apartment = Apartment.builder().id(1L).status("OCCUPIED").build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(vehicleRepository.existsByLicensePlateIgnoreCase("30K-112.23")).thenReturn(true);

        VehicleRequest request = new VehicleRequest();
        request.setApartmentId(1L);
        request.setLicensePlate("30k-112.23");
        request.setVehicleType("O_TO");

        assertThatThrownBy(() -> vehicleService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("30K-112.23");
    }

    @Test
    void rejectsRegisteringVehicleForVacantApartment() {
        Apartment vacant = Apartment.builder().id(5L).apartmentCode("P2008").status("VACANT").build();
        when(apartmentRepository.findById(5L)).thenReturn(Optional.of(vacant));

        VehicleRequest request = new VehicleRequest();
        request.setApartmentId(5L);
        request.setLicensePlate("29E1-999.99");
        request.setVehicleType("XE_MAY");

        assertThatThrownBy(() -> vehicleService.create(request))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsFutureRegisteredDate() {
        Apartment occupied = Apartment.builder().id(1L).status("OCCUPIED").build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(occupied));

        VehicleRequest request = new VehicleRequest();
        request.setApartmentId(1L);
        request.setLicensePlate("29E1-888.88");
        request.setVehicleType("XE_MAY");
        request.setRegisteredDate(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> vehicleService.create(request))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updatesVehicleAndRejectsMovingActiveVehicleToVacantApartment() {
        Apartment oldApt = Apartment.builder().id(1L).apartmentCode("K01").status("OCCUPIED").build();
        Apartment vacantApt = Apartment.builder().id(5L).apartmentCode("P2008").status("VACANT").build();
        Vehicle existing = Vehicle.builder()
                .id(7L)
                .apartment(oldApt)
                .licensePlate("29E1-123.45")
                .vehicleType("XE_MAY")
                .status("ACTIVE")
                .registeredDate(LocalDate.now().minusDays(10))
                .build();

        when(vehicleRepository.findWithApartmentById(7L)).thenReturn(Optional.of(existing));
        when(apartmentRepository.findById(5L)).thenReturn(Optional.of(vacantApt));

        VehicleRequest moveRequest = new VehicleRequest();
        moveRequest.setApartmentId(5L);
        moveRequest.setLicensePlate("29E1-123.45");
        moveRequest.setVehicleType("XE_MAY");
        moveRequest.setStatus("ACTIVE");

        assertThatThrownBy(() -> vehicleService.update(7L, moveRequest))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void deactivatesActiveVehicleAndRejectsDeactivatingAlreadyInactive() {
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").status("OCCUPIED").build();
        Vehicle active = Vehicle.builder()
                .id(3L)
                .apartment(apt)
                .licensePlate("29E1-123.45")
                .vehicleType("XE_MAY")
                .status("ACTIVE")
                .build();
        when(vehicleRepository.findWithApartmentById(3L)).thenReturn(Optional.of(active));
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        VehicleResponse deactivated = vehicleService.deactivate(3L);
        assertThat(deactivated.getStatus()).isEqualTo("INACTIVE");
        verify(vehicleRepository).save(active);

        assertThatThrownBy(() -> vehicleService.deactivate(3L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void throwsNotFoundWhenVehicleMissing() {
        when(vehicleRepository.findWithApartmentById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vehicleService.getById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
