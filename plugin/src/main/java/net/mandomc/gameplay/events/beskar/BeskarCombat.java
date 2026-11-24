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
        final boolean hook;
        Location pos;
        Vector direction;
        int life;
        Dart(Mob caster, Player target, boolean hook, Location pos, Vector direction) {
            this.caster = caster; this.target = target; this.hook = hook; this.pos = pos; this.direction = direction;
        }
    }
    private final Map<UUID, Guard> guards = new LinkedHashMap<>();
    private final List<Dart> darts = new ArrayList<>();
    private final BeskarArsenal weapons = new BeskarArsenal();
    private final Predicate<Location> allowed;
    private final double birdDamage, range, pull;
    private int tick;

    BeskarCombat(ConfigurationSection config, Predicate<Location> allowed) throws ReflectiveOperationException {
        this.allowed = allowed;
        birdDamage = config.getDouble("whistling-bird-damage", 4);
        range = config.getDouble("target-range", 25);
        pull = config.getDouble("grapple-strength", 1.2);
        if (!(birdDamage > 0 && birdDamage <= 20 && range >= 5 && range <= 32 && pull > 0 && pull <= 2))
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

    private boolean eligible(Player p, Mob mob) {
        return p != null && p.isOnline() && !p.isDead() && p.getWorld() == mob.getWorld()
                && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                && p.getLocation().distanceSquared(mob.getLocation()) <= range * range && allowed.test(p.getLocation());
    }

    private List<Player> visible(Mob mob) {
        return mob.getWorld().getPlayers().stream().filter(p -> eligible(p, mob) && mob.hasLineOfSight(p))
                .sorted(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(mob.getLocation()))).toList();
    }

    private void advance(Guard guard) {
        Mob mob = guard.mob;
        if (guard.attack == null) {
            if (tick < guard.next || tick % 5 != 0 || !allowed.test(mob.getLocation())) return;
            var players = visible(mob);
            if (players.isEmpty()) return;
            guard.target = players.getFirst();
            guard.attack = switch (guard.rig) {
                case "din_djarin" -> BOSS.get(Math.floorMod(guard.turn++, BOSS.size()));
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
        if (!eligible(player, mob) || !allowed.test(mob.getLocation()) || !mob.hasLineOfSight(player)) {
            guard.attack = null;
            return;
        }
        var aim = player.getLocation().add(0, player.getHeight() * 0.65, 0);
        if (tick % 3 == 0) weapons.aim(mob, aim);
        Attack attack = guard.attack;
        if (tick - guard.started < attack.windup + guard.fired * 4) return;
        if (attack == Attack.BIRDS) {
            var players = visible(mob);
            if (!players.isEmpty()) {
                mob.getWorld().playSound(mob.getEyeLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1, 1.8f);
                for (int i = 0; i < 3; i++) launch(mob, players.get(i % players.size()), false, i - 1);
            }
        } else if (attack == Attack.HOOK) {
            mob.getWorld().playSound(mob.getEyeLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1, 0.8f);
            launch(mob, player, true, 0);
        } else weapons.fire(mob, attack.weapon, aim);
        if (++guard.fired >= attack.rounds) guard.attack = null;
    }

    private void launch(Mob mob, Player player, boolean hook, int spread) {
        var pos = mob.getLocation().add(0, mob.getHeight() * 0.74, 0);
        var direction = chest(player).toVector().subtract(pos.toVector());
        if (direction.lengthSquared() < 0.001) return;
        direction.normalize();
        if (!hook) direction.rotateAroundY(spread * 0.55).setY(direction.getY() + 0.22).normalize();
        darts.add(new Dart(mob, player, hook, pos, direction));
    }

    private static Location chest(Player p) { return p.getLocation().add(0, p.getHeight() * 0.62, 0); }

    private boolean advance(Dart d) {
        if (++d.life > (d.hook ? 14 : 42) || !d.caster.isValid() || d.caster.isDead()
                || !eligible(d.target, d.caster) || !allowed.test(d.caster.getLocation())) return true;
        var world = d.pos.getWorld();
        var delta = chest(d.target).toVector().subtract(d.pos.toVector());
        if (!d.hook && delta.lengthSquared() > 0.001)
            d.direction = d.direction.multiply(0.62).add(delta.normalize().multiply(0.38)).normalize();
        double step = d.hook ? 1.5 : 0.72;
        var block = world.rayTraceBlocks(d.pos, d.direction, step, FluidCollisionMode.NEVER, true);
        var body = d.target.getBoundingBox().expand(0.13).rayTrace(d.pos.toVector(), d.direction, step);
        if (body != null && (block == null || body.getHitPosition().distanceSquared(d.pos.toVector())
                < block.getHitPosition().distanceSquared(d.pos.toVector()))) {
            if (d.hook) {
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
        if (block != null) return true;
        d.pos.add(d.direction.clone().multiply(step));
        if (d.hook) {
            var wrist = d.caster.getEyeLocation();
            var line = d.pos.toVector().subtract(wrist.toVector());
            int samples = Math.max(1, (int)Math.ceil(line.length() * 2));
            line.multiply(1.0 / samples);
            for (int i = 0; i < samples; i++) world.spawnParticle(Particle.DUST, wrist.add(line), 1, 0, 0, 0, 0, CABLE);
        } else world.spawnParticle(Particle.ELECTRIC_SPARK, d.pos, 3, 0.025, 0.025, 0.025, 0.01);
        return false;
    }
}
