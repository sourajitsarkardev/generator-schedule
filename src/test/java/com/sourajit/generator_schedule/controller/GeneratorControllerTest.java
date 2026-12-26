package com.sourajit.generator_schedule.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.exception.GeneratorNotFoundException;
import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.service.GeneratorService;

@WebMvcTest(GeneratorController.class)
public class GeneratorControllerTest {

    @Autowired
    private MockMvc mk;

    @MockitoBean
    private GeneratorService gs;

    // GET /api/generators/1 returns 200 and the JSON fields (stub the service).
    @Test
    public void getById_returnsGenerator() throws Exception {
        // Arrange
        GeneratorResponse resp = new GeneratorResponse(
                1L,
                "Unit-4",
                FuelType.WIND,
                287.0);

        when(gs.findById(1L)).thenReturn(resp);

        // Act & Assert
        mk.perform(get("/api/generators/get/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Unit-4"))
                .andExpect(jsonPath("$.fuelType").value("WIND"))
                .andExpect(jsonPath("$.capacityMw").value(287.0));
    }

    // GET for a missing id returns 404 (stub the service to throw).
    @Test
    public void getById_returns404() throws Exception {
        // Arrange
        when(gs.findById(99L))
                .thenThrow(new GeneratorNotFoundException(
                        "Generator not found with id: 99"));

        // Act
        mk.perform(get("/api/generators/get/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title")
                        .value("Generator Not Found"))
                .andExpect(jsonPath("$.status")
                        .value(404))
                .andExpect(jsonPath("$.detail")
                        .value("Generator not found with id: 99"))
                .andExpect(jsonPath("$.instance")
                        .value("/api/generators/get/99"));

    }

    // POST valid body returns 201 and a Location header.
    @Test
    public void create_returnsCreatedAndLocationHeader() throws Exception {
        // Arrange
        GeneratorResponse resp = new GeneratorResponse(
                10L,
                "Unit-8",
                FuelType.BIOGAS,
                7.0);

        when(gs.create(any(GeneratorRequest.class))).thenReturn(resp);

        // Act & Assert
        mk.perform(post("/api/generators/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Unit-8",
                            "fuelType": "BIOGAS",
                            "capacityMw": 7.0
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().string(
                        "Location",
                        endsWith("/api/generators/create/10")));
    }

    // POST with a blank name returns 400.
    @Test
    public void create_withBlankName_returnsBadRequest() throws Exception {
        // Arrange
        String requestBody = """
                {
                    "name": "",
                    "fuelType": "COAL",
                    "capacityMw": 480
                }
                """;

        // Act & Assert
        mk.perform(post("/api/generators/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    // POST that makes the service throw IllegalArgumentException returns 400.
    @Test
    public void create_whenServiceThrowsIllegalArgumentException_returnsBadRequest() throws Exception {
        // Arrange
        String requestBody = """
                {
                    "name": "Unit-5",
                    "fuelType": "SOLAR",
                    "capacityMw": 1500
                }
                """;

        when(gs.create(any(GeneratorRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid generator data"));

        // Act & Assert
        mk.perform(post("/api/generators/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }
}
