package net.mandomc.gameplay.mobs;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.NamespacedKey;

public enum TwilekPalette {
    CERULEAN_BLUE("cerulean_blue"),
    LAGOON_TEAL("lagoon_teal"),
    AMBER_ORANGE("amber_orange"),
    GOLD_AND_RUST("gold_and_rust"),
    LAVENDER("lavender"),
    WARM_SAND("warm_sand");

    public static final String MOB = "TwilekGuard";
    public static final String MODEL = "twilek_guard";
    public static final List<TwilekPalette> AVAILABLE = List.of(values());

    private final String id;

    TwilekPalette(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public NamespacedKey portrait() {
        return new NamespacedKey("mandomc", "tactical/" + MODEL + "/" + id);
    }

    public static TwilekPalette restoreOrRoll(String savedId) {
        for (var palette : AVAILABLE) {
            if (palette.id.equals(savedId)) return palette;
        }
        return AVAILABLE.get(ThreadLocalRandom.current().nextInt(AVAILABLE.size()));
    }
}
