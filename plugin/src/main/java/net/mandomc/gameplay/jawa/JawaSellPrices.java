package net.mandomc.gameplay.jawa;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The same buyback rates are used by both traders and the item tooltips. */
public final class JawaSellPrices {
    public record Rate(int amount, long cents) {
        BigInteger payout(int count) {
            return BigInteger.valueOf(cents).multiply(BigInteger.valueOf(count)).divide(BigInteger.valueOf(amount));
        }
    }

    private final Map<String, Rate> rates;
    private final Rate fallback;

    public JawaSellPrices(List<JawaSettings.Offer> offers, long defaultPrice) {
        if (defaultPrice < 1) throw new IllegalArgumentException("Jawa default sell price must be positive");
        fallback = new Rate(1, defaultPrice);
        var configured = new HashMap<String, Rate>();
        for (var offer : offers) {
            if (configured.putIfAbsent(offer.item(), new Rate(offer.amount(), offer.price())) != null)
                throw new IllegalArgumentException("Duplicate Jawa buyback " + offer.item());
        }
        rates = Map.copyOf(configured);
    }

    public Rate rate(String id) { return rates.getOrDefault(id, fallback); }
    public Rate fallback() { return fallback; }
    public Map<String, Rate> configured() { return rates; }
}
