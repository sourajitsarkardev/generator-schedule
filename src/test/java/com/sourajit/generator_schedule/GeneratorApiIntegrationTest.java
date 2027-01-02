package com.sourajit.generator_schedule;

import static org.mockito.ArgumentMatchers.any;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.service.GeneratorService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GeneratorApiIntegrationTest {
        @Autowired
        MockMvc mockMvc;

        @Test
        void create_returnsCreatedAndLocationHeader() throws Exception {
                String body = """
                                {"name": "IT-Unit-1", "fuelType": "COAL", "capacityMw": 150}
                                """;

                // 1. Create generator using POST
                MvcResult result = mockMvc.perform(post("/api/generators/create")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andReturn();

                // 2. Retrieve created generator Id
                Long id = ((Number) JsonPath.read(
                                result.getResponse().getContentAsString(), "$.id")).longValue();
                ;

                // 3. Retrieve created generator using GET
                mockMvc.perform(get("/api/generators/get/" + id))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name").value("IT-Unit-1"))
                                .andExpect(jsonPath("$.fuelType").value("COAL"));
        }

        @Test
        void create_hydroGeneratorOverLimit_returnsBadRequest() throws Exception {

                String body = """
                                {
                                    "name": "Unit-9",
                                    "fuelType": "HYDRO",
                                    "capacityMw": 1500
                                }
                                """;

                mockMvc.perform(post("/api/generators/create")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.detail").value(containsString("HYDRO unit cannot exceed")));
        }

        // GET /api/generators/99999. Assert 404.
        @Test
        void getById_returnsNotFound_whenIdDoesNotExist() throws Exception {

                mockMvc.perform(get("/api/generators/get/99999"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title")
                                                .value("Generator Not Found"))
                                .andExpect(jsonPath("$.status")
                                                .value(404))
                                .andExpect(jsonPath("$.detail")
                                                .value("Generator not found with id: 99999"))
                                .andExpect(jsonPath("$.instance")
                                                .value("/api/generators/get/99999"));
        }

        // GET /api/generators/get/all and assert the list contains its name.
        @Test
        void create_returnsCreatedName() throws Exception {
                String body = """
                                {"name": "Unit-11", "fuelType": "COAL", "capacityMw": 650}
                                """;

                // 1. Create the generator
                mockMvc.perform(post("/api/generators/create")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                                .andExpect(status().isCreated());

                // 2. Retrieve the created generator name from List of all Generators
                mockMvc.perform(get("/api/generators/get/all"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[*].name").value(hasItem("Unit-11")));
        }

}
