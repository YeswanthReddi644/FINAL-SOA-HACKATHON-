
package com.driveease.booking.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.driveease.booking.model.Driver;

public interface DriverRepository extends JpaRepository<Driver, Long> {

    List<Driver> findByAvailableTrueOrderByIdAsc();
}
