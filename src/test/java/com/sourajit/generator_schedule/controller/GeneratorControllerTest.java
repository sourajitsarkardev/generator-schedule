package com.sourajit.generator_schedule.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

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
        void getById_returnsGenerator() throws Exception {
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
        void getById_returns404() throws Exception {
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
        void create_returnsCreatedAndLocationHeader() throws Exception {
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
        void create_withBlankName_returnsBadRequest() throws Exception {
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
        void create_whenServiceThrowsIllegalArgumentException_returnsBadRequest() throws Exception {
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

        // PUT update
        @Test
        void update_returns200AndUpdatedGenerator() throws Exception {
                // Arrange
                String req = """
                                {
                                    "name": "Unit-5",
                                    "fuelType": "SOLAR",
                                    "capacityMw": 500
                                }
                                """;

                GeneratorResponse resp = new GeneratorResponse(
                                15L,
                                "Unit-5",
                                FuelType.SOLAR,
                                500);

                when(gs.updateById(eq(15L), any(GeneratorRequest.class)))
                                .thenReturn(resp);

                // Act & Assert
                mk.perform(put("/api/generators/update/15")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(req))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(15))
                                .andExpect(jsonPath("$.name").value("Unit-5"))
                                .andExpect(jsonPath("$.fuelType").value("SOLAR"))
                                .andExpect(jsonPath("$.capacityMw").value(500));
        }

        // 400, blank name: send {"name": "", ...}, expect 400. The service is never
        // called, so add verify(gs, never()).updateById(any(), any()).
        @Test
        void update_withBlankName_returnsBadRequest() throws Exception {
                // Arrange
                String requestBody = """
                                {
                                    "name": "",
                                    "fuelType": "COAL",
                                    "capacityMw": 480
                                }
                                """;

                // Act & Assert
                mk.perform(put("/api/generators/update/20")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                                .andExpect(status().isBadRequest());

                verify(gs, never()).updateById(any(), any());
        }

        // 400, factory rule: stub updateById to throw IllegalArgumentException("HYDRO
        // unit cannot exceed 300 MW..."), expect 400 and $.detail containing "cannot
        // exceed".
        @Test
        void update_whenServiceThrowsIllegalArgumentException_returnsBadRequest() throws Exception {
                // Arrange
                String requestBody = """
                                {
                                    "name": "Unit-22",
                                    "fuelType": "HYDRO",
                                    "capacityMw": 310
                                }
                                """;

                when(gs.updateById(eq(22L), any(GeneratorRequest.class)))
                                .thenThrow(new IllegalArgumentException("HYDRO unit cannot exceed 300 MW"));

                // Act & Assert
                mk.perform(put("/api/generators/update/22")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.detail").value(containsString("cannot exceed")));
        }

        // 404: stub it to throw GeneratorNotFoundException, expect 404.
        @Test
        void update_returns404_whenGeneratorDoesNotExist() throws Exception {
                // Arrange
                String req = """
                                {"name": "Unit-99", "fuelType": "COAL", "capacityMw": 100}
                                """;
                when(gs.updateById(eq(99L), any(GeneratorRequest.class)))
                                .thenThrow(new GeneratorNotFoundException(
                                                "Generator not found with id: 99"));
                mk.perform(put("/api/generators/update/99")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(req))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title")
                                                .value("Generator Not Found"))
                                .andExpect(jsonPath("$.status")
                                                .value(404))
                                .andExpect(jsonPath("$.detail")
                                                .value("Generator not found with id: 99"));

                verify(gs).updateById(eq(99L), any(GeneratorRequest.class));
        }

        // DELETE delete
        // 204: doNothing().when(gs).deleteById(15L), then delete("/api/generators/15")
        // expects status().isNoContent().
        @Test
        void delete_returns204_whenGeneratorDoesNotExist() throws Exception {

                doNothing().when(gs).deleteById(15L);

                mk.perform(delete("/api/generators/delete/15"))
                                .andExpect(status().isNoContent());

                verify(gs).deleteById(15L);
        }

        // 404: stub it to throw GeneratorNotFoundException, expect 404.
        @Test
        void delete_returns404_whenGeneratorDoesNotExist() throws Exception {
                doThrow(new GeneratorNotFoundException("Generator not found with id: 15"))
                                .when(gs).deleteById(15L);

                mk.perform(delete("/api/generators/delete/15"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Generator Not Found"))
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.detail").value("Generator not found with id: 15"));
        }

}
