package dev.pickupmate.marketplace;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic exact-quantity allocation with a fixed delivery fee per seller.
 * One offer per seller per query is an explicit limitation of this first slice.
 * The matcher is read-only and never reserves stock or calls an AI provider.
 */
public final class MaterialMatcher {
    public static final int MAX_QUANTITY = 200;
    public static final int MAX_OFFERS = 100;
    public static final int MAX_SELLERS = 5;
    private static final long MAX_MONEY = 1_000_000_000L; // paise

    public record Spec(String material, String shade, int widthMm, int heightMm, String locality) {
        public Spec {
            material = normalize(material);
            shade = normalize(shade);
            locality = normalize(locality);
            if (widthMm <= 0 || heightMm <= 0) throw new IllegalArgumentException("Dimensions must be positive");
        }
    }

    public record Requirement(Spec spec, int quantity, long budgetPaise, int maxSellers) {
        public Requirement {
            Objects.requireNonNull(spec, "Material specification is required");
            if (quantity < 1 || quantity > MAX_QUANTITY) throw new IllegalArgumentException("Quantity must be 1–200");
            if (budgetPaise < 0 || budgetPaise > MAX_MONEY) throw new IllegalArgumentException("Invalid budget in paise");
            if (maxSellers < 1 || maxSellers > MAX_SELLERS) throw new IllegalArgumentException("Seller limit must be 1–5");
        }
    }

    public record Offer(String sellerId, String sellerName, Spec spec, int available,
                        long unitPricePaise, long deliveryPaise, boolean splitAllowed) {
        public Offer {
            if (sellerId == null || sellerId.isBlank() || sellerName == null || sellerName.isBlank()) {
                throw new IllegalArgumentException("Seller ID and name are required");
            }
            Objects.requireNonNull(spec, "Offer specification is required");
            if (available < 0) throw new IllegalArgumentException("Stock cannot be negative");
            if (unitPricePaise < 0 || unitPricePaise > MAX_MONEY || deliveryPaise < 0 || deliveryPaise > MAX_MONEY) {
                throw new IllegalArgumentException("Invalid offer price or delivery fee");
            }
        }
    }

    public record Allocation(String sellerId, String sellerName, int quantity, long unitPricePaise,
                             long deliveryPaise, long subtotalPaise) {}

    public enum Status { MATCHED, OVER_BUDGET, NO_MATCH }

    /** A candidate above budget is never returned as a purchasable allocation. */
    public record Result(Status status, List<Allocation> allocations, Long totalPaise,
                         Long remainingBudgetPaise, String explanation) {
        public Result {
            allocations = List.copyOf(allocations);
        }
    }

    private record Plan(long cost, List<Allocation> allocations) {}

    private static String normalize(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Specification fields are required");
        return value.strip().toLowerCase(Locale.ROOT);
    }

    public Result match(Requirement request, List<Offer> offers) {
        Objects.requireNonNull(request);
        Objects.requireNonNull(offers);
        if (offers.size() > MAX_OFFERS) throw new IllegalArgumentException("At most 100 offers per query");
        Set<String> seen = new HashSet<>();
        List<Offer> eligible = new ArrayList<>();
        for (Offer offer : offers) {
            Objects.requireNonNull(offer);
            if (!offer.spec().equals(request.spec()) || offer.available() == 0) continue;
            if (!seen.add(offer.sellerId())) {
                throw new IllegalArgumentException("At most one eligible offer per seller is supported");
            }
            eligible.add(offer);
        }
        eligible.sort(Comparator.comparing(Offer::sellerId));

        // dp[q][s] = cheapest exact allocation of q units using s distinct
        // sellers from the offers processed so far. Process each seller once.
        int target = request.quantity(), limit = request.maxSellers();
        Plan[][] dp = new Plan[target + 1][limit + 1];
        dp[0][0] = new Plan(0, List.of());
        for (Offer offer : eligible) {
            Plan[][] next = new Plan[target + 1][limit + 1];
            for (int q = 0; q <= target; q++) {
                System.arraycopy(dp[q], 0, next[q], 0, limit + 1);
            }

            for (int q = 0; q < target; q++) {
                for (int s = 0; s < limit; s++) {
                    Plan current = dp[q][s];
                    if (current == null) continue;
                    int last = Math.min(offer.available(), target - q);
                    int first = offer.splitAllowed() ? 1 : offer.available();
                    for (int count = first; count <= last; count++) {
                        long subtotal = count * offer.unitPricePaise() + offer.deliveryPaise();
                        long cost = current.cost() + subtotal;
                        Plan existing = next[q + count][s + 1];
                        if (existing != null && existing.cost() < cost) continue;
                        List<Allocation> rows = new ArrayList<>(current.allocations());
                        rows.add(new Allocation(offer.sellerId(), offer.sellerName(), count,
                                offer.unitPricePaise(), offer.deliveryPaise(), subtotal));
                        Plan candidate = new Plan(cost, List.copyOf(rows));
                        if (better(candidate, existing)) next[q + count][s + 1] = candidate;
                    }
                }
            }
            dp = next;
        }

        Plan best = null;
        for (int s = 1; s <= limit; s++) {
            if (dp[target][s] != null && better(dp[target][s], best)) best = dp[target][s];
        }

        if (best == null) {
            return new Result(Status.NO_MATCH, List.of(), null, null,
                    "No compatible exact-quantity combination within the seller limit.");
        }
        if (best.cost() > request.budgetPaise()) {
            return new Result(Status.OVER_BUDGET, List.of(), best.cost(), null,
                    "The cheapest compatible exact-quantity combination exceeds your budget.");
        }
        return new Result(Status.MATCHED, best.allocations(), best.cost(), request.budgetPaise() - best.cost(),
                "Cheapest exact-quantity combination, including one delivery fee per seller.");
    }

    /**
     * Total cost, then fewer sellers, then seller IDs and allocation quantities.
     * Stable across input order; no arbitrary model-generated choice.
     */
    private static boolean better(Plan candidate, Plan existing) {
        if (existing == null) return true;
        int cmp = Long.compare(candidate.cost(), existing.cost());
        if (cmp != 0) return cmp < 0;
        cmp = Integer.compare(candidate.allocations().size(), existing.allocations().size());
        if (cmp != 0) return cmp < 0;
        for (int i = 0; i < candidate.allocations().size(); i++) {
            Allocation a = candidate.allocations().get(i), b = existing.allocations().get(i);
            cmp = a.sellerId().compareTo(b.sellerId());
            if (cmp != 0) return cmp < 0;
            cmp = Integer.compare(a.quantity(), b.quantity());
            if (cmp != 0) return cmp < 0;
        }
        return false;
    }
}
