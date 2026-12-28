package dev.pickupmate.marketplace;

import java.util.List;
import static dev.pickupmate.marketplace.MaterialMatcher.*;

/** Fixed synthetic offers; each match uses a fresh, independent snapshot. */
public final class SampleInventory {
    private SampleInventory() {}

    public enum Scenario { NORMAL, SELLER_B_OUT_OF_STOCK, SELLER_B_OUT_OF_STOCK_WHOLE_LOTS_ONLY }

    static List<Offer> offers(Scenario scenario) {
        Spec gray = new Spec("floor tiles", "grey", 300, 300, "Anna Nagar");
        Spec dark = new Spec("floor tiles", "dark grey", 300, 300, "Anna Nagar");
        boolean split = scenario != Scenario.SELLER_B_OUT_OF_STOCK_WHOLE_LOTS_ONLY;
        return List.of(
                new Offer("A", "Seller A", gray, 5, 6000, 1000, split),
                new Offer("B", "Partner Shop B", gray, scenario == Scenario.NORMAL || scenario == null ? 3 : 0,
                        6000, 1000, split),
                new Offer("C", "Seller C", dark, 8, 3800, 1600, split),
                new Offer("D", "Seller D", gray, 8, 7000, 1000, split));
    }
}
