package net.mandomc.gameplay.vehicles;

import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

/** Recovered cannon values, separate from movement and held-blaster policy. */
public record VehicleWeaponSettings(double damage, double speed, int cooldownMillis, String ammo,
        int ammoPerProjectile, List<String> bones, double range, double radius, String sound, boolean terrainExplosion,
        int salvosToOverheat, int ventTimeMultiplier, NamespacedKey projectileModel) {
    private static final int XWING_SALVOS = 2;
    private static final int TIE_SALVOS = 18;
    private static final int EXTENDED_VENT_MULTIPLIER = 5;

    public VehicleWeaponSettings(double damage, double speed, int cooldownMillis, String ammo,
            int ammoPerProjectile, List<String> bones, double range, double radius, String sound) {
        this(damage, speed, cooldownMillis, ammo, ammoPerProjectile, bones, range, radius, sound, false);
    }

    public VehicleWeaponSettings(double damage, double speed, int cooldownMillis, String ammo,
            int ammoPerProjectile, List<String> bones, double range, double radius, String sound, boolean terrainExplosion) {
        this(damage, speed, cooldownMillis, ammo, ammoPerProjectile, bones, range, radius, sound, terrainExplosion,
                0, 1, projectileForAmmo(ammo));
    }

    public VehicleWeaponSettings {
        bones = List.copyOf(bones);
        if (!Double.isFinite(damage) || damage <= 0 || damage > 100
                || !Double.isFinite(speed) || speed <= 0 || speed > 8
                || cooldownMillis < 0 || cooldownMillis > 60000
                || salvosToOverheat < 0 || salvosToOverheat > 100
                || ventTimeMultiplier < 1 || ventTimeMultiplier > 20
                || (salvosToOverheat > 0 ? (ammo != null || ammoPerProjectile != 0)
                        : (ammo == null || !ammo.matches("[a-z0-9_]+") || ammoPerProjectile < 1 || ammoPerProjectile > 64))
                || bones.isEmpty() || bones.size() > 8 || ammoPerProjectile * bones.size() > 64 || bones.stream().distinct().count() != bones.size()
                || bones.stream().anyMatch(b -> !b.matches("[a-z0-9_]+"))
                || !Double.isFinite(range) || range < 1 || range > 256
                || !Double.isFinite(radius) || radius < 0 || radius > 16
                || projectileModel == null
                || sound == null || sound.isBlank()) throw new IllegalArgumentException("vehicles/weapons.yml: invalid cannon");
    }

    public int ammoCost() { return ammoPerProjectile * bones.size(); }

    private static NamespacedKey projectileForAmmo(String ammo) {
        return new NamespacedKey("mandomc", "tibanna_gas_cells".equals(ammo)
                ? "projectiles/greenlaser" : "projectiles/redlaser");
    }

    public static VehicleWeaponSettings read(ConfigurationSection c) {
        if (c == null) throw new IllegalArgumentException("vehicles/weapons.yml: missing vehicle");
        var ammo = c.getString("ammo");
        // Installed weapons.yml files can still contain the original starfighter ammo settings.
        int legacySalvos = 0;
        if (!c.contains("salvos-to-overheat")) {
            if ("xwing".equals(c.getName()) && "proton_torpedo".equals(ammo)) legacySalvos = XWING_SALVOS;
            if ("tiefighter".equals(c.getName()) && "tibanna_gas_cells".equals(ammo)) legacySalvos = TIE_SALVOS;
        }
        boolean legacyAmmo = legacySalvos > 0;
        var projectile = NamespacedKey.fromString(c.getString("projectile-model", projectileForAmmo(ammo).toString()));
        return new VehicleWeaponSettings(c.getDouble("damage"), c.getDouble("speed"), c.getInt("cooldown-ms"),
                legacyAmmo ? null : ammo, legacyAmmo ? 0 : c.getInt("ammo-per-projectile"), c.getStringList("bones"),
                c.getDouble("range"), c.getDouble("damage-radius"), c.getString("sound"),
                c.getBoolean("terrain-explosion", "proton_torpedo".equals(ammo)),
                c.getInt("salvos-to-overheat", legacySalvos),
                c.getInt("vent-time-multiplier", legacyAmmo ? EXTENDED_VENT_MULTIPLIER : 1), projectile);
    }
}
