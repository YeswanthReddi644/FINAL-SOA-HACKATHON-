package com.driveease.vehicle;




import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.driveease.vehicle.dto.Dtos.StatusUpdateRequest;
import com.driveease.vehicle.dto.Dtos.VehicleRequest;
import com.driveease.vehicle.exception.ApiException;
import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.model.VehicleStatus;
import com.driveease.vehicle.repository.VehicleRepository;
import com.driveease.vehicle.service.VehicleService;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    private VehicleRepository repo;

    @InjectMocks
    private VehicleService service;

    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        vehicle = createVehicle();
    }

    private Vehicle createVehicle() {
        Vehicle v = new Vehicle();
        v.setRegistrationNumber("KA01AB1234");
        v.setMake("Toyota");
        v.setModel("Camry");
        v.setYear(2024);
        v.setCategory(Category.SEDAN);
        v.setDailyRate(new BigDecimal("2500.00"));
        v.setStatus(VehicleStatus.AVAILABLE);
        v.setOdometerKm(10000);
        return v;
    }

    private VehicleRequest createRequest() {
        return new VehicleRequest(
                "KA01AB1234",
                "Toyota",
                "Camry",
                2024,
                Category.SEDAN,
                new BigDecimal("2500.00"),
                10000
        );
    }

    // ================= SEARCH TESTS =================

    @Test
    void searchWithoutFiltersReturnsAllVehicles() {
        when(repo.findAllByOrderById()).thenReturn(List.of(vehicle));

        List<Vehicle> result = service.search(null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRegistrationNumber())
                .isEqualTo("KA01AB1234");

        verify(repo).findAllByOrderById();
    }

    @Test
    void searchByStatus() {
        when(repo.findByStatusOrderById(VehicleStatus.AVAILABLE))
                .thenReturn(List.of(vehicle));

        List<Vehicle> result =
                service.search(VehicleStatus.AVAILABLE, null);

        assertThat(result).hasSize(1);
        verify(repo).findByStatusOrderById(VehicleStatus.AVAILABLE);
    }

    @Test
    void searchByCategory() {
        when(repo.findByCategoryOrderById(Category.SEDAN))
                .thenReturn(List.of(vehicle));

        List<Vehicle> result = service.search(null, Category.SEDAN);

        assertThat(result).hasSize(1);
        verify(repo).findByCategoryOrderById(Category.SEDAN);
    }

    @Test
    void searchByStatusAndCategory() {
        when(repo.findByStatusAndCategoryOrderById(
                VehicleStatus.AVAILABLE, Category.SEDAN))
                .thenReturn(List.of(vehicle));

        List<Vehicle> result =
                service.search(VehicleStatus.AVAILABLE, Category.SEDAN);

        assertThat(result).hasSize(1);
        verify(repo).findByStatusAndCategoryOrderById(
                VehicleStatus.AVAILABLE, Category.SEDAN);
    }

    // ================= GET TESTS =================

    @Test
    void getExistingVehicle() {
        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));

        Vehicle result = service.get(1L);

        assertThat(result).isNotNull();
        assertThat(result.getMake()).isEqualTo("Toyota");
    }

    @Test
    void getMissingVehicleThrowsException() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Vehicle 99 not found");
    }

    // ================= CREATE TESTS =================

    @Test
    void createVehicleSuccessfully() {
        VehicleRequest request = new VehicleRequest(
                " ka01ab1234 ",
                " Toyota ",
                " Camry ",
                2024,
                Category.SEDAN,
                new BigDecimal("2500.00"),
                10000
        );

        when(repo.existsByRegistrationNumberIgnoreCase(" ka01ab1234 "))
                .thenReturn(false);

        when(repo.save(any(Vehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Vehicle result = service.create(request);

        assertThat(result.getRegistrationNumber()).isEqualTo("KA01AB1234");
        assertThat(result.getMake()).isEqualTo("Toyota");
        assertThat(result.getModel()).isEqualTo("Camry");
        assertThat(result.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);

        verify(repo).save(any(Vehicle.class));
    }

    @Test
    void createDuplicateRegistrationThrowsException() {
        VehicleRequest request = createRequest();

        when(repo.existsByRegistrationNumberIgnoreCase(
                request.registrationNumber()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Registration number already exists");

        verify(repo, never()).save(any(Vehicle.class));
    }

    // ================= UPDATE TESTS =================

    @Test
    void updateVehicleSuccessfully() {
        VehicleRequest request = new VehicleRequest(
                "KA02CD5678",
                "Honda",
                "City",
                2025,
                Category.SEDAN,
                new BigDecimal("3000.00"),
                12000
        );

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));
        when(repo.existsByRegistrationNumberIgnoreCase("KA02CD5678"))
                .thenReturn(false);
        when(repo.save(any(Vehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Vehicle result = service.update(1L, request);

        assertThat(result.getRegistrationNumber()).isEqualTo("KA02CD5678");
        assertThat(result.getMake()).isEqualTo("Honda");
        assertThat(result.getModel()).isEqualTo("City");
        assertThat(result.getDailyRate()).isEqualByComparingTo("3000.00");
    }

    @Test
    void updateDuplicateRegistrationThrowsException() {
        VehicleRequest request = new VehicleRequest(
                "KA02CD5678",
                "Honda",
                "City",
                2025,
                Category.SEDAN,
                new BigDecimal("3000.00"),
                12000
        );

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));
        when(repo.existsByRegistrationNumberIgnoreCase("KA02CD5678"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Registration number already exists");
    }

    @Test
    void updateMissingVehicleThrowsException() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, createRequest()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Vehicle 99 not found");
    }

    // ================= DELETE TESTS =================

    @Test
    void deleteVehicleSuccessfully() {
        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));

        service.delete(1L);

        verify(repo).delete(vehicle);
    }

    @Test
    void deleteRentedVehicleThrowsException() {
        vehicle.setStatus(VehicleStatus.RENTED);

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining(
                        "Cannot delete a vehicle that is currently rented");

        verify(repo, never()).delete(any(Vehicle.class));
    }

    @Test
    void deleteMissingVehicleThrowsException() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Vehicle 99 not found");
    }

    // ================= STATUS TESTS =================

    @Test
    void changeStatusValidTransition() {
        StatusUpdateRequest request =
                new StatusUpdateRequest(VehicleStatus.RENTED, 11000);

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));
        when(repo.save(any(Vehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Vehicle result = service.changeStatus(1L, request);

        assertThat(result.getStatus()).isEqualTo(VehicleStatus.RENTED);
        assertThat(result.getOdometerKm()).isEqualTo(11000);
    }

    @Test
    void changeStatusInvalidTransitionThrowsException() {
        vehicle.setStatus(VehicleStatus.RETIRED);

        StatusUpdateRequest request =
                new StatusUpdateRequest(VehicleStatus.RENTED, 11000);

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> service.changeStatus(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invalid status transition");
    }

    @Test
    void changeStatusSameStatusIsIdempotent() {
        StatusUpdateRequest request =
                new StatusUpdateRequest(VehicleStatus.AVAILABLE, 10000);

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));
        when(repo.save(any(Vehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Vehicle result = service.changeStatus(1L, request);

        assertThat(result.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);

        verify(repo).save(vehicle);
    }

    @Test
    void changeStatusOdometerCannotGoBackwards() {
        StatusUpdateRequest request =
                new StatusUpdateRequest(VehicleStatus.AVAILABLE, 9000);

        when(repo.findById(1L)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> service.changeStatus(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Odometer cannot go backwards");

        verify(repo, never()).save(any(Vehicle.class));
    }
}
