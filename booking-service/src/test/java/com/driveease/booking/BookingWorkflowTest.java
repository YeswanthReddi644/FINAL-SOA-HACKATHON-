package com.driveease.booking;

import com.driveease.booking.client.VehicleClient;
import com.driveease.booking.client.VehicleDto;
import com.driveease.booking.client.VehicleStatusUpdate;
import com.driveease.booking.repository.BookingRepository;
import com.driveease.booking.security.JwtService;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of the booking workflow through the real controllers, security filter, service and H2.
 * Only the remote vehicle-service (Feign client) and the clock are replaced.
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class BookingWorkflowTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-12-01T09:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired BookingRepository bookings;
    @Autowired MutableClock clock;
    @MockBean VehicleClient vehicleClient;

    String admin;
    String alice;
    String bob;

    @BeforeEach
    void setUp() {
        bookings.deleteAll();
        clock.setDate(TODAY);
        admin = "Bearer " + jwt.generate(1L, "admin", "ADMIN");
        alice = "Bearer " + jwt.generate(2L, "alice", "CUSTOMER");
        bob = "Bearer " + jwt.generate(3L, "bob", "CUSTOMER");
        when(vehicleClient.getVehicle(1L)).thenReturn(vehicle(1L, "AVAILABLE"));
        when(vehicleClient.updateStatus(anyLong(), any())).thenAnswer(inv ->
                vehicle(inv.getArgument(0), ((VehicleStatusUpdate) inv.getArgument(1)).status()));
    }

    static VehicleDto vehicle(Long id, String status) {
        return new VehicleDto(id, "AP39AB100" + id, "Honda", "City", 2022, "SEDAN",
                new BigDecimal("50.00"), status, 1000);
    }

    static String bookingJson(long vehicleId, LocalDate start, LocalDate end) {
        return "{\"vehicleId\":%d,\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(vehicleId, start, end);
    }

    /** Creates a booking as the given user and returns its id. */
    long book(String token, LocalDate start, LocalDate end) throws Exception {
        String body = mvc.perform(post("/api/bookings").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(bookingJson(1, start, end)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    // ------------------------------------------------------------ creation

    @Test
    void createsReservationAndComputesEstimate() throws Exception {
        mvc.perform(post("/api/bookings").header("Authorization", alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.plusDays(2), TODAY.plusDays(5))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.estimatedAmount").value(150.00)); // 3 days x 50
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY, TODAY.plusDays(1))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidDateRanges() throws Exception {
        // end before start
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.plusDays(3), TODAY.plusDays(1))))
                .andExpect(status().isBadRequest());
        // zero-length
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.plusDays(3), TODAY.plusDays(3))))
                .andExpect(status().isBadRequest());
        // in the past
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.minusDays(1), TODAY.plusDays(1))))
                .andExpect(status().isBadRequest());
        // missing field
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsVehicleUnderMaintenance() throws Exception {
        when(vehicleClient.getVehicle(1L)).thenReturn(vehicle(1L, "MAINTENANCE"));
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.plusDays(1), TODAY.plusDays(3))))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownVehicleReturns404() throws Exception {
        when(vehicleClient.getVehicle(99L)).thenThrow(notFound());
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(99, TODAY.plusDays(1), TODAY.plusDays(3))))
                .andExpect(status().isNotFound());
    }

    @Test
    void vehicleServiceOutageReturns503() throws Exception {
        when(vehicleClient.getVehicle(1L)).thenThrow(new RuntimeException("connection refused"));
        mvc.perform(post("/api/bookings").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, TODAY.plusDays(1), TODAY.plusDays(3))))
                .andExpect(status().isServiceUnavailable());
    }

    // ------------------------------------------------------ overlap prevention

    @Test
    void overlappingBookingIsRejected() throws Exception {
        book(alice, TODAY.plusDays(2), TODAY.plusDays(6));

        // fully inside, overlapping start, overlapping end, enclosing, identical
        LocalDate[][] clashes = {
                {TODAY.plusDays(3), TODAY.plusDays(4)},
                {TODAY.plusDays(1), TODAY.plusDays(3)},
                {TODAY.plusDays(5), TODAY.plusDays(8)},
                {TODAY.plusDays(1), TODAY.plusDays(9)},
                {TODAY.plusDays(2), TODAY.plusDays(6)},
        };
        for (LocalDate[] c : clashes) {
            mvc.perform(post("/api/bookings").header("Authorization", bob).contentType(MediaType.APPLICATION_JSON)
                            .content(bookingJson(1, c[0], c[1])))
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void backToBackBookingsAreAllowed() throws Exception {
        book(alice, TODAY.plusDays(2), TODAY.plusDays(5));
        book(bob, TODAY.plusDays(5), TODAY.plusDays(7));   // starts the day alice returns
        book(bob, TODAY.plusDays(0), TODAY.plusDays(2));   // ends the day alice picks up
    }

    @Test
    void cancelledBookingFreesTheDates() throws Exception {
        long id = book(alice, TODAY.plusDays(2), TODAY.plusDays(5));
        mvc.perform(post("/api/bookings/" + id + "/cancel").header("Authorization", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        book(bob, TODAY.plusDays(2), TODAY.plusDays(5));
    }

    // ---------------------------------------------------- pickup & return flow

    @Test
    void fullLifecycleOnTimeReturn() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(3)); // 3 days x 50 = 150

        mvc.perform(post("/api/bookings/" + id + "/pickup").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        verify(vehicleClient).updateStatus(eq(1L), argThat(u -> "RENTED".equals(u.status())));

        clock.setDate(TODAY.plusDays(3));
        when(vehicleClient.getVehicle(1L)).thenReturn(vehicle(1L, "RENTED"));
        mvc.perform(post("/api/bookings/" + id + "/return").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"endOdometerKm\":1450}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.lateFee").value(0.0))
                .andExpect(jsonPath("$.finalAmount").value(150.00))
                .andExpect(jsonPath("$.actualReturnDate").value(TODAY.plusDays(3).toString()));

        ArgumentCaptor<VehicleStatusUpdate> captor = ArgumentCaptor.forClass(VehicleStatusUpdate.class);
        verify(vehicleClient, times(2)).updateStatus(eq(1L), captor.capture());
        assertEquals("AVAILABLE", captor.getAllValues().get(1).status());
        assertEquals(1450, captor.getAllValues().get(1).odometerKm());
    }

    @Test
    void lateReturnIsChargedLateFee() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(3)); // base 150
        mvc.perform(post("/api/bookings/" + id + "/pickup").header("Authorization", admin)).andExpect(status().isOk());

        clock.setDate(TODAY.plusDays(5)); // 2 days late -> 2 x 50 x 1.5 = 150
        mvc.perform(post("/api/bookings/" + id + "/return").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateFee").value(150.00))
                .andExpect(jsonPath("$.finalAmount").value(300.00));
    }

    @Test
    void damagedVehicleGoesToMaintenanceOnReturn() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(2));
        mvc.perform(post("/api/bookings/" + id + "/pickup").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(post("/api/bookings/" + id + "/return").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"needsMaintenance\":true}"))
                .andExpect(status().isOk());
        verify(vehicleClient).updateStatus(eq(1L), argThat(u -> "MAINTENANCE".equals(u.status())));
    }

    @Test
    void pickupRulesAreEnforced() throws Exception {
        long future = book(alice, TODAY.plusDays(4), TODAY.plusDays(6));
        // too early
        mvc.perform(post("/api/bookings/" + future + "/pickup").header("Authorization", admin))
                .andExpect(status().isConflict());

        long now = book(bob, TODAY, TODAY.plusDays(2));
        // vehicle still out with another customer
        when(vehicleClient.getVehicle(1L)).thenReturn(vehicle(1L, "RENTED"));
        mvc.perform(post("/api/bookings/" + now + "/pickup").header("Authorization", admin))
                .andExpect(status().isConflict());

        // ok once available; picking up twice is rejected
        when(vehicleClient.getVehicle(1L)).thenReturn(vehicle(1L, "AVAILABLE"));
        mvc.perform(post("/api/bookings/" + now + "/pickup").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(post("/api/bookings/" + now + "/pickup").header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void cannotReturnBookingThatWasNeverPickedUp() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(2));
        mvc.perform(post("/api/bookings/" + id + "/return").header("Authorization", admin))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotCancelAfterPickup() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(2));
        mvc.perform(post("/api/bookings/" + id + "/pickup").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(post("/api/bookings/" + id + "/cancel").header("Authorization", alice))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------- authorization

    @Test
    void customersCannotPickupOrReturn() throws Exception {
        long id = book(alice, TODAY, TODAY.plusDays(2));
        mvc.perform(post("/api/bookings/" + id + "/pickup").header("Authorization", alice)).andExpect(status().isForbidden());
        mvc.perform(post("/api/bookings/" + id + "/return").header("Authorization", alice)).andExpect(status().isForbidden());
    }

    @Test
    void customersOnlySeeTheirOwnBookings() throws Exception {
        long aliceBooking = book(alice, TODAY.plusDays(1), TODAY.plusDays(2));
        book(bob, TODAY.plusDays(3), TODAY.plusDays(4));

        mvc.perform(get("/api/bookings").header("Authorization", alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/bookings").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/bookings/" + aliceBooking).header("Authorization", bob))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/bookings/" + aliceBooking + "/cancel").header("Authorization", bob))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/bookings/vehicle/1").header("Authorization", alice))
                .andExpect(status().isForbidden());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        mvc.perform(get("/api/bookings").header("Authorization", alice + "x"))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------- availability

    @Test
    void availabilityExcludesBookedAndUnbookableVehicles() throws Exception {
        when(vehicleClient.listVehicles(null)).thenReturn(List.of(
                vehicle(1L, "AVAILABLE"), vehicle(2L, "AVAILABLE"),
                vehicle(3L, "MAINTENANCE"), vehicle(4L, "RETIRED")));
        book(alice, TODAY.plusDays(2), TODAY.plusDays(5)); // books vehicle 1

        mvc.perform(get("/api/bookings/availability").header("Authorization", bob)
                        .param("startDate", TODAY.plusDays(3).toString())
                        .param("endDate", TODAY.plusDays(4).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(2));

        // a different window is free for vehicle 1 as well
        mvc.perform(get("/api/bookings/availability").header("Authorization", bob)
                        .param("startDate", TODAY.plusDays(5).toString())
                        .param("endDate", TODAY.plusDays(6).toString()))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void availabilityValidatesInput() throws Exception {
        mvc.perform(get("/api/bookings/availability").header("Authorization", bob)
                        .param("startDate", "not-a-date").param("endDate", "2026-12-05"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/bookings/availability").header("Authorization", bob))
                .andExpect(status().isBadRequest());
    }

    private static FeignException notFound() {
        feign.Request req = feign.Request.create(feign.Request.HttpMethod.GET, "http://vehicle-service/api/vehicles/99",
                java.util.Map.of(), null, java.nio.charset.StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("getVehicle",
                feign.Response.builder().status(404).reason("Not Found").request(req)
                        .headers(java.util.Map.of()).build());
    }
}
