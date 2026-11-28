package com.driveease.vehicle.repository;

import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.model.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);
    List<Vehicle> findByStatusOrderById(VehicleStatus status);
    List<Vehicle> findByCategoryOrderById(Category category);
    List<Vehicle> findByStatusAndCategoryOrderById(VehicleStatus status, Category category);
    List<Vehicle> findAllByOrderById();
}
