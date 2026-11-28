package com.driveease.booking.repository;

import com.driveease.booking.model.Booking;
import com.driveease.booking.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Booking> findAllByOrderByCreatedAtDesc();

    List<Booking> findByVehicleIdOrderByStartDateDesc(Long vehicleId);

    /** Two half-open ranges [s1,e1) and [s2,e2) overlap iff s1 < e2 and e1 > s2. */
    @Query("""
           select count(b) > 0 from Booking b
           where b.vehicleId = :vehicleId
             and b.status in :statuses
             and b.startDate < :endDate
             and b.endDate > :startDate
           """)
    boolean existsOverlap(@Param("vehicleId") Long vehicleId,
                          @Param("startDate") LocalDate startDate,
                          @Param("endDate") LocalDate endDate,
                          @Param("statuses") Collection<BookingStatus> statuses);

    @Query("""
           select distinct b.vehicleId from Booking b
           where b.status in :statuses
             and b.startDate < :endDate
             and b.endDate > :startDate
           """)
    List<Long> findBookedVehicleIds(@Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate,
                                    @Param("statuses") Collection<BookingStatus> statuses);
}
