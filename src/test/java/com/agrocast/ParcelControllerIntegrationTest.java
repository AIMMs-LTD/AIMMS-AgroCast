package com.agrocast;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ParcelControllerIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void endToEndFlow() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        // no hub yet -> 404
        mvc.perform(get("/api/congestion-forecast")).andExpect(status().isNotFound());

        mvc.perform(post("/api/hubs").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"hubName": "La Trinidad BAPTC", "weeklyAbsorptionLimitTons": 300}"""))
                .andExpect(status().isCreated());

        String planting = LocalDate.now().minusDays(60).toString();
        String result = mvc.perform(post("/api/parcels").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "Test plot", "owner": "Tester", "areaHectares": 2.5,
                             "plantingDate": "%s", "latitude": 16.58, "longitude": 120.70}
                            """.formatted(planting)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        JsonNode body = mapper.readTree(result);
        assertThat(body.get("estimatedHarvestDate").isNull()).isFalse();
        assertThat(body.get("progressPct").asDouble()).isBetween(0.0, 100.0);
        assertThat(body.get("expectedTonnage").asDouble()).isEqualTo(45.0);

        // polygon-only registration -> centroid derived
        String polygonBody = """
            {"name": "Poly", "owner": "T", "areaHectares": 1, "plantingDate": "%s",
             "geometryGeojson": {"type": "Polygon", "coordinates": [[[120.69,16.57],[120.71,16.57],[120.71,16.59],[120.69,16.59],[120.69,16.57]]]}}
            """.formatted(planting);
        mvc.perform(post("/api/parcels").contentType(MediaType.APPLICATION_JSON).content(polygonBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude", org.hamcrest.Matchers.closeTo(16.58, 0.01)));

        // unsupported crop -> 422
        String badCrop = """
            {"name": "x", "owner": "y", "cropType": "durian", "areaHectares": 1,
             "plantingDate": "%s", "latitude": 16.5, "longitude": 120.7}
            """.formatted(planting);
        mvc.perform(post("/api/parcels").contentType(MediaType.APPLICATION_JSON).content(badCrop))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(get("/api/parcels")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/api/congestion-forecast")).andExpect(status().isOk())
                .andExpect(jsonPath("$.daily.length()").value(14))
                .andExpect(jsonPath("$.hubName").value("La Trinidad BAPTC"));
    }
}
