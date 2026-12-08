package net.mandomc.gameplay.jawa;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The same buyback rates are used by both traders and the item tooltips. */
public final class JawaSellPrices {
    private final Map<String, Long> rates;
    private final long fallback;

    public JawaSellPrices(List<JawaSettings.Offer> offers, long defaultPrice) {
        if (defaultPrice < 100 || defaultPrice % 100 != 0)
            throw new IllegalArgumentException("Jawa default sell price must be a positive whole credit amount");
        fallback = defaultPrice;
        var configured = new HashMap<String, Long>();
        for (var offer : offers) {
            // Older server configs quote bundles in cents. Round their unit rate to whole credits.
            long bundle = offer.amount() * 100L;
            long price = 100 * Math.max(1, (offer.price() + bundle / 2) / bundle);
            if (configured.putIfAbsent(offer.item(), price) != null)
                throw new IllegalArgumentException("Duplicate Jawa buyback " + offer.item());
        }
        rates = Map.copyOf(configured);
    }

    public long centsPerItem(String id) { return rates.getOrDefault(id, fallback); }
    public long fallback() { return fallback; }
    public Map<String, Long> configured() { return rates; }
}
