package com.driveease.vehicle;




import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.driveease.vehicle.model.Category;
import com.driveease.vehicle.model.Vehicle;
import com.driveease.vehicle.model.VehicleStatus;
import com.driveease.vehicle.repository.VehicleRepository;
import com.driveease.vehicle.security.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
class VehicleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VehicleRepository repository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String customerToken;
    private String serviceToken;

    @BeforeEach
    void setup() {
        repository.deleteAll();

        adminToken = jwtService.generate(1L, "admin", "ADMIN");
        customerToken = jwtService.generate(2L, "customer1", "CUSTOMER");
        serviceToken = jwtService.generate(3L, "service", "SERVICE");
    }

    private Vehicle saveVehicle(String registration, VehicleStatus status) {
        Vehicle v = new Vehicle();
        v.setRegistrationNumber(registration);
        v.setMake("Toyota");
        v.setModel("Innova");
        v.setYear(2024);
        v.setCategory(Category.SUV);
        v.setDailyRate(new BigDecimal("1500.00"));
        v.setStatus(status);
        v.setOdometerKm(10000);
        return repository.save(v);
    }

    // 1. Get all vehicles

    @Test
    void getAllVehicles_authenticatedUser_returns200() throws Exception {
        saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        mockMvc.perform(get("/api/vehicles")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].registrationNumber").value("TEST001"));
    }

    // 2. Filter vehicles by status

    @Test
    void filterByStatus_returnsMatchingVehicles() throws Exception {
        saveVehicle("TEST001", VehicleStatus.AVAILABLE);
        saveVehicle("TEST002", VehicleStatus.RENTED);

        mockMvc.perform(get("/api/vehicles")
                .param("status", "AVAILABLE")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    // 3. Filter by category

    @Test
    void filterByCategory_returnsMatchingVehicles() throws Exception {
        saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        mockMvc.perform(get("/api/vehicles")
                .param("category", "SUV")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // 4. Available endpoint

    @Test
    void getAvailableVehicles_returnsAvailableVehicles() throws Exception {
        saveVehicle("TEST001", VehicleStatus.AVAILABLE);
        saveVehicle("TEST002", VehicleStatus.RENTED);

        mockMvc.perform(get("/api/vehicles/available")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    // 5. Get vehicle by ID

    @Test
    void getVehicleById_returnsVehicle() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        mockMvc.perform(get("/api/vehicles/" + v.getId())
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationNumber").value("TEST001"));
    }

    // 6. Missing vehicle

    @Test
    void getMissingVehicle_returns404() throws Exception {
        mockMvc.perform(get("/api/vehicles/99999")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound());
    }

    // 7. Create vehicle as ADMIN

    @Test
    void createVehicle_asAdmin_returns201() throws Exception {
        String json = """
                {
                  "registrationNumber": "new001",
                  "make": "Honda",
                  "model": "City",
                  "year": 2024,
                  "category": "SEDAN",
                  "dailyRate": 1200.00,
                  "odometerKm": 5000
                }
                """;

        mockMvc.perform(post("/api/vehicles")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationNumber").value("NEW001"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    // 8. Customer cannot create

    @Test
    void createVehicle_asCustomer_returns403() throws Exception {
        String json = """
                {
                  "registrationNumber": "NEW001",
                  "make": "Honda",
                  "model": "City",
                  "year": 2024,
                  "category": "SEDAN",
                  "dailyRate": 1200.00,
                  "odometerKm": 5000
                }
                """;

        mockMvc.perform(post("/api/vehicles")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isForbidden());
    }

    // 9. Duplicate registration

    @Test
    void createDuplicateVehicle_returns409() throws Exception {
        saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "registrationNumber": "TEST001",
                  "make": "Honda",
                  "model": "City",
                  "year": 2024,
                  "category": "SEDAN",
                  "dailyRate": 1200.00,
                  "odometerKm": 5000
                }
                """;

        mockMvc.perform(post("/api/vehicles")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isConflict());
    }

    // 10. Validation failure

    @Test
    void createVehicle_invalidRequest_returns400() throws Exception {
        String json = """
                {
                  "registrationNumber": "",
                  "make": "",
                  "model": "",
                  "year": 1800,
                  "category": "SUV",
                  "dailyRate": 0,
                  "odometerKm": -1
                }
                """;

        mockMvc.perform(post("/api/vehicles")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    // 11. Update vehicle

    @Test
    void updateVehicle_asAdmin_returns200() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "registrationNumber": "TEST001",
                  "make": "Toyota",
                  "model": "Fortuner",
                  "year": 2025,
                  "category": "SUV",
                  "dailyRate": 2000.00,
                  "odometerKm": 12000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId())
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("Fortuner"));
    }

    // 12. Customer cannot update

    @Test
    void updateVehicle_asCustomer_returns403() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "registrationNumber": "TEST001",
                  "make": "Toyota",
                  "model": "Fortuner",
                  "year": 2025,
                  "category": "SUV",
                  "dailyRate": 2000.00,
                  "odometerKm": 12000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId())
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isForbidden());
    }

    // 13. Delete vehicle

    @Test
    void deleteVehicle_asAdmin_returns204() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        mockMvc.perform(delete("/api/vehicles/" + v.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    // 14. Cannot delete rented vehicle

    @Test
    void deleteRentedVehicle_returns409() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.RENTED);

        mockMvc.perform(delete("/api/vehicles/" + v.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
    }

    // 15. Status change by ADMIN

    @Test
    void changeStatus_asAdmin_returns200() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "status": "RENTED",
                  "odometerKm": 11000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId() + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RENTED"));
    }

    // 16. Status change by SERVICE role

    @Test
    void changeStatus_asServiceRole_returns200() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "status": "MAINTENANCE",
                  "odometerKm": 11000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId() + "/status")
                .header("Authorization", "Bearer " + serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));
    }

    // 17. Customer cannot change status

    @Test
    void changeStatus_asCustomer_returns403() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "status": "RENTED",
                  "odometerKm": 11000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId() + "/status")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isForbidden());
    }

    // 18. Odometer cannot go backwards

    @Test
    void changeStatusOdometerBackwards_returns409() throws Exception {
        Vehicle v = saveVehicle("TEST001", VehicleStatus.AVAILABLE);

        String json = """
                {
                  "status": "MAINTENANCE",
                  "odometerKm": 5000
                }
                """;

        mockMvc.perform(put("/api/vehicles/" + v.getId() + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isConflict());
    }

    // 19. Unauthenticated request

    @Test
    void getVehicles_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isUnauthorized());
    }

    // 20. Invalid token

    @Test
    void getVehicles_invalidToken_returns401() throws Exception {
        mockMvc.perform(get("/api/vehicles")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }
}
