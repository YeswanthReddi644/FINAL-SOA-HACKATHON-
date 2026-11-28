package com.driveease.vehicle.config;

import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.repository.VehicleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

/** Seeds a small demo fleet when the table is empty. Disable with app.seed.enabled=false. */
@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedVehicles(VehicleRepository repo, @Value("${app.seed.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled || repo.count() > 0) return;
            add(repo, "AP39AB1001", "Maruti", "Swift", 2023, Category.ECONOMY, "1500.00", 12000);
            add(repo, "AP39AB1002", "Honda", "City", 2022, Category.SEDAN, "2200.00", 30500);
            add(repo, "AP39AB1003", "Hyundai", "Creta", 2023, Category.SUV, "3000.00", 18000);
            add(repo, "AP39AB1004", "Toyota", "Innova Crysta", 2021, Category.VAN, "3500.00", 54000);
            add(repo, "AP39AB1005", "BMW", "5 Series", 2024, Category.LUXURY, "8000.00", 6000);
        };
    }

    private static void add(VehicleRepository repo, String reg, String make, String model, int year,
                            Category category, String rate, int odometer) {
        Vehicle v = new Vehicle();
        v.setRegistrationNumber(reg);
        v.setMake(make);
        v.setModel(model);
        v.setYear(year);
        v.setCategory(category);
        v.setDailyRate(new BigDecimal(rate));
        v.setOdometerKm(odometer);
        repo.save(v);
    }
}
