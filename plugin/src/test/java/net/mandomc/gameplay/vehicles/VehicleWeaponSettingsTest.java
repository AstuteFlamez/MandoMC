package net.mandomc.gameplay.vehicles;

import java.io.InputStreamReader;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class VehicleWeaponSettingsTest {
    private YamlConfiguration config() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(getClass().getResourceAsStream("/vehicles/weapons.yml")));
    }
    @Test public void recoveredCannonsUseHeatWithConfiguredCapacity() {
        var config = config();
        var xwing = VehicleWeaponSettings.read(config.getConfigurationSection("vehicles.xwing"));
        assertEquals(0, xwing.ammoCost()); assertEquals(2000, xwing.cooldownMillis());
        assertEquals(10, xwing.damage(), 0); assertEquals(4, xwing.speed(), 0);
        assertNull(xwing.ammo());
        assertEquals(2, xwing.salvosToOverheat());
        assertEquals(5, xwing.ventTimeMultiplier());
        assertTrue(xwing.terrainExplosion());
        assertEquals(18, VehicleWeaponSettings.read(config.getConfigurationSection("vehicles.tiefighter")).salvosToOverheat());
        assertEquals(18, VehicleWeaponSettings.read(config.getConfigurationSection("vehicles.uwing")).salvosToOverheat());
        assertEquals(12, VehicleWeaponSettings.read(config.getConfigurationSection("vehicles.speederbike")).salvosToOverheat());
        for (var id : java.util.List.of("speederbike", "tiefighter", "uwing")) {
            var settings = VehicleWeaponSettings.read(config.getConfigurationSection("vehicles." + id));
            assertNull(settings.ammo());
            assertEquals(0, settings.ammoCost()); assertEquals(0, settings.cooldownMillis());
            assertEquals(100, settings.range(), 0); assertEquals(8, settings.radius(), 0);
            assertEquals(id.equals("tiefighter") ? 5 : 1, settings.ventTimeMultiplier());
        }
    }

    @Test public void installedXwingAmmoConfigUsesTheNewHeatRules() {
        var section = config().getConfigurationSection("vehicles.xwing");
        var defaults = VehicleWeaponSettings.read(section);
        section.set("salvos-to-overheat", null);
        section.set("vent-time-multiplier", null);
        section.set("terrain-explosion", null);
        section.set("ammo", "proton_torpedo");
        section.set("ammo-per-projectile", 1);
        assertEquals(defaults, VehicleWeaponSettings.read(section));
        section.set("terrain-explosion", false);
        assertFalse(VehicleWeaponSettings.read(section).terrainExplosion());
    }

    @Test public void installedTieAmmoConfigUsesHeatAndKeepsItsGreenProjectile() {
        var section = config().getConfigurationSection("vehicles.tiefighter");
        var defaults = VehicleWeaponSettings.read(section);
        section.set("salvos-to-overheat", null);
        section.set("vent-time-multiplier", null);
        section.set("projectile-model", null);
        section.set("ammo", "tibanna_gas_cells");
        section.set("ammo-per-projectile", 1);
        assertEquals(defaults, VehicleWeaponSettings.read(section));
    }
    @Test public void invalidParametersFailBeforeSpendingAmmo() {
        final var invalid = config(); invalid.set("vehicles.xwing.speed", Double.NaN);
        assertThrows(IllegalArgumentException.class, () -> VehicleWeaponSettings.read(invalid.getConfigurationSection("vehicles.xwing")));
        var config = config(); config.set("vehicles.xwing.bones", java.util.List.of("weapon_one", "weapon_one"));
        final var duplicate = config;
        assertThrows(IllegalArgumentException.class, () -> VehicleWeaponSettings.read(duplicate.getConfigurationSection("vehicles.xwing")));
    }

    @Test public void projectileModelCanBeSetIndependentlyOfAmmo() {
        var config = config();
        for (String id : java.util.List.of("speederbike", "tiefighter", "uwing", "xwing")) {
            var weapon = VehicleWeaponSettings.read(config.getConfigurationSection("vehicles." + id));
            assertEquals("mandomc:projectiles/" + (id.equals("tiefighter") ? "greenlaser" : "redlaser"),
                    weapon.projectileModel().toString());
        }
        config.set("vehicles.uwing.salvos-to-overheat", null);
        config.set("vehicles.uwing.ammo-per-projectile", 1);
        config.set("vehicles.uwing.ammo", "tibanna_gas_cells");
        assertEquals("mandomc:projectiles/greenlaser", VehicleWeaponSettings.read(
                config.getConfigurationSection("vehicles.uwing")).projectileModel().toString());
        var tie = config.getConfigurationSection("vehicles.tiefighter");
        tie.set("projectile-model", "mandomc:INVALID");
        assertThrows(IllegalArgumentException.class, () -> VehicleWeaponSettings.read(tie));
    }
}
