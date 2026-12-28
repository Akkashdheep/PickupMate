package dev.pickupmate.marketplace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static dev.pickupmate.marketplace.MaterialMatcher.*;
import static dev.pickupmate.marketplace.SampleInventory.Scenario.*;

class MaterialMatcherTests {
    private final MaterialMatcher matcher = new MaterialMatcher();
    private static final Spec GREY = new Spec("Floor Tiles", "Grey", 300, 300, " Anna Nagar ");

    private Requirement request(int qty, long budget, int sellers) {
        return new Requirement(GREY, qty, budget, sellers);
    }

    @Test void combinesTwoCompatibleSellersIncludingDelivery() {
        Result result = matcher.match(request(8, 55000, 2), SampleInventory.offers(NORMAL));
        assertThat(result.status()).isEqualTo(Status.MATCHED);
        assertThat(result.totalPaise()).isEqualTo(50000);
        assertThat(result.remainingBudgetPaise()).isEqualTo(5000);
        assertThat(result.allocations()).extracting(Allocation::sellerId).containsExactly("A", "B");
        assertThat(result.allocations()).extracting(Allocation::quantity).containsExactly(5, 3);
        assertThat(result.allocations()).extracting(Allocation::subtotalPaise).containsExactly(31000L, 19000L);
    }

    @Test void exactBudgetPassesAndOneRupeeLessFails() {
        List<Offer> stock = SampleInventory.offers(NORMAL);
        assertThat(matcher.match(request(8, 50000, 2), stock).status()).isEqualTo(Status.MATCHED);
        Result result = matcher.match(request(8, 49900, 2), stock);
        assertThat(result.status()).isEqualTo(Status.OVER_BUDGET);
        assertThat(result.totalPaise()).isEqualTo(50000);
        assertThat(result.allocations()).isEmpty();
    }

    @Test void stockoutCanUsePartialLotEvenWhenItsFullLotExceedsBudget() {
        Result result = matcher.match(request(8, 55000, 2),
                SampleInventory.offers(SELLER_B_OUT_OF_STOCK));
        assertThat(result.totalPaise()).isEqualTo(53000);
        assertThat(result.allocations()).extracting(Allocation::sellerId).containsExactly("A", "D");
        assertThat(result.allocations()).extracting(Allocation::quantity).containsExactly(5, 3);
    }

    @Test void stockoutAndWholeLotsRequireTheMoreExpensiveSingleSeller() {
        Result result = matcher.match(request(8, 55000, 2),
                SampleInventory.offers(SELLER_B_OUT_OF_STOCK_WHOLE_LOTS_ONLY));
        assertThat(result.status()).isEqualTo(Status.OVER_BUDGET);
        assertThat(result.totalPaise()).isEqualTo(57000);
    }

    @Test void sellerLimitIsRespected() {
        Result result = matcher.match(request(8, 55000, 1), SampleInventory.offers(NORMAL));
        assertThat(result.status()).isEqualTo(Status.OVER_BUDGET);
        assertThat(result.totalPaise()).isEqualTo(57000);
    }

    @Test void insufficientStockAndWholeLotOvershootAreNotMatches() {
        assertThat(matcher.match(request(17, 100000, 2), SampleInventory.offers(NORMAL)).status())
                .isEqualTo(Status.NO_MATCH);
        Offer lot = offer("A", 5, 100, 0, false);
        assertThat(matcher.match(request(4, 100000, 2), List.of(lot)).status()).isEqualTo(Status.NO_MATCH);
    }

    @Test void rejectsWrongShadeDimensionsLocalityAndMaterialEvenAtZeroPrice() {
        List<Spec> wrong = List.of(
                new Spec("floor tiles", "dark grey", 300, 300, "Anna Nagar"),
                new Spec("floor tiles", "grey", 600, 300, "Anna Nagar"),
                new Spec("floor tiles", "grey", 300, 300, "Other Area"),
                new Spec("wall tiles", "grey", 300, 300, "Anna Nagar"));
        List<Offer> offers = new ArrayList<>();
        for (int i = 0; i < wrong.size(); i++) {
            offers.add(new Offer("wrong-" + i, "Wrong", wrong.get(i), 8, 0, 0, true));
        }
        assertThat(matcher.match(request(8, 55000, 2), offers).status()).isEqualTo(Status.NO_MATCH);
    }

    @Test void fixedFeesCanMakeHigherUnitPriceCheaper() {
        List<Offer> offers = List.of(offer("A", 6, 100, 550, true), offer("B", 6, 160, 0, true));
        Result result = matcher.match(request(6, 1000, 2), offers);
        assertThat(result.totalPaise()).isEqualTo(960);
        assertThat(result.allocations()).extracting(Allocation::sellerId).containsExactly("B");
    }

    @Test void deterministicTieBreakPrefersFewerSellersThenSellerId() {
        List<Offer> offers = new ArrayList<>(List.of(offer("C", 2, 100, 0, true),
                offer("B", 1, 100, 0, true), offer("A", 2, 100, 0, true)));
        Result first = matcher.match(request(2, 500, 2), offers);
        Collections.reverse(offers);
        assertThat(matcher.match(request(2, 500, 2), offers)).isEqualTo(first);
        assertThat(first.allocations()).extracting(Allocation::sellerId).containsExactly("A");
    }

    @Test void validatesRequestAndDuplicateEligibleSeller() {
        assertThatIllegalArgumentException().isThrownBy(() -> request(0, 500, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> request(1, -1, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> request(1, 500, 6));
        assertThatIllegalArgumentException().isThrownBy(() -> matcher.match(request(1, 500, 2),
                List.of(offer("A", 1, 100, 0, true), offer("A", 1, 100, 0, true))));
    }

    @Test void usesExactIntegerPaiseAndHandlesLargeCosts() {
        Result result = matcher.match(request(200, 1_000_000_000L, 1),
                List.of(offer("A", 200, 1_000_000_000L, 101, true)));
        assertThat(result.status()).isEqualTo(Status.OVER_BUDGET);
        assertThat(result.totalPaise()).isEqualTo(200_000_000_101L);
    }

    @Test void matchesIndependentBruteForceOracleAcrossRandomSmallInventories() {
        Random random = new Random(20261228L);
        for (int attempt = 0; attempt < 300; attempt++) {
            List<Offer> offers = new ArrayList<>();
            for (int seller = 0; seller < 5; seller++) {
                offers.add(offer("S" + seller, random.nextInt(5), random.nextInt(100),
                        random.nextInt(100), random.nextBoolean()));
            }
            int quantity = 1 + random.nextInt(9);
            int maxSellers = 1 + random.nextInt(3);
            long expected = exhaustive(offers, 0, quantity, maxSellers, 0);
            Result actual = matcher.match(request(quantity, 999999, maxSellers), offers);
            if (expected == Long.MAX_VALUE) {
                assertThat(actual.status()).as("case %s", attempt).isEqualTo(Status.NO_MATCH);
            } else {
                assertThat(actual.status()).as("case %s", attempt).isEqualTo(Status.MATCHED);
                assertThat(actual.totalPaise()).as("case %s", attempt).isEqualTo(expected);
                assertThat(actual.allocations().stream().mapToInt(Allocation::quantity).sum()).isEqualTo(quantity);
                assertThat(actual.allocations()).hasSizeLessThanOrEqualTo(maxSellers);
            }
        }
    }

    private static Offer offer(String id, int quantity, long price, long delivery, boolean split) {
        return new Offer(id, id, GREY, quantity, price, delivery, split);
    }

    private static long exhaustive(List<Offer> offers, int index, int remaining, int sellersLeft, long cost) {
        if (remaining == 0) return cost;
        if (index == offers.size() || sellersLeft == 0) return Long.MAX_VALUE;
        Offer o = offers.get(index);
        long best = exhaustive(offers, index + 1, remaining, sellersLeft, cost);
        for (int q = 1; q <= Math.min(remaining, o.available()); q++) {
            if (!o.splitAllowed() && q != o.available()) continue;
            best = Math.min(best, exhaustive(offers, index + 1, remaining - q, sellersLeft - 1,
                    cost + q * o.unitPricePaise() + o.deliveryPaise()));
        }
        return best;
    }
}
