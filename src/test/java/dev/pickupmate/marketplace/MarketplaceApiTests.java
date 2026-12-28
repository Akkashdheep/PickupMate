package dev.pickupmate.marketplace;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class MarketplaceApiTests {
    @Autowired MockMvc mvc;

    private static final String REQUEST = """
            {"material":"floor tiles","shade":"grey","widthMm":300,"heightMm":300,
            "locality":"Anna Nagar","quantity":8,"budgetPaise":55000,"maxSellers":2,"scenario":"NORMAL"}
            """;

    @Test void endpointReturnsExpectedPlan() throws Exception {
        mvc.perform(post("/api/marketplace/match").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MATCHED"))
                .andExpect(jsonPath("$.result.totalPaise").value(50000))
                .andExpect(jsonPath("$.result.allocations[0].quantity").value(5))
                .andExpect(jsonPath("$.result.allocations[1].quantity").value(3));
    }

    @Test void unknownDimensionsRequireClarificationNotAGuess() throws Exception {
        mvc.perform(post("/api/marketplace/match").contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST.replace("\"widthMm\":300,\"heightMm\":300,", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_DETAILS"))
                .andExpect(jsonPath("$.missingFields[0]").value("widthMm"))
                .andExpect(jsonPath("$.missingFields[1]").value("heightMm"))
                .andExpect(jsonPath("$.result").doesNotExist());
    }

    @Test void outOfStockScenarioReturnsAlternative() throws Exception {
        mvc.perform(post("/api/marketplace/match").contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST.replace("NORMAL", "SELLER_B_OUT_OF_STOCK")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalPaise").value(53000))
                .andExpect(jsonPath("$.result.allocations[1].sellerId").value("D"));
    }

    @Test void invalidQuantityReturnsBadRequest() throws Exception {
        mvc.perform(post("/api/marketplace/match").contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST.replace("\"quantity\":8", "\"quantity\":0")))
                .andExpect(status().isBadRequest());
    }

    @Test void marketplaceAndOriginalDispatchScreenRemainAvailable() throws Exception {
        mvc.perform(get("/marketplace.html")).andExpect(status().isOk());
        mvc.perform(get("/api/pickups")).andExpect(status().isOk());
    }
}
