package net.mandomc.gameplay.trophies;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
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
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Server-thread red bolts with swept collision and one attributed hit per exposed victim. */
public final class EWebWeapon {
    private static final double EPSILON = 1e-5;
    private static final String STAT_ROW = "mandomc:e-web-stat";
    private static final NamespacedKey RED_BOLT = new NamespacedKey("mandomc", "projectiles/e_web_bolt");
    private static final int MAX_BOLTS = 256;
    private static final double BOLT_RADIUS = .06;
    private final Deque<Bolt> bolts = new ArrayDeque<>();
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

    record Balance(double range, double radius, double center, double edge, int cooldown, double speed) {
        Balance(ConfigurationSection config) {
            this(config.getDouble("range"), config.getDouble("radius"), config.getDouble("center-damage"),
                    config.getDouble("edge-damage"), config.getInt("cooldown-ticks"),
                    config.getDouble("bolt-speed-blocks-per-tick", 4.5));
            if (config.getInt("schema-version") != 1) throw new IllegalArgumentException("combat/e-web.yml: schema");
        }

        Balance {
            if (!(range >= 1 && range <= 128 && radius > 0 && radius <= 12 && edge > 0 && edge <= center
                    && center <= 100 && cooldown >= 1 && cooldown <= 1200 && speed >= .25 && speed <= 16))
                throw new IllegalArgumentException("combat/e-web.yml: invalid range, splash damage, radius, cooldown or speed");
        }

        double damage(double distance) {
            return distance <= radius ? center - (center - edge) * distance / radius : 0;
        }
    }

    private record Bolt(Player shooter, ItemDisplay display, Vector direction, Predicate<Block> solids,
                        double remaining) {}

    /** Resolve anything inside the barrel before spawning a bolt at its muzzle. */
    public boolean fire(Player shooter, Location pivot, Vector direction, Location muzzle, Predicate<Block> cannonCarrier) {
        World world = shooter.getWorld();
        double magnitude = direction.length();
        if (bolts.size() >= MAX_BOLTS || !mayShoot(shooter) || !Double.isFinite(magnitude) || magnitude < EPSILON
                || pivot.getWorld() != world || muzzle.getWorld() != world || !allowed(pivot)) return false;

        Vector unit = direction.clone().multiply(1 / magnitude);
        Predicate<Block> solids = cannonCarrier.negate();
        Vector barrel = muzzle.toVector().subtract(pivot.toVector());
        double length = barrel.length();
        if (!Double.isFinite(length) || length > balance.range()) return false;
        var targets = targets(shooter);
        var obstruction = length > EPSILON ? trace(pivot, barrel.multiply(1 / length), length, targets, solids) : null;
        if (obstruction != null && !obstruction.complete() && obstruction.hit() == null) return false;
        boolean blocked = obstruction != null && obstruction.hit() != null;
        var start = (blocked ? pivot : muzzle).clone().setDirection(unit);
        if (!allowed(start)) return false;
        var display = world.spawn(start, ItemDisplay.class, entity -> {
            var item = ItemStack.of(Material.ECHO_SHARD);
            item.editMeta(meta -> meta.setItemModel(RED_BOLT));
            entity.setItemStack(item);
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setTeleportDuration(1);
            entity.setViewRange(2);
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
        });
        var bolt = new Bolt(shooter, display, unit, solids, balance.range());
        world.playSound(start, "mandomc:shoot.e-11", SoundCategory.PLAYERS, 1.4f, .9f);
        if (blocked) {
            try { impact(bolt, obstruction, targets); }
            finally { display.remove(); }
        } else {
            bolts.addLast(bolt);
        }
        return true;
    }

    /** Advance from the actual last position and test the whole segment before moving the display. */
    public void tick() {
        for (int count = bolts.size(); count > 0 && !bolts.isEmpty(); count--) {
            var bolt = bolts.removeFirst();
            var display = bolt.display();
            var shooter = bolt.shooter();
            var from = display.getLocation();
            if (!display.isValid() || !mayShoot(shooter) || shooter.getWorld() != from.getWorld() || !allowed(from)) {
                display.remove();
                continue;
            }
            double step = Math.min(balance.speed(), bolt.remaining());
            var targets = targets(shooter);
            var segment = trace(from, bolt.direction(), step, targets, bolt.solids());
            if (segment.hit() != null) {
                try { impact(bolt, segment, targets); }
                finally { display.remove(); }
            } else if (!segment.complete() || step >= bolt.remaining()) {
                display.remove();
            } else {
                if (display.teleport(segment.end())) {
                    bolts.addLast(new Bolt(shooter, display, bolt.direction(), bolt.solids(), bolt.remaining() - step));
                } else {
                    display.remove();
                }
            }
        }
    }

    private boolean mayShoot(Player shooter) {
        return shooter.isOnline() && !shooter.isDead() && shooter.getGameMode() != GameMode.SPECTATOR
                && territories.combat(shooter.getLocation());
    }

    public void close() {
        for (var bolt : bolts) bolt.display().remove();
        bolts.clear();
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
        if (target.equals(shooter) || target.isDead() || !target.isValid() || target.isInvulnerable()
                || !territories.combat(target.getLocation())) return false;
        if (target instanceof Player player)
            return player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR
                    && !StaffMode.active(player) && player.getWorld().getPVP()
                    && clanService != null && clanService.available() && !clanService.friendly(shooter, player);
        // Several wild species and scripted opponents use pigs, horses or villagers as their base.
        return target instanceof Mob;
    }

    private record Trace(Location end, RayTraceResult hit, boolean complete) {}

    private Trace trace(Location from, Vector unit, double distance, Predicate<Entity> targets, Predicate<Block> solids) {
        double safe = safeDistance(from, unit, distance, this::allowed);
        var hit = safe > EPSILON ? from.getWorld().rayTrace(from, unit, safe, FluidCollisionMode.NEVER, true, BOLT_RADIUS,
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

    private void impact(Bolt bolt, Trace trace, Predicate<Entity> targets) {
        Location blast = trace.end().clone();
        var face = trace.hit().getHitBlockFace();
        if (trace.hit().getHitBlock() != null && face != null) blast.add(face.getDirection().multiply(.002));
        if (!allowed(blast)) return;
        World world = blast.getWorld();
        world.spawnParticle(Particle.FLASH, blast, 1, Color.fromRGB(255, 150, 90));
        world.spawnParticle(Particle.EXPLOSION, blast, 3, .3, .3, .3, 0);
        world.playSound(blast, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.3f, 1.15f);

        // Keep the gunner responsible for combat tags and drops without invoking melee listeners.
        var direct = trace.hit().getHitEntity();
        if (direct instanceof LivingEntity living && targets.test(living)) {
            living.damage(balance.center(), source(DamageType.ARROW, bolt, blast));
        }
        var splash = source(DamageType.PLAYER_EXPLOSION, bolt, blast);
        for (var target : world.getNearbyLivingEntities(blast, balance.radius())) {
            if (target.equals(direct) || !targets.test(target)) continue;
            Vector offset = target.getBoundingBox().getCenter().subtract(blast.toVector());
            double distance = offset.length();
            double damage = balance.damage(distance);
            if (damage <= 0) continue;
            if (distance > EPSILON) {
                Vector unit = offset.multiply(1 / distance);
                if (safeDistance(blast, unit, distance, this::allowed) < distance
                        || world.rayTraceBlocks(blast, unit, distance, FluidCollisionMode.NEVER, true, bolt.solids()) != null) continue;
            }
            target.damage(damage, splash);
        }
    }

    private DamageSource source(DamageType type, Bolt bolt, Location blast) {
        return DamageSource.builder(type).withCausingEntity(bolt.shooter()).withDirectEntity(bolt.display())
                .withDamageLocation(blast).build();
    }
}
