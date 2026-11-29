package net.mandomc.verification;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.trophies.EWebWeapon;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** Synchronous native combat scenarios run only inside the disposable E-Web rehearsal. */
public final class EWebCombatChecks {
    private final List<Entity> fixtures = new ArrayList<>();
    private final List<BlockState> blocks = new ArrayList<>();
    private final Map<UUID, List<Double>> hits = new HashMap<>();
    private final Map<UUID, DamageType> types = new HashMap<>();
    private int checks;

    public static int run(MandoPlugin mando, Player gunner, Location pivot) throws Exception {
        return new EWebCombatChecks().scenarios(mando, gunner, pivot);
    }

    private int scenarios(MandoPlugin mando, Player gunner, Location pivot) throws Exception {
        var balance = YamlConfiguration.loadConfiguration(new File(mando.getDataFolder(), "combat/e-web.yml"));
        var clanService = Bukkit.getServicesManager().load(ClanService.class);
        check(clanService != null && clanService.available(), "native clan authority available for PvP");
        var weapon = new EWebWeapon(mando.territories(), () -> clanService, balance);
        var kit = mando.items().create("e_web_cannon");
        var originalLore = kit.getItemMeta().lore();
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        var fields = originalLore.stream().map(plain::serialize).toList();
        check(fields.containsAll(List.of("Splash Damage: 18 HP center / 6 HP edge", "Blast Radius: 5 blocks",
                "Recharge: 1 s")), "catalog item exposes its configured combat stats");
        weapon.describe(kit);
        check(originalLore.equals(kit.getItemMeta().lore()), "stat refresh leaves controls and a single copy of each field");
        var world = pivot.getWorld();
        var at = new Location(world, pivot.getBlockX() + 8.5, pivot.getBlockY() + .95, pivot.getBlockZ() + 8.5);
        var muzzle = at.clone().add(2, 0, 0);
        var axis = new Vector(1, 0, 0);
        var listener = new Listener() {};
        Bukkit.getPluginManager().registerEvent(EntityDamageByEntityEvent.class, listener, EventPriority.MONITOR, (l, e) -> {
            var event = (EntityDamageByEntityEvent)e;
            if (!gunner.equals(event.getDamageSource().getCausingEntity())) return;
            check(event.getDamageSource().getDirectEntity() instanceof ItemDisplay, "red bolt is the direct entity");
            types.put(event.getEntity().getUniqueId(), event.getDamageSource().getDamageType());
            hits.computeIfAbsent(event.getEntity().getUniqueId(), ignored -> new ArrayList<>()).add(event.getDamage());
        }, mando, true);
        try (var actors = new NativeProbePlayers("EWebTarget")) {
            var direct = actors.create(at.clone().add(12, -.95, 0));
            direct.setGameMode(GameMode.SURVIVAL);
            direct.setInvulnerable(false);
            var handle = direct.getClass().getMethod("getHandle").invoke(direct);
            var connection = handle.getClass().getField("connection").get(handle);
            var loaded = connection.getClass().getDeclaredMethod("markClientLoaded");
            loaded.setAccessible(true);
            loaded.invoke(connection);
            var side = world.spawn(at.clone().add(12, -.95, 3), IronGolem.class, golem -> {
                golem.setAI(false);
                golem.setGravity(false);
            });
            fixtures.add(side);
            check(side.isValid() && side.getTarget() == null, "neutral golem has no attack target");
            var shielded = mob(at.clone().add(12, -.95, -3));
            var armor = world.spawn(at.clone().add(12, -.95, 1.5), ArmorStand.class);
            fixtures.add(armor);
            set(at, Material.BARRIER);
            set(at.clone().add(12, 0, -1), Material.STONE);
            set(at.clone().add(11, 0, -1), Material.STONE);
            set(at.clone().add(12, 1, -1), Material.STONE);
            set(at.clone().add(11, 1, -1), Material.STONE);
            var blocked = at.clone().add(1, 0, 0);
            set(blocked, Material.STONE);
            check(weapon.fire(gunner, at, axis, muzzle, at.getBlock()::equals), "shot resolves a blocked barrel");
            advance(weapon);
            check(hits.isEmpty() && direct.getHealth() == 20, "wall between swivel and muzzle stops shot and splash");
            check(blocked.getBlock().getType() == Material.STONE, "impact preserves terrain");
            blocked.getBlock().setType(Material.AIR, false);

            check(weapon.fire(gunner, at, axis, muzzle, at.getBlock()::equals), "own barrier carrier permits a shot");
            check(hits.isEmpty() && direct.getHealth() == 20, "launch does not instantly hit distant players");
            advance(weapon);
            var directHits = hits.getOrDefault(direct.getUniqueId(), List.of());
            check(directHits.size() == 1 && directHits.getFirst() == 18,
                    "native PvP direct hit deals one 18 HP event (observed " + directHits + ")");
            check(types.get(direct.getUniqueId()) == DamageType.ARROW, "direct hit is attributed as a projectile");
            check(direct.getHealth() < 20 && mando.combat().tagged(direct), "PvP health and combat tag applied");
            var sideHits = hits.getOrDefault(side.getUniqueId(), List.of());
            check(types.get(side.getUniqueId()) == DamageType.PLAYER_EXPLOSION, "secondary damage is attributed as splash");
            check(sideHits.size() == 1 && sideHits.getFirst() > 6 && sideHits.getFirst() < 18,
                    "off-axis neutral mob receives one reduced splash hit (observed " + sideHits + ")");
            check(!hits.containsKey(shielded.getUniqueId()), "solid wall shields the far-side enemy");
            check(!hits.containsKey(armor.getUniqueId()) && !hits.containsKey(gunner.getUniqueId()),
                    "armor stand and gunner are untouched");

            var existing = clanService.member(gunner);
            var clan = existing == null ? clanService.state().create("EW" + UUID.randomUUID().toString().substring(0,8),
                    gunner.getUniqueId(), System.currentTimeMillis()) : existing;
            try {
                clanService.state().join(clan, direct.getUniqueId(), 64, System.currentTimeMillis());
                hits.clear();
                direct.setHealth(20);
                direct.setNoDamageTicks(0);
                set(at.clone().add(14, 0, 0), Material.STONE);
                check(weapon.fire(gunner, at, axis, muzzle, at.getBlock()::equals), "shot resolves with clanmate in front");
                advance(weapon);
                check(!hits.containsKey(direct.getUniqueId()) && direct.getHealth() == 20,
                        "clanmate in the bolt and splash is unharmed");
            } finally {
                if (existing == null) clanService.state().remove(clan);
                else { clan.members.remove(direct.getUniqueId()); clan.roles.remove(direct.getUniqueId()); }
                mando.combat().clear(direct);
                mando.combat().clear(gunner);
            }

            var territory = YamlConfiguration.loadConfiguration(new File(mando.getDataFolder(), "territory/maps.yml"));
            var safeWorld = Bukkit.getWorld(NamespacedKey.fromString(territory.getString("legacy-landing.world")));
            var min = territory.getIntegerList("legacy-landing.min");
            var max = territory.getIntegerList("legacy-landing.max");
            var near = new Location(safeWorld, min.get(0) - 4.5, Math.min(max.get(1) - 1, 280) + .95, min.get(2) + .5);
            var across = new Location(safeWorld, max.get(0) + 2.5, near.getY() - .95, near.getZ());
            if (safeWorld != null && across.distance(near) < 80 && mando.territories().combat(near)
                    && !mando.territories().combat(near.clone().add(6, 0, 0)) && mando.territories().combat(across)) {
                for (int x = near.getBlockX(); x <= across.getBlockX(); x += 8) safeWorld.getChunkAt(x >> 4, near.getBlockZ() >> 4);
                var far = mob(across);
                var boundaryGunner = actors.create(near.clone().add(0, -.95, 0));
                double before = far.getHealth();
                check(weapon.fire(boundaryGunner, near, axis, near.clone().add(1, 0, 0), block -> false),
                        "shot at the native safezone boundary");
                advance(weapon);
                check(far.getHealth() == before, "native safezone stops bolts crossing to combat-enabled land beyond");
            }
        } finally {
            weapon.close();
            HandlerList.unregisterAll(listener);
            fixtures.forEach(Entity::remove);
            for (var state : blocks.reversed()) state.update(true, false);
        }
        return checks;
    }

    private static void advance(EWebWeapon weapon) {
        for (int tick = 0; tick < 20; tick++) weapon.tick();
    }

    private Zombie mob(Location at) {
        at.getChunk().load();
        var mob = at.getWorld().spawn(at, Zombie.class, entity -> {
            entity.setAdult(); entity.setAI(false); entity.setGravity(false); entity.setShouldBurnInDay(false);
            entity.setPersistent(false); entity.setSilent(true); entity.setInvulnerable(false);
        });
        fixtures.add(mob);
        check(mob.isValid(), "hostile fixture spawned");
        return mob;
    }

    private void set(Location at, Material material) {
        var block = at.getBlock();
        blocks.add(block.getState());
        block.setType(material, false);
    }

    private void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }
}
