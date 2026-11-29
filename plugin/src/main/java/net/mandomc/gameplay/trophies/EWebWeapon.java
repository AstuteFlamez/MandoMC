package net.mandomc.gameplay.trophies;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.admin.StaffMode;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.territory.TerritoryService;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Server-thread hitscan and attributed splash for a player-operated E-Web. */
public final class EWebWeapon {
    private static final double EPSILON = 1e-5;
    private static final String STAT_ROW = "mandomc:e-web-stat";
    private static final Particle.DustOptions BOLT = new Particle.DustOptions(Color.fromRGB(255, 55, 35), 1.45f);
    private final TerritoryService territories;
    private final Supplier<ClanService> clans;
    private final Balance balance;
    private final List<Component> stats;

    public EWebWeapon(TerritoryService territories, Supplier<ClanService> clans, ConfigurationSection config) {
        this.territories = territories;
        this.clans = clans;
        this.balance = new Balance(config);
        stats = List.of(
                stat("Splash Damage: " + ItemTooltip.number(balance.center()) + " HP center / "
                        + ItemTooltip.number(balance.edge()) + " HP edge"),
                stat("Blast Radius: " + ItemTooltip.number(balance.radius()) + " blocks"),
                stat("Recharge: " + ItemTooltip.number(balance.cooldown() / 20.0) + " s"),
                Component.empty().insertion(STAT_ROW));
    }

    public int cooldownTicks() { return balance.cooldown(); }

    /** Canonical field rows are styled by the same inventory renderer as packed vehicle stats. */
    public void describe(ItemStack stack) {
        stack.editMeta(meta -> {
            var previous = meta.lore();
            var lore = new ArrayList<>(previous == null ? List.<Component>of() : previous);
            lore.removeIf(row -> STAT_ROW.equals(row.insertion()));
            int index = 0;
            while (index < lore.size() && !PlainTextComponentSerializer.plainText().serialize(lore.get(index)).startsWith("[")) {
                index++;
            }
            lore.addAll(index, stats);
            meta.lore(lore);
        });
    }

    private static Component stat(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false).insertion(STAT_ROW);
    }

    /** Use the same eligible targets and cover as the bolt when converging the barrel on the gunner's crosshair. */
    Location sight(Player shooter, Predicate<Block> cannonCarrier) {
        Location eye = shooter.getEyeLocation();
        if (!allowed(eye)) return null;
        var trace = trace(eye, eye.getDirection(), balance.range(), targets(shooter), cannonCarrier.negate());
        return trace.hit() == null ? null : trace.end();
    }

    record Balance(double range, double radius, double center, double edge, int cooldown) {
        Balance(ConfigurationSection config) {
            this(config.getDouble("range"), config.getDouble("radius"), config.getDouble("center-damage"),
                    config.getDouble("edge-damage"), config.getInt("cooldown-ticks"));
            if (config.getInt("schema-version") != 1) throw new IllegalArgumentException("combat/e-web.yml: schema");
        }

        Balance {
            if (!(range >= 1 && range <= 128 && radius > 0 && radius <= 12 && edge > 0 && edge <= center
                    && center <= 100 && cooldown >= 1 && cooldown <= 1200))
                throw new IllegalArgumentException("combat/e-web.yml: invalid range, splash damage, radius or cooldown");
        }

        double damage(double distance) {
            return distance <= radius ? center - (center - edge) * distance / radius : 0;
        }
    }

    /**
     * Check the length of the barrel first. An obstruction between the swivel and the muzzle must stop a shot
     * even when the muzzle itself has cleared the far side of a thin wall.
     */
    public boolean fire(Player shooter, Location pivot, Vector direction, Location muzzle, Predicate<Block> cannonCarrier) {
        World world = shooter.getWorld();
        double magnitude = direction.length();
        if (!shooter.isOnline() || shooter.isDead() || shooter.getGameMode() == GameMode.SPECTATOR
                || !Double.isFinite(magnitude) || magnitude < EPSILON || pivot.getWorld() != world
                || muzzle.getWorld() != world || !territories.combat(shooter.getLocation()) || !allowed(pivot)) return false;

        Predicate<Entity> targets = targets(shooter);
        Predicate<Block> solids = cannonCarrier.negate();
        Vector barrel = muzzle.toVector().subtract(pivot.toVector());
        double length = barrel.length();
        if (!Double.isFinite(length) || length > balance.range()) return false;
        var trace = length > EPSILON ? trace(pivot, barrel.multiply(1 / length), length, targets, solids) : null;
        Location origin = pivot;
        if (trace == null || (trace.hit() == null && trace.complete())) {
            if (!allowed(muzzle)) return false;
            origin = muzzle;
            trace = trace(muzzle, direction.clone().multiply(1 / magnitude), balance.range(), targets, solids);
        }
        world.playSound(origin, "mandomc:shoot.pulsecannon", SoundCategory.PLAYERS, 1.4f, .84f);
        trail(origin, trace.end());
        if (trace.hit() != null) impact(shooter, trace, targets, solids);
        return true;
    }

    private boolean allowed(Location point) {
        World world = point.getWorld();
        return point.getY() >= world.getMinHeight() && point.getY() < world.getMaxHeight()
                && world.isChunkLoaded(point.getBlockX() >> 4, point.getBlockZ() >> 4) && territories.combat(point);
    }

    private Predicate<Entity> targets(Player shooter) {
        ClanService clanService = clans.get();
        return entity -> entity instanceof LivingEntity living && eligible(shooter, living, clanService);
    }

    private boolean eligible(Player shooter, LivingEntity target, ClanService clanService) {
        if (target == shooter || target.isDead() || !target.isValid() || target.isInvulnerable()
                || !territories.combat(target.getLocation())) return false;
        if (target instanceof Player player)
            return player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR
                    && !StaffMode.active(player) && player.getWorld().getPVP()
                    && clanService != null && clanService.available() && !clanService.friendly(shooter, player);
        return target instanceof Enemy || target instanceof Mob mob && shooter.equals(mob.getTarget());
    }

    private record Trace(Location end, RayTraceResult hit, boolean complete) {}

    private Trace trace(Location from, Vector unit, double distance, Predicate<Entity> targets, Predicate<Block> solids) {
        double safe = safeDistance(from, unit, distance, this::allowed);
        var hit = safe > EPSILON ? from.getWorld().rayTrace(from, unit, safe, FluidCollisionMode.NEVER, true, 0,
                targets, solids) : null;
        Location end = hit == null ? from.clone().add(unit.clone().multiply(safe)) : hit.getHitPosition().toLocation(from.getWorld());
        return new Trace(end, hit, safe == distance);
    }

    /** Visit each crossed cell before asking Paper to trace blocks. The ray never requests an unloaded chunk. */
    static double safeDistance(Location start, Vector unit, double limit, Predicate<Location> allowed) {
        var cell = start.clone();
        int x = cell.getBlockX(), y = cell.getBlockY(), z = cell.getBlockZ();
        int dx = (int) Math.signum(unit.getX()), dy = (int) Math.signum(unit.getY()), dz = (int) Math.signum(unit.getZ());
        double stepX = Math.abs(1 / unit.getX()), stepY = Math.abs(1 / unit.getY()), stepZ = Math.abs(1 / unit.getZ());
        double nextX = crossing(start.getX(), x, unit.getX());
        double nextY = crossing(start.getY(), y, unit.getY());
        double nextZ = crossing(start.getZ(), z, unit.getZ());
        double entered = 0;
        while (entered <= limit) {
            cell.set(x, y, z);
            if (!allowed.test(cell)) return Math.max(0, entered - EPSILON);
            entered = Math.min(nextX, Math.min(nextY, nextZ));
            if (nextX == entered) { x += dx; nextX += stepX; }
            if (nextY == entered) { y += dy; nextY += stepY; }
            if (nextZ == entered) { z += dz; nextZ += stepZ; }
        }
        return limit;
    }

    private static double crossing(double start, int block, double component) {
        if (component == 0) return Double.POSITIVE_INFINITY;
        return ((component > 0 ? block + 1.0 : block) - start) / component;
    }

    private void impact(Player shooter, Trace trace, Predicate<Entity> targets, Predicate<Block> solids) {
        Location blast = trace.end().clone();
        var face = trace.hit().getHitBlockFace();
        if (trace.hit().getHitBlock() != null && face != null) blast.add(face.getDirection().multiply(.002));
        if (!allowed(blast)) return;
        World world = blast.getWorld();
        world.spawnParticle(Particle.FLASH, blast, 1, Color.fromRGB(255, 150, 90));
        world.spawnParticle(Particle.EXPLOSION, blast, 3, .3, .3, .3, 0);
        world.playSound(blast, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.3f, 1.15f);

        // A separate direct source keeps saber/melee listeners from treating splash as a swing.
        // The player remains the causing entity for kills, combat tags, territory and ally protection.
        Marker marker = world.spawn(blast, Marker.class, entity -> entity.setPersistent(false));
        try {
            var source = DamageSource.builder(DamageType.PLAYER_EXPLOSION).withCausingEntity(shooter)
                    .withDirectEntity(marker).withDamageLocation(blast).build();
            var direct = trace.hit().getHitEntity();
            if (direct instanceof LivingEntity living && targets.test(living)) living.damage(balance.center(), source);
            for (var target : world.getNearbyLivingEntities(blast, balance.radius())) {
                if (target == direct || !targets.test(target)) continue;
                Vector offset = target.getBoundingBox().getCenter().subtract(blast.toVector());
                double distance = offset.length();
                double damage = balance.damage(distance);
                if (damage <= 0) continue;
                if (distance > EPSILON) {
                    Vector unit = offset.multiply(1 / distance);
                    if (safeDistance(blast, unit, distance, this::allowed) < distance
                            || world.rayTraceBlocks(blast, unit, distance, FluidCollisionMode.NEVER, true, solids) != null) continue;
                }
                target.damage(damage, source);
            }
        } finally {
            marker.remove();
        }
    }

    private static void trail(Location start, Location end) {
        Vector line = end.toVector().subtract(start.toVector());
        double distance = line.length();
        if (distance < EPSILON) return;
        Vector step = line.multiply(.7 / distance);
        var point = start.clone();
        for (double d = 0; d <= distance; d += .7) {
            point.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, BOLT);
            point.add(step);
        }
    }
}
