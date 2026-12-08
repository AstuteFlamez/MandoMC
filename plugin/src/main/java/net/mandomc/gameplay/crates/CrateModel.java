package net.mandomc.gameplay.crates;

import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Model units and hinge directions from the corresponding Blockbench rigs. */
enum CrateModel {
    CAMTONO("vote", "camtono", "Camtono Crate Key", 1, List.of(
            new Hinge("front_flap", 8, 2, 1, -86, true),
            new Hinge("left_flap", 1, 2, 8, 86, false),
            new Hinge("right_flap", 15, 2, 8, -86, false))),
    IMPERIAL("koth", "imperial", "Imperial Crate Key", 2, List.of(
            new Hinge("left_latch", -2, 7, 1, -70, true),
            new Hinge("right_latch", 18, 7, 1, -70, true),
            new Hinge("lid", 8, 11, 15, 105, true)));

    record Hinge(String name, int x, int y, int z, int angle, boolean aroundX) {
        Vector3f offset() { return new Vector3f((x - 8) / 16f, (y - 8) / 16f, (z - 8) / 16f); }
        Quaternionf rotation() {
            float radians = (float) Math.toRadians(angle);
            return aroundX ? new Quaternionf().rotationX(radians) : new Quaternionf().rotationZ(radians);
        }
    }

    final String id;
    final String alias;
    final String keyName;
    final int width;
    final List<Hinge> hinges;

    CrateModel(String id, String alias, String keyName, int width, List<Hinge> hinges) {
        this.id = id;
        this.alias = alias;
        this.keyName = keyName;
        this.width = width;
        this.hinges = hinges;
    }

    NamespacedKey model() { return NamespacedKey.fromString("mandomc:crates/" + alias + "_crate"); }
    NamespacedKey part(String name) { return NamespacedKey.fromString(model() + "/" + name); }

    static CrateModel byId(String id) {
        return switch (id) {
            case "vote" -> CAMTONO;
            case "koth" -> IMPERIAL;
            default -> null;
        };
    }

    static String canonical(String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "camtono", "camtono_crate" -> CAMTONO.id;
            case "imperial", "imperial_crate" -> IMPERIAL.id;
            default -> normalized;
        };
    }
}
