
package com.driveease.booking;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.driveease.booking.client.VehicleDto;
import com.driveease.booking.client.VehicleGateway;
import com.driveease.booking.repository.BookingRepository;
import com.driveease.booking.security.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
class BookingIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookingRepository repo;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private VehicleGateway vehicles;

    @MockBean
    private Clock clock;

    private String adminToken;
    private String customerToken;
    private String anotherCustomerToken;

    private final Long vehicleId = 101L;

    private final LocalDate today = LocalDate.of(2026, 11, 29);

    @BeforeEach
    void setup() {

        repo.deleteAll();

        when(clock.instant()).thenReturn(
                Instant.parse("2026-11-29T00:00:00Z")
        );

        when(clock.getZone()).thenReturn(
                ZoneId.of("UTC")
        );

        adminToken = jwtService.generate(1L, "admin", "ADMIN");
        customerToken = jwtService.generate(2L, "customer", "CUSTOMER");
        anotherCustomerToken = jwtService.generate(3L, "customer2", "CUSTOMER");
    }

    private String adminAuth() {
        return "Bearer " + adminToken;
    }

    private String customerAuth() {
        return "Bearer " + customerToken;
    }

    private String anotherCustomerAuth() {
        return "Bearer " + anotherCustomerToken;
    }

    private VehicleDto availableVehicle() {

        return new VehicleDto(
                vehicleId,
                "AP01AB1234",
                "Toyota",
                "Innova",
                2024,
                "SUV",
                new BigDecimal("2000.00"),
                "AVAILABLE",
                10000
        );
    }

    private String bookingRequest(
            Long vehicleId,
            LocalDate startDate,
            LocalDate endDate) {

        return """
                {
                  "vehicleId": %d,
                  "startDate": "%s",
                  "endDate": "%s"
                }
                """.formatted(vehicleId, startDate, endDate);
    }

    private Long createBooking(String token, Long userId) throws Exception {

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());

        LocalDate start = today.plusDays(1 + (userId * 3));
        LocalDate end = start.plusDays(2);

        String response = mvc.perform(post("/api/bookings")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number bookingId = com.jayway.jsonpath.JsonPath.read(response, "$.id");

        return bookingId.longValue();
    }

    // 1. Spring application context loads successfully
    @Test
    void contextLoads() {
    }

    // 2. Customer can create a booking
    @Test
    void customerCanCreateBooking() throws Exception {

        LocalDate start = today.plusDays(1);
        LocalDate end = today.plusDays(3);

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());

        mvc.perform(post("/api/bookings")
                .header("Authorization", customerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleId").value(vehicleId))
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.username").value("customer"))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.estimatedAmount").value(4000.00));
    }

    // 3. Admin can create a booking
    @Test
    void adminCanCreateBooking() throws Exception {

        LocalDate start = today.plusDays(2);
        LocalDate end = today.plusDays(4);

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());

        mvc.perform(post("/api/bookings")
                .header("Authorization", adminAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.status").value("RESERVED"));
    }

    // 4. Past booking dates are rejected
    @Test
    void bookingDatesMustBeValid() throws Exception {

        LocalDate start = today.minusDays(1);
        LocalDate end = today.plusDays(2);

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());

        mvc.perform(post("/api/bookings")
                .header("Authorization", customerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isBadRequest());
    }

    // 5. Overlapping bookings for the same vehicle are rejected
    @Test
    void overlappingBookingIsRejected() throws Exception {

        LocalDate start = today.plusDays(1);
        LocalDate end = today.plusDays(4);

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());

        mvc.perform(post("/api/bookings")
                .header("Authorization", customerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/bookings")
                .header("Authorization", anotherCustomerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start.plusDays(1), end.plusDays(1))))
                .andExpect(status().isConflict());
    }

    // 6. Customer can view their own booking
    @Test
    void customerCanViewOwnBooking() throws Exception {

        Long id = createBooking(customerAuth(), 2L);

        mvc.perform(get("/api/bookings/" + id)
                .header("Authorization", customerAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.status").value("RESERVED"));
    }

    // 7. Customer cannot view another customer's booking
    @Test
    void customerCannotViewOtherBooking() throws Exception {

        Long id = createBooking(customerAuth(), 2L);

        mvc.perform(get("/api/bookings/" + id)
                .header("Authorization", anotherCustomerAuth()))
                .andExpect(status().isForbidden());
    }

    // 8. Customer sees only their own bookings
    @Test
    void customerSeesOnlyOwnBookings() throws Exception {

        createBooking(customerAuth(), 2L);
        createBooking(anotherCustomerAuth(), 3L);

        mvc.perform(get("/api/bookings")
                .header("Authorization", customerAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(2));
    }

    // 9. Admin can see all bookings
    @Test
    void adminCanSeeAllBookings() throws Exception {

        createBooking(customerAuth(), 2L);
        createBooking(anotherCustomerAuth(), 3L);

        mvc.perform(get("/api/bookings")
                .header("Authorization", adminAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // 10. Customer can cancel their own RESERVED booking
    @Test
    void customerCanCancelOwnBooking() throws Exception {

        Long id = createBooking(customerAuth(), 2L);

        mvc.perform(post("/api/bookings/" + id + "/cancel")
                .header("Authorization", customerAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    // 11. Unauthenticated user cannot create booking
    @Test
    void unauthenticatedUserCannotCreateBooking() throws Exception {

        mvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(
                        vehicleId,
                        today.plusDays(1),
                        today.plusDays(3))))
                .andExpect(status().isUnauthorized());
    }

    // 12. Invalid booking request is rejected
    @Test
    void invalidBookingRequestIsRejected() throws Exception {

        mvc.perform(post("/api/bookings")
                .header("Authorization", customerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "vehicleId": null,
                          "startDate": null,
                          "endDate": null
                        }
                        """))
                .andExpect(status().isBadRequest());
    }

    // 13. Non-existing booking returns 404
    @Test
    void missingBookingReturnsNotFound() throws Exception {

        mvc.perform(get("/api/bookings/99999")
                .header("Authorization", customerAuth()))
                .andExpect(status().isNotFound());
    }

    // 14. Only admin can see bookings for a specific vehicle
    @Test
    void onlyAdminCanViewBookingsForVehicle() throws Exception {

        createBooking(customerAuth(), 2L);

        mvc.perform(get("/api/bookings/vehicle/" + vehicleId)
                .header("Authorization", customerAuth()))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/bookings/vehicle/" + vehicleId)
                .header("Authorization", adminAuth()))
                .andExpect(status().isOk());
    }

    // 15. Customer cannot cancel another customer's booking
    @Test
    void customerCannotCancelOtherCustomersBooking() throws Exception {

        Long id = createBooking(customerAuth(), 2L);

        mvc.perform(post("/api/bookings/" + id + "/cancel")
                .header("Authorization", anotherCustomerAuth()))
                .andExpect(status().isForbidden());
    }

    // 16. Availability excludes vehicles with overlapping bookings
 // 16. Availability excludes vehicles with overlapping bookings
    @Test
    void availabilityExcludesBookedVehicle() throws Exception {

        LocalDate start = today.plusDays(1);
        LocalDate end = today.plusDays(3);

        when(vehicles.getVehicle(vehicleId)).thenReturn(availableVehicle());
        when(vehicles.listVehicles(null)).thenReturn(List.of(availableVehicle()));

        mvc.perform(post("/api/bookings")
                .header("Authorization", customerAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingRequest(vehicleId, start, end)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/bookings/availability")
                .header("Authorization", customerAuth())
                .param("startDate", start.toString())
                .param("endDate", end.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

}
