package net.mandomc.gameplay.mobs;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

public enum TwilekPalette {
    ORIGINAL_MINT("original_mint"),
    CERULEAN_BLUE("cerulean_blue"),
    LAGOON_TEAL("lagoon_teal"),
    AMBER_ORANGE("amber_orange"),
    GOLD_AND_RUST("gold_and_rust"),
    LAVENDER("lavender"),
    WARM_SAND("warm_sand");

    public static final String MOB = "TwilekGuard";
    public static final String MODEL = "twilek_guard";
    public static final List<TwilekPalette> AVAILABLE = List.of(values());
    private static final NamespacedKey PALETTE = new NamespacedKey("mandomc", "twilek_palette");

    private final String id;

    TwilekPalette(String id) {
        this.id = id;
    }

    public String id() {
        return id;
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
