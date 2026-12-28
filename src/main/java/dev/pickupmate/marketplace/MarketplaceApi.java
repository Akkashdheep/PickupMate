package dev.pickupmate.marketplace;

import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static dev.pickupmate.marketplace.MaterialMatcher.*;
import dev.pickupmate.marketplace.SampleInventory.Scenario;

/** A sample-only API. A future LLM may populate MatchRequest but never calculate prices. */
@RestController
@RequestMapping("/api/marketplace")
public class MarketplaceApi {
    private final MaterialMatcher matcher = new MaterialMatcher();

    public record MatchRequest(String material, String shade, Integer widthMm, Integer heightMm,
                               String locality, Integer quantity, Long budgetPaise,
                               Integer maxSellers, Scenario scenario) {}

    public record Response(String status, List<String> missingFields, Result result) {}

    @PostMapping("/match")
    public Response match(@RequestBody MatchRequest body) {
        List<String> missing = new ArrayList<>();
        if (blank(body.material())) missing.add("material");
        if (blank(body.shade())) missing.add("shade");
        if (body.widthMm() == null) missing.add("widthMm");
        if (body.heightMm() == null) missing.add("heightMm");
        if (blank(body.locality())) missing.add("locality");
        if (body.quantity() == null) missing.add("quantity");
        if (body.budgetPaise() == null) missing.add("budgetPaise");
        if (!missing.isEmpty()) return new Response("NEEDS_DETAILS", List.copyOf(missing), null);

        try {
            Spec spec = new Spec(body.material(), body.shade(), body.widthMm(), body.heightMm(), body.locality());
            Requirement request = new Requirement(spec, body.quantity(), body.budgetPaise(),
                    body.maxSellers() == null ? 2 : body.maxSellers());
            Result result = matcher.match(request, SampleInventory.offers(body.scenario()));
            return new Response(result.status().name(), List.of(), result);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

}
