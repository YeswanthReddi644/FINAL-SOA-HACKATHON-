package com.driveease.vehicle;

import com.driveease.vehicle.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class VehicleApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;

    private String admin() { return "Bearer " + jwt.generate(1L, "admin", "ADMIN"); }
    private String customer() { return "Bearer " + jwt.generate(2L, "customer1", "CUSTOMER"); }
    private String service() { return "Bearer " + jwt.generate(0L, "booking-service", "SERVICE"); }

    private static String vehicleJson(String reg) {
        return """
            {"registrationNumber":"%s","make":"Kia","model":"Seltos","year":2024,
             "category":"SUV","dailyRate":2800.00,"odometerKm":500}
            """.formatted(reg);
    }

    private long createVehicle(String reg) throws Exception {
        String body = mvc.perform(post("/api/vehicles").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(vehicleJson(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/vehicles")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCanListButNotCreate() throws Exception {
        mvc.perform(get("/api/vehicles").header("Authorization", customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(5)));
        mvc.perform(post("/api/vehicles").header("Authorization", customer())
                        .contentType(MediaType.APPLICATION_JSON).content(vehicleJson("TS09ZZ0001")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCreatesVehicleAndDuplicateRegistrationIsRejected() throws Exception {
        createVehicle("TS09ZZ0002");
        mvc.perform(post("/api/vehicles").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(vehicleJson("ts09zz0002")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidVehicleReturns400() throws Exception {
        mvc.perform(post("/api/vehicles").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registrationNumber\":\"\",\"make\":\"x\",\"model\":\"y\",\"year\":1800,"
                                + "\"category\":\"SUV\",\"dailyRate\":-5}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void availabilityListOnlyShowsAvailableVehicles() throws Exception {
        long id = createVehicle("TS09ZZ0003");
        mvc.perform(put("/api/vehicles/" + id + "/status").header("Authorization", service())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RENTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RENTED"));

        mvc.perform(get("/api/vehicles/available").header("Authorization", customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]", hasSize(0)));
        mvc.perform(get("/api/vehicles?status=RENTED").header("Authorization", customer()))
                .andExpect(jsonPath("$[?(@.id == " + id + ")]", hasSize(1)));
    }

    @Test
    void lifecycleRulesAreEnforced() throws Exception {
        long id = createVehicle("TS09ZZ0004");
        String url = "/api/vehicles/" + id + "/status";

        // AVAILABLE -> MAINTENANCE -> RETIRED is legal, RETIRED -> AVAILABLE is not
        mvc.perform(put(url).header("Authorization", admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"MAINTENANCE\"}")).andExpect(status().isOk());
        mvc.perform(put(url).header("Authorization", admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RETIRED\"}")).andExpect(status().isOk());
        mvc.perform(put(url).header("Authorization", admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"AVAILABLE\"}")).andExpect(status().isConflict());
    }

    @Test
    void customersCannotChangeVehicleStatus() throws Exception {
        long id = createVehicle("TS09ZZ0005");
        mvc.perform(put("/api/vehicles/" + id + "/status").header("Authorization", customer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RENTED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void odometerCannotDecrease() throws Exception {
        long id = createVehicle("TS09ZZ0006"); // created with 500 km
        mvc.perform(put("/api/vehicles/" + id + "/status").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\",\"odometerKm\":100}"))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownVehicleReturns404() throws Exception {
        mvc.perform(get("/api/vehicles/999999").header("Authorization", customer()))
                .andExpect(status().isNotFound());
    }
}
