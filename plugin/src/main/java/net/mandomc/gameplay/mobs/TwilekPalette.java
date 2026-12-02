package net.mandomc.gameplay.mobs;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

public enum TwilekPalette {
    ORIGINAL_MINT("original_mint", 0x50C876),
    CERULEAN_BLUE("cerulean_blue", 0x477DB9),
    LAGOON_TEAL("lagoon_teal", 0x469491),
    AMBER_ORANGE("amber_orange", 0xD48247),
    GOLD_AND_RUST("gold_and_rust", 0xDCBA5A),
    LAVENDER("lavender", 0x9B85B6),
    WARM_SAND("warm_sand", 0xCEB5A0);

    public static final String MOB = "TwilekGuard";
    public static final String MODEL = "twilek_guard";
    public static final List<TwilekPalette> AVAILABLE = List.of(values());
    private static final NamespacedKey PALETTE = new NamespacedKey("mandomc", "twilek_palette");

    private final String id;
    private final int rgb;

    TwilekPalette(String id, int rgb) {
        this.id = id;
        this.rgb = rgb;
    }

    public String id() {
        return id;
    }

    public int rgb() {
        return rgb;
    }

    public NamespacedKey portrait() {
        String suffix = this == ORIGINAL_MINT ? "" : "/" + id;
        return new NamespacedKey("mandomc", "tactical/" + MODEL + suffix);
    }

    /** Resolve the guard's appearance on the server thread, whether rendering or discovery happens first. */
    public static TwilekPalette forGuard(LivingEntity guard) {
        var data = guard.getPersistentDataContainer();
        String savedId = data.get(PALETTE, PersistentDataType.STRING);
        for (var palette : AVAILABLE) {
            if (palette.id.equals(savedId)) return palette;
        }
        var rolled = AVAILABLE.get(ThreadLocalRandom.current().nextInt(AVAILABLE.size()));
        data.set(PALETTE, PersistentDataType.STRING, rolled.id());
        return rolled;
    }
}
