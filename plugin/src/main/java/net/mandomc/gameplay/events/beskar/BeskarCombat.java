package net.mandomc.gameplay.events.beskar;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.mandomc.integrations.weapons.BeskarArsenal;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** A mine defender locks onto one opponent for the duration of each animation. */
final class BeskarCombat {
    private enum Attack {
        WESTAR("attack1", "Westar35", 14, 4, 72), JET_SHOT("attack2", "Westar35", 20, 1, 72),
        FLAME("attack3", "", 20, 8, 85), DODGE_LEFT("dodge_left", "", 5, 1, 50),
        DODGE_RIGHT("dodge_right", "", 5, 1, 45),
        GALAAR("attack1", "Galaar15", 18, 3, 84), GALAAR_QUICK("attack2", "Galaar15", 9, 3, 65),
        PISTOL("pistol", "IB94", 9, 1, 50), RIFLE("rifle", "AmbanRifle", 30, 1, 82),
        BIRDS("whistling_birds", "", 14, 1, 66), HOOK("grappling_hook", "", 20, 1, 82),
        VIBROBLADE("melee", "", 21, 1, 50);
        final String clip, weapon;
        final int windup, rounds, interval;
        Attack(String clip, String weapon, int windup, int rounds, int interval) {
            this.clip = clip; this.weapon = weapon; this.windup = windup; this.rounds = rounds; this.interval = interval;
        }
    }
    private static final List<Attack> BOSS = List.of(Attack.PISTOL, Attack.BIRDS, Attack.RIFLE, Attack.HOOK);
    private static final List<Attack> GUNSLINGER = List.of(Attack.WESTAR, Attack.JET_SHOT, Attack.FLAME);
    private static final double GRAPPLE_STANDOFF = 1.5;
    private static final Particle.DustOptions CABLE = new Particle.DustOptions(Color.fromRGB(145, 156, 164), 0.6f);

    private static final class Guard {
        final Mob mob;
        final String rig;
        int turn, next, fired, started;
        boolean dodgePending, dodgeRight;
        int nextDodge;
        Location lastSeen;
        int seenAt;
        Attack attack;
        String plantedClip;
        LivingEntity target;
        Guard(Mob mob, String rig) { this.mob = mob; this.rig = rig; }
    }
    private static final class Dart {
        final Mob caster;
        final LivingEntity target;
        final BirdFlight bird;
        Location pos;
        Vector direction;
        int life;
        Dart(Mob caster, LivingEntity target, BirdFlight bird, Location pos, Vector direction) {
            this.caster = caster; this.target = target; this.bird = bird; this.pos = pos; this.direction = direction;
        }
    }
    private record Reel(Mob caster, LivingEntity target, Vector offset, int expires) {}
    private final Map<UUID, Reel> reels = new HashMap<>();
    private final Map<UUID, Guard> guards = new LinkedHashMap<>();
    private final List<Dart> darts = new ArrayList<>();
    private final BeskarArsenal weapons = new BeskarArsenal();
    private final Predicate<Location> allowed;
    private final BiPredicate<Mob, LivingEntity> rivals;
    private final double birdDamage, range, hookRange, pull, flameReach, flameDamage, bladeReach, bladeDamage;
    private int tick;

    BeskarCombat(ConfigurationSection config, Predicate<Location> allowed,
                 BiPredicate<Mob, LivingEntity> rivals) throws ReflectiveOperationException {
        this.allowed = allowed;
        this.rivals = rivals;
        birdDamage = config.getDouble("whistling-bird-damage", 4);
        range = config.getDouble("target-range", 25);
        hookRange = config.getDouble("grapple-range", 36);
        bladeReach = config.getDouble("vibroblade-range", 3);
        bladeDamage = config.getDouble("vibroblade-damage", 7);
        if (!(bladeReach >= 2 && bladeReach <= 4 && bladeDamage > 0 && bladeDamage <= 20))
            throw new IllegalArgumentException("Invalid Beskar vibroblade range or damage");
        flameReach = config.getDouble("gunslinger-flame-range", 9);
        flameDamage = config.getDouble("gunslinger-flame-damage", 2);
        if (!(flameReach >= 2 && flameReach <= range && flameDamage > 0 && flameDamage <= 20))
            throw new IllegalArgumentException("Invalid gunslinger flame range or damage");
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

    void clear() { guards.clear(); darts.clear(); reels.clear(); }

    void tick() {
        tick++;
        guards.values().removeIf(g -> g.mob.isDead() || !g.mob.isValid());
        for (var guard : guards.values()) advance(guard);
        darts.removeIf(this::advance);
        reels.values().removeIf(this::reelIn);
    }

    private boolean eligible(LivingEntity target, Mob mob, double reach) {
        if (target == null || !target.isValid() || target.isDead() || target.getWorld() != mob.getWorld()
                || target.getLocation().distanceSquared(mob.getLocation()) > reach * reach
                || !allowed.test(target.getLocation())) return false;
        if (target instanceof Player player) {
            return player.isOnline() && (player.getGameMode() == GameMode.SURVIVAL
                    || player.getGameMode() == GameMode.ADVENTURE);
        }
        return rivals.test(mob, target);
    }

    private List<LivingEntity> visible(Mob mob, double reach) {
        var nearest = Comparator.comparingDouble((LivingEntity target) ->
                target.getLocation().distanceSquared(mob.getLocation()));
        List<LivingEntity> players = mob.getWorld().getPlayers().stream()
                .filter(player -> eligible(player, mob, reach) && mob.hasLineOfSight(player))
                .map(LivingEntity.class::cast).sorted(nearest).toList();
        if (!players.isEmpty()) return players;
        return mob.getWorld().getNearbyLivingEntities(mob.getLocation(), reach).stream()
                .filter(target -> !(target instanceof Player) && eligible(target, mob, reach) && mob.hasLineOfSight(target))
                .sorted(nearest).toList();
    }

    void onPlayerHit(Mob mob, Player attacker) {
        Guard guard = guards.get(mob.getUniqueId());
        if (guard != null && guard.rig.equals("mandalorian_j") && tick >= guard.nextDodge
                && allowed.test(mob.getLocation()) && eligible(attacker, mob, range)) guard.dodgePending = true;
    }

    private Attack nextAttack(Guard guard, double distance) {
        if (guard.rig.equals("din_djarin")) {
            if (distance <= bladeReach) return Attack.VIBROBLADE;
            return distance > range ? Attack.HOOK : BOSS.get(Math.floorMod(guard.turn++, BOSS.size()));
        }
        if (guard.rig.equals("mandalorian_c")) return (guard.turn++ & 1) == 0 ? Attack.GALAAR : Attack.GALAAR_QUICK;
        if (guard.dodgePending) {
            guard.dodgePending = false;
            guard.nextDodge = tick + 125;
            guard.dodgeRight = !guard.dodgeRight;
            return guard.dodgeRight ? Attack.DODGE_RIGHT : Attack.DODGE_LEFT;
        }
        Attack attack = GUNSLINGER.get(Math.floorMod(guard.turn++, GUNSLINGER.size()));
        if (attack == Attack.FLAME && distance > flameReach)
            attack = GUNSLINGER.get(Math.floorMod(guard.turn++, GUNSLINGER.size()));
        return attack;
    }

    private void track(Guard guard, Location point, boolean approach) {
        Mob mob = guard.mob;
        var path = mob.getPathfinder();
        if (approach && guard.plantedClip != null) {
            if (weapons.playing(mob, guard.rig, guard.plantedClip)) approach = false;
            else guard.plantedClip = null;
        }
        if (approach && mob.hasAI()) {
            if (tick % 10 == 0 || (!path.hasPath() && tick % 4 == 0)) path.moveTo(point, 1);
        } else if (path.hasPath()) path.stopPathfinding();
        var aim = point.clone().add(0, 1.35, 0);
        mob.lookAt(aim, 360, 360);
        weapons.aim(mob, aim);
    }

    private void advance(Guard guard) {
        Mob mob = guard.mob;
        boolean boss = guard.rig.equals("din_djarin");
        double sight = boss ? hookRange : Math.max(28, range);
        boolean permitted = allowed.test(mob.getLocation());
        if (!permitted || !eligible(guard.target, mob, sight) || !mob.hasLineOfSight(guard.target)) {
            guard.attack = null;
            guard.target = null;
            if (permitted && tick % 5 == 0) guard.target = visible(mob, sight).stream().findFirst().orElse(null);
            if (guard.target == null) {
                if (permitted && guard.lastSeen != null && guard.lastSeen.getWorld() == mob.getWorld() && tick - guard.seenAt <= 30)
                    track(guard, guard.lastSeen, mob.getLocation().distanceSquared(guard.lastSeen) > 4);
                else if (guard.lastSeen != null) {
                    mob.getPathfinder().stopPathfinding();
                    guard.lastSeen = null;
                    guard.dodgePending = false;
                }
                return;
            }
        }
        Reel reel = reels.get(guard.target.getUniqueId());
        boolean reelingTarget = reel != null && reel.caster() == mob;
        if (boss && guard.attack == null && tick >= guard.next && !reelingTarget
                && !eligible(guard.target, mob, bladeReach)) {
            guard.target = visible(mob, bladeReach).stream().findFirst().orElse(guard.target);
        }
        LivingEntity opponent = guard.target;
        guard.lastSeen = opponent.getLocation();
        guard.seenAt = tick;
        double distance = guard.lastSeen.distance(mob.getLocation());
        track(guard, guard.lastSeen, guard.attack == null && distance > 8);
        if (guard.attack == null) {
            if (tick < guard.next || reelingTarget || distance > (boss ? hookRange : range)) return;
            startAttack(guard, nextAttack(guard, distance));
        }
        Attack attack = guard.attack;
        if (distance > (attack == Attack.HOOK ? hookRange : range)) {
            guard.attack = null;
            return;
        }
        var aim = chest(opponent);
        if (tick - guard.started < attack.windup + guard.fired * 4) return;
        if (attack == Attack.BIRDS) {
            var opponents = visible(mob, range);
            if (!opponents.isEmpty()) {
                mob.getWorld().playSound(mob.getEyeLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1, 1.8f);
                var wrist = weapons.gauntlet(mob);
                double phase = (tick * 0.37) % Math.TAU;
                int winding = (guard.turn / BOSS.size() % 2 == 0) ? 1 : -1;
                for (int i = 0; i < BirdFlight.COUNT; i++) {
                    LivingEntity target = opponents.get(i % opponents.size());
                    launch(mob, target, wrist, new BirdFlight(wrist.toVector(), chest(target).toVector(), i, phase, winding));
                }
            }
        } else if (attack == Attack.HOOK) {
            mob.getWorld().playSound(mob.getEyeLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1, 0.8f);
            launch(mob, opponent, weapons.gauntlet(mob), null);
        } else if (attack == Attack.VIBROBLADE) {
            mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 1.1f);
            if (distance <= bladeReach)
                opponent.damage(bladeDamage, DamageSource.builder(DamageType.MOB_ATTACK).withDirectEntity(mob).build());
        } else if (attack == Attack.FLAME) {
            spray(guard, aim);
        } else if (attack == Attack.DODGE_LEFT || attack == Attack.DODGE_RIGHT) {
            var side = new Vector(1, 0, 0).rotateAroundY(-Math.toRadians(mob.getYaw()));
            side.multiply(attack == Attack.DODGE_LEFT ? 0.32 : -0.32);
            var landing = mob.getLocation().add(side.clone().multiply(3));
            if (allowed.test(landing) && !mob.collidesAt(landing) && !landing.clone().subtract(0, 1, 0).getBlock().isPassable())
                mob.setVelocity(side.setY(0.15));
        } else weapons.fire(mob, attack.weapon, aim);
        if (++guard.fired >= attack.rounds) guard.attack = null;
    }

    private void startAttack(Guard guard, Attack attack) {
        Mob mob = guard.mob;
        guard.attack = attack;
        guard.started = tick;
        guard.next = tick + attack.interval;
        guard.fired = 0;
        weapons.animate(mob, guard.rig, attack.clip);
        if (guard.rig.equals("din_djarin")) {
            guard.plantedClip = attack.clip;
            mob.getPathfinder().stopPathfinding();
        }
        if (attack == Attack.JET_SHOT) {
            mob.getWorld().playSound(mob.getLocation(), "mandomc:mobs.jetpack", 1, 1);
            if (mob.isOnGround() && !mob.collidesAt(mob.getLocation().add(0, 0.7, 0)))
                mob.setVelocity(mob.getVelocity().setY(0.4));
        }
    }

    private void spray(Guard guard, Location aim) {
        Mob mob = guard.mob;
        Location wrist = weapons.flameWrist(mob);
        World world = wrist.getWorld();
        Vector fromEye = wrist.toVector().subtract(mob.getEyeLocation().toVector());
        if (fromEye.lengthSquared() > 0.0001 && world.rayTraceBlocks(mob.getEyeLocation(), fromEye, fromEye.length(),
                FluidCollisionMode.NEVER, true) != null) return;
        Vector direction = aim.toVector().subtract(wrist.toVector());
        if (direction.lengthSquared() < 0.0001) return;
        direction.normalize().rotateAroundY(Math.toRadians(6 * Math.sin(guard.fired * Math.PI / 3.5)));
        var wall = world.rayTraceBlocks(wrist, direction, flameReach, FluidCollisionMode.NEVER, true);
        double reach = wall == null ? flameReach : wrist.toVector().distance(wall.getHitPosition());
        if (guard.fired == 0) world.playSound(wrist, "mandomc:mobs.flamethrower", 1, 1);
        for (double d = 0; d < reach; d += 0.4) {
            Location at = wrist.clone().add(direction.clone().multiply(d));
            if (!allowed.test(at)) { reach = d; break; }
            world.spawnParticle(Particle.FLAME, at, 3, 0.08, 0.08, 0.08, 0.012);
            world.spawnParticle(Particle.LARGE_SMOKE, at, 1, 0.06, 0.06, 0.06, 0.005);
        }
        if (guard.fired % 3 != 0 || reach < 0.01) return;
        for (var target : world.getNearbyLivingEntities(wrist, flameReach + 1)) {
            if (!eligible(target, mob, range) || !mob.hasLineOfSight(target)) continue;
            var box = target.getBoundingBox().expand(0.18);
            if (box.contains(wrist.toVector()) || box.rayTrace(wrist.toVector(), direction, reach) != null)
                target.damage(flameDamage, DamageSource.builder(DamageType.IN_FIRE).withDirectEntity(mob).build());
        }
    }

    private void launch(Mob mob, LivingEntity target, Location wrist, BirdFlight bird) {
        var direction = chest(target).subtract(wrist).toVector();
        if (direction.lengthSquared() < 0.001) return;
        darts.add(new Dart(mob, target, bird, wrist.clone(), direction.normalize()));
    }

    private static Location chest(LivingEntity target) {
        return target.getLocation().add(0, target.getHeight() * 0.62, 0);
    }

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
                drawHook(d.caster, body.getHitPosition().toLocation(world));
                if (!d.caster.hasLineOfSight(d.target)) return true;
                latch(d.caster, d.target);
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
            if (hook) drawHook(d.caster, block.getHitPosition().toLocation(world));
            return true;
        }
        var previous = d.pos.clone();
        d.pos.add(d.direction.clone().multiply(step));
        if (hook) {
            Location wrist = weapons.gauntlet(d.caster);
            if (wrist.distanceSquared(d.pos) > (hookRange + 1) * (hookRange + 1)) return true;
            drawHook(d.caster, d.pos);
        } else {
            world.spawnParticle(Particle.END_ROD, previous.add(d.direction.clone().multiply(step * 0.5)), 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.ELECTRIC_SPARK, d.pos, 2, 0.02, 0.02, 0.02, 0.005);
        }
        return false;
    }

    private void latch(Mob caster, LivingEntity target) {
        Location boss = caster.getLocation();
        Vector offset = target.getLocation().toVector().subtract(boss.toVector());
        if (offset.lengthSquared() <= 4 || target.isInsideVehicle()) return;
        offset.setY(0);
        if (offset.lengthSquared() < 0.0001)
            offset = new Location(boss.getWorld(), 0, 0, 0, boss.getYaw(), 0).getDirection();
        offset.normalize().multiply(GRAPPLE_STANDOFF);
        int lifetime = (int) Math.min(120, Math.ceil(hookRange / pull) + 30);
        reels.put(target.getUniqueId(), new Reel(caster, target, offset, tick + lifetime));
    }

    private boolean reelIn(Reel reel) {
        Mob caster = reel.caster();
        LivingEntity target = reel.target();
        if (tick > reel.expires() || !caster.isValid() || caster.isDead() || target.isInsideVehicle()
                || !eligible(target, caster, hookRange) || !allowed.test(caster.getLocation())
                || !caster.hasLineOfSight(target)) return true;
        Location feet = target.getLocation();
        Location boss = caster.getLocation();
        Vector travel = boss.clone().add(reel.offset()).toVector().subtract(feet.toVector());
        double remaining = travel.length();
        if (remaining <= 0.22 || (feet.distanceSquared(boss) <= 1.8 * 1.8 && Math.abs(feet.getY() - boss.getY()) <= 0.45)) {
            target.setVelocity(new Vector());
            Guard guard = guards.get(caster.getUniqueId());
            if (guard != null && guard.target == target && guard.attack == null
                    && feet.distanceSquared(boss) <= bladeReach * bladeReach) {
                weapons.stop(caster, guard.rig, Attack.HOOK.clip);
                startAttack(guard, Attack.VIBROBLADE);
            }
            return true;
        }
        // Ease off before arrival so the client's momentum cannot carry the miner through Din.
        double speed = Math.min(remaining, Math.min(pull, remaining * 0.4 + 0.10));
        Vector velocity = travel.multiply(speed / remaining);
        if (!clearStep(target, feet, velocity)) {
            // Slide off the top of a ledge before pulling down toward the cave floor.
            if (velocity.getY() >= 0 || !target.isOnGround()) return true;
            velocity.setY(0);
            if (velocity.lengthSquared() < 0.0001 || !clearStep(target, feet, velocity)) return true;
        }
        target.setVelocity(velocity);
        if (tick % 2 == 0) drawHook(caster, chest(target));
        return false;
    }

    private boolean clearStep(LivingEntity target, Location feet, Vector velocity) {
        int samples = (int) Math.ceil(velocity.length() / 0.25);
        for (int i = 1; i <= samples; i++) {
            Location next = feet.clone().add(velocity.clone().multiply((double) i / samples));
            if (!allowed.test(next) || target.collidesAt(next)) return false;
        }
        return true;
    }

    private void drawHook(Mob caster, Location tip) {
        Location wrist = weapons.gauntlet(caster);
        Vector line = tip.toVector().subtract(wrist.toVector());
        int samples = Math.max(1, (int) Math.ceil(line.length() * 1.5));
        line.multiply(1.0 / samples);
        for (int i = 0; i < samples; i++)
            tip.getWorld().spawnParticle(Particle.DUST, wrist.add(line), 1, 0, 0, 0, 0, CABLE);
        tip.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, tip, 4, 0.04, 0.04, 0.04, 0.01);
    }
}
