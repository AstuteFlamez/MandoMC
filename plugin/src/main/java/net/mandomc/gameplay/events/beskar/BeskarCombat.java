package net.mandomc.gameplay.events.beskar;

import java.util.*;
import java.util.function.Predicate;
import net.mandomc.integrations.weapons.BeskarArsenal;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** A mine defender locks onto one player for the duration of each animation. */
final class BeskarCombat {
    private enum Attack {
        WESTAR("attack1", "Westar35", 14, 3, 72), GALAAR("attack1", "Galaar15", 18, 3, 84),
        PISTOL("pistol", "IB94", 9, 1, 50), RIFLE("rifle", "AmbanRifle", 30, 1, 82),
        BIRDS("whistling_birds", "", 14, 1, 66), HOOK("grappling_hook", "", 20, 1, 82);
        final String clip, weapon;
        final int windup, rounds, interval;
        Attack(String clip, String weapon, int windup, int rounds, int interval) {
            this.clip = clip; this.weapon = weapon; this.windup = windup; this.rounds = rounds; this.interval = interval;
        }
    }
    private static final List<Attack> BOSS = List.of(Attack.PISTOL, Attack.BIRDS, Attack.RIFLE, Attack.HOOK);
    private static final Particle.DustOptions CABLE = new Particle.DustOptions(Color.fromRGB(145, 156, 164), 0.6f);

    private static final class Guard {
        final Mob mob;
        final String rig;
        int turn, next, fired, started;
        Attack attack;
        Player target;
        Guard(Mob mob, String rig) { this.mob = mob; this.rig = rig; }
    }
    private static final class Dart {
        final Mob caster;
        final Player target;
        final BirdFlight bird;
        Location pos;
        Vector direction;
        int life;
        Dart(Mob caster, Player target, BirdFlight bird, Location pos, Vector direction) {
            this.caster = caster; this.target = target; this.bird = bird; this.pos = pos; this.direction = direction;
        }
    }
    private final Map<UUID, Guard> guards = new LinkedHashMap<>();
    private final List<Dart> darts = new ArrayList<>();
    private final BeskarArsenal weapons = new BeskarArsenal();
    private final Predicate<Location> allowed;
    private final double birdDamage, range, hookRange, pull;
    private int tick;

    BeskarCombat(ConfigurationSection config, Predicate<Location> allowed) throws ReflectiveOperationException {
        this.allowed = allowed;
        birdDamage = config.getDouble("whistling-bird-damage", 4);
        range = config.getDouble("target-range", 25);
        hookRange = config.getDouble("grapple-range", 36);
        pull = config.getDouble("grapple-strength", 1.2);
        if (!(birdDamage > 0 && birdDamage <= 20 && range >= 5 && range <= 32 && hookRange >= range && hookRange <= 48 && pull > 0 && pull <= 2))
            throw new IllegalArgumentException("Invalid Beskar combat settings");
    }

    void add(Mob mob, String type) {
        String rig = switch (type) {
            case "DinDjarin" -> "din_djarin";
            case "BeskarGunslinger" -> "mandalorian_j";
            case "BeskarSentry" -> "mandalorian_c";
            default -> throw new IllegalArgumentException("Unknown defender " + type);
        };
        guards.put(mob.getUniqueId(), new Guard(mob, rig));
    }

    void clear() { guards.clear(); darts.clear(); }

    void tick() {
        tick++;
        guards.values().removeIf(g -> g.mob.isDead() || !g.mob.isValid());
        for (var guard : guards.values()) advance(guard);
        darts.removeIf(this::advance);
    }

    private boolean eligible(Player p, Mob mob, double reach) {
        return p != null && p.isOnline() && !p.isDead() && p.getWorld() == mob.getWorld()
                && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                && p.getLocation().distanceSquared(mob.getLocation()) <= reach * reach && allowed.test(p.getLocation());
    }

    private List<Player> visible(Mob mob, double reach) {
        return mob.getWorld().getPlayers().stream().filter(p -> eligible(p, mob, reach) && mob.hasLineOfSight(p))
                .sorted(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(mob.getLocation()))).toList();
    }

    private void advance(Guard guard) {
        Mob mob = guard.mob;
        if (guard.attack == null) {
            if (tick < guard.next || tick % 5 != 0 || !allowed.test(mob.getLocation())) return;
            var players = visible(mob, guard.rig.equals("din_djarin") ? hookRange : range);
            if (players.isEmpty()) return;
            guard.target = players.getFirst();
            guard.attack = switch (guard.rig) {
                case "din_djarin" -> guard.target.getLocation().distanceSquared(mob.getLocation()) > range * range
                        ? Attack.HOOK : BOSS.get(Math.floorMod(guard.turn++, BOSS.size()));
                case "mandalorian_j" -> Attack.WESTAR;
                default -> Attack.GALAAR;
            };
            guard.started = tick;
            guard.next = tick + guard.attack.interval;
            guard.fired = 0;
            weapons.aim(mob, guard.target.getEyeLocation());
            weapons.animate(mob, guard.rig, guard.attack.clip);
        }
        Player player = guard.target;
        if (!eligible(player, mob, guard.attack == Attack.HOOK ? hookRange : range) || !allowed.test(mob.getLocation()) || !mob.hasLineOfSight(player)) {
            guard.attack = null;
            return;
        }
        var aim = player.getLocation().add(0, player.getHeight() * 0.65, 0);
        if (tick % 3 == 0) weapons.aim(mob, aim);
        Attack attack = guard.attack;
        if (tick - guard.started < attack.windup + guard.fired * 4) return;
        if (attack == Attack.BIRDS) {
            var players = visible(mob, range);
            if (!players.isEmpty()) {
                mob.getWorld().playSound(mob.getEyeLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1, 1.8f);
                var wrist = weapons.gauntlet(mob);
                double phase = (tick * 0.37) % Math.TAU;
                int winding = (guard.turn / BOSS.size() % 2 == 0) ? 1 : -1;
                for (int i = 0; i < BirdFlight.COUNT; i++) {
                    Player target = players.get(i % players.size());
                    launch(mob, target, wrist, new BirdFlight(wrist.toVector(), chest(target).toVector(), i, phase, winding));
                }
            }
        } else if (attack == Attack.HOOK) {
            mob.getWorld().playSound(mob.getEyeLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1, 0.8f);
            launch(mob, player, weapons.gauntlet(mob), null);
        } else weapons.fire(mob, attack.weapon, aim);
        if (++guard.fired >= attack.rounds) guard.attack = null;
    }

    private void launch(Mob mob, Player player, Location wrist, BirdFlight bird) {
        var direction = chest(player).subtract(wrist).toVector();
        if (direction.lengthSquared() < 0.001) return;
        darts.add(new Dart(mob, player, bird, wrist.clone(), direction.normalize()));
    }

    private static Location chest(Player p) { return p.getLocation().add(0, p.getHeight() * 0.62, 0); }

    private boolean advance(Dart d) {
        boolean hook = d.bird == null;
        if (++d.life > (hook ? Math.ceil((hookRange + 1) / 1.7) : 68) || !d.caster.isValid() || d.caster.isDead()
                || d.pos.getWorld() != d.caster.getWorld() || !eligible(d.target, d.caster, hook ? hookRange : range)
                || !allowed.test(d.caster.getLocation())) return true;
        var world = d.pos.getWorld();
        double step = 1.7;
        if (!hook) {
            Vector target = chest(d.target).toVector();
            Vector current = d.pos.toVector();
            Vector waypoint = d.bird.point(d.life, target);
            if (current.distanceSquared(target) > 2.25) {
                for (var neighbor : darts) {
                    if (neighbor != d && neighbor.bird != null && neighbor.caster == d.caster)
                        d.bird.separate(waypoint, neighbor.pos.toVector(), d.direction);
                }
            }
            Vector travel = waypoint.subtract(current);
            step = Math.min(1.35, travel.length());
            if (step < 0.0001) return false;
            d.direction = travel.normalize();
        }
        var block = world.rayTraceBlocks(d.pos, d.direction, step, FluidCollisionMode.NEVER, true);
        var body = d.target.getBoundingBox().expand(0.13).rayTrace(d.pos.toVector(), d.direction, step);
        if (body != null && (block == null || body.getHitPosition().distanceSquared(d.pos.toVector())
                < block.getHitPosition().distanceSquared(d.pos.toVector()))) {
            if (hook) {
                drawHook(d, body.getHitPosition().toLocation(world));
                if (!d.caster.hasLineOfSight(d.target)) return true;
                var reel = d.caster.getLocation().toVector().subtract(d.target.getLocation().toVector());
                if (reel.lengthSquared() > 1) d.target.setVelocity(reel.normalize().multiply(pull).setY(0.20));
                world.playSound(d.target.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1, 1.4f);
            } else {
                world.spawnParticle(Particle.FLASH, d.pos, 1, Color.WHITE);
                world.playSound(d.pos, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.65f, 1.7f);
                // Direct attribution keeps the damage event cancellable on peaceful Mandalore.
                d.target.damage(birdDamage, DamageSource.builder(DamageType.MAGIC).withDirectEntity(d.caster).build());
            }
            return true;
        }
        if (block != null) {
            if (hook) drawHook(d, block.getHitPosition().toLocation(world));
            return true;
        }
        var previous = d.pos.clone();
        d.pos.add(d.direction.clone().multiply(step));
        if (hook) {
            Location wrist = weapons.gauntlet(d.caster);
            if (wrist.distanceSquared(d.pos) > (hookRange + 1) * (hookRange + 1)) return true;
            drawHook(d, d.pos);
        } else {
            world.spawnParticle(Particle.END_ROD, previous.add(d.direction.clone().multiply(step * 0.5)), 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.ELECTRIC_SPARK, d.pos, 2, 0.02, 0.02, 0.02, 0.005);
        }
        return false;
    }

    private void drawHook(Dart dart, Location tip) {
        Location wrist = weapons.gauntlet(dart.caster);
        Vector line = tip.toVector().subtract(wrist.toVector());
        int samples = Math.max(1, (int) Math.ceil(line.length() * 1.5));
        line.multiply(1.0 / samples);
        for (int i = 0; i < samples; i++)
            tip.getWorld().spawnParticle(Particle.DUST, wrist.add(line), 1, 0, 0, 0, 0, CABLE);
        tip.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, tip, 4, 0.04, 0.04, 0.04, 0.01);
    }
}
