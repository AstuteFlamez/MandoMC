package net.mandomc.verification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.clans.LandRestoration;
import net.mandomc.gameplay.trophies.EWebIntegrity;
import net.mandomc.integrations.mobs.MythicMobAccess;
import net.mandomc.gameplay.trophies.RancorTrophies;
import net.mandomc.gameplay.trophies.TrophyJournal;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Exercises player input, durable placement, and combat only in the isolated loopback rehearsal. */
public final class EWebProbe extends JavaPlugin implements Listener {
    private final List<Block> floors = new ArrayList<>();
    private final List<Chunk> tickets = new ArrayList<>();
    private NativeProbePlayers actors;
    private Player gunner, observer;
    private MandoPlugin mando;
    private RancorTrophies placements;
    private World world;
    private Block floor, anchor;
    private ItemStack kit;
    private ItemDisplay base, head;
    private Location basePose, observerStation;
    private Mob target;
    private static final String BOLT = "mandomc:projectiles/e_web_bolt";
    private int checks;
    private EWebIntegrity integrity;
    private double packedHealth;
    private int lightSmoke;
    private boolean testingDestruction;
    private int generatorHits, generatorExplosions;
    private final List<Block> crater = new ArrayList<>();

    @FunctionalInterface interface Step { void run() throws Exception; }

    @Override public void onEnable() {
        if (Bukkit.getPort() == 25728 && "127.0.0.1".equals(Bukkit.getIp())) {
            Bukkit.getPluginManager().registerEvents(this, this);
            later(80, this::begin);
        }
    }

    void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); }
            catch (Throwable failure) {
                cleanFailedRun(failure, 0);
            }
        }, ticks);
    }

    private void cleanFailedRun(Throwable failure, int attempts) {
        var placed = gunner == null || placements == null ? null : entry();
        if (placed == null || !placed.owner().equals(gunner.getUniqueId()) || attempts >= 40) {
            if (placed != null && placed.owner().equals(gunner.getUniqueId())) {
                getLogger().warning("Timed out recovering the rehearsal emplacement at " + anchor.getLocation());
            }
            getLogger().log(java.util.logging.Level.SEVERE, "EWEB PROBE FAILED", failure);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        if (attempts == 0) {
            for (var player : List.of(gunner, observer)) {
                Bukkit.getPluginManager().callEvent(new PlayerToggleSneakEvent(player, true));
            }
        }
        if (placed.phase() == TrophyJournal.Phase.PLACED) placements.breakTrophy(gunner, placed);
        Bukkit.getScheduler().runTaskLater(this, () -> cleanFailedRun(failure, attempts + 1), 2);
    }

    void check(boolean condition, String fact) {
        if (!condition) throw new AssertionError(fact);
        checks++;
    }

    private void begin() throws Exception {
        mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        placements = Bukkit.getServicesManager().load(RancorTrophies.class);
        world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        if (world == null) world = Bukkit.getWorlds().getFirst();
        floor = world.getBlockAt(48, world.getMaxHeight() - 20, 48);
        anchor = floor.getRelative(BlockFace.UP);
        for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) {
            var chunk = world.getChunkAt(x,z);
            chunk.addPluginChunkTicket(this);
            tickets.add(chunk);
        }
        check(placements != null && entry() == null && mando.territories().edits(anchor.getLocation()), "empty wilderness anchor");
        for (int x = -1; x <= 0; x++) for (int z = -1; z <= 0; z++) {
            var block = floor.getRelative(x, 0, z);
            check(block.isEmpty() && block.getRelative(0,1,0).isEmpty() && block.getRelative(0,2,0).isEmpty(), "clear fixture floor");
            block.setType(Material.STONE, false);
            floors.add(block);
        }
        var land = Bukkit.getServicesManager().load(ClanService.class).land();
        var terrain = floors.stream().map(LandRestoration::chunk).collect(java.util.stream.Collectors.toSet());
        land.preparedScope(terrain);
        for (var chunk : terrain) land.capture(world, chunk.x(), chunk.z());
        actors = new NativeProbePlayers("EWebTest");
        gunner = actors.createTracked(floor.getLocation().add(.5, 1, -2.5));
        observer = actors.createTracked(floor.getLocation().add(2.8, 1, .5));
        for (var player : List.of(gunner, observer)) {
            player.setGameMode(GameMode.SURVIVAL);
            player.setViewDistance(2);
            player.setSendViewDistance(2);
            player.getInventory().clear();
        }
        var recipe = (ShapedRecipe) Bukkit.getRecipe(new NamespacedKey("mandomc", "craft_e_web_cannon"));
        check(recipe != null, "shaped crafting recipe registered");
        var grid = new ItemStack[9];
        var shape = recipe.getShape();
        for (int y = 0; y < shape.length; y++) for (int x = 0; x < shape[y].length(); x++) {
            var choice = recipe.getChoiceMap().get(shape[y].charAt(x));
            if (choice != null) grid[3*y+x] = choice.getItemStack();
        }
        var matched = Bukkit.getCraftingRecipe(grid, world);
        check(matched != null && "e_web_cannon".equals(mando.items().identify(matched.getResult())), "native grid crafts the E-Web");
        kit = matched.getResult();
        check(kit.getAmount() == 1, "one emplacement per craft");
        boolean substituted = false;
        for (int i = 0; i < grid.length; i++) {
            if (mando.items().identify(grid[i]) == null) continue;
            grid[i] = ItemStack.of(grid[i].getType());
            substituted = true;
            break;
        }
        check(substituted && Bukkit.getCraftingRecipe(grid, world) == null, "untagged ingredient rejected");
        gunner.getInventory().setItemInMainHand(kit.clone());
        aimAt(gunner, floor.getLocation().add(.5,.99,.5));
        checks += EWebTerritoryChecks.run(this, mando, placements, actors, gunner, floor);
        later(12, this::blue);
    }

    private TrophyJournal.Entry entry() {
        return placements.journal().at(new TrophyJournal.Cell(world.getKey().toString(), anchor.getX(),anchor.getY(),anchor.getZ()));
    }

    private void aimAt(Player p, Location where) {
        var at = p.getEyeLocation().setDirection(where.toVector().subtract(p.getEyeLocation().toVector()));
        p.setRotation(at.getYaw(), at.getPitch());
    }

    private ItemDisplay only(String model) {
        var selected = world.getNearbyEntities(anchor.getLocation().add(.5,.5,.5), 2, 2, 2).stream()
                .filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast)
                .filter(d -> ("mandomc:" + model).equals(String.valueOf(d.getItemStack().getItemMeta().getItemModel()))).toList();
        check(selected.size() == 1, "expected one " + model + " display, found " + selected.size());
        return selected.getFirst();
    }

    private void blue() throws Exception {
        var ghost = only("placement/blue/cannon/e_web");
        check(gunner.canSee(ghost) && !observer.canSee(ghost) && !ghost.isPersistent(), "blue hologram private to installer");
        check(entry() == null && anchor.isEmpty(), "preview leaves the world unoccupied");
        floors.getFirst().setType(Material.AIR, false);
        later(4, () -> {
            only("placement/red/cannon/e_web");
            useBlock(gunner, floor);
            check(entry() == null && gunner.getInventory().getItemInMainHand().equals(kit), "missing outer floor keeps the cannon");
            floors.getFirst().setType(Material.STONE, false);
            later(5, () -> { only("placement/blue/cannon/e_web"); useBlock(gunner, floor); later(32, this::placed); });
        });
    }

    private void placed() throws Exception {
        var e = entry();
        check(e != null && e.phase() == TrophyJournal.Phase.PLACED && e.cells().size() == 8, "journal owns 2×2×2 clearance");
        for (var c : e.cells()) {
            var block = world.getBlockAt(c.x(), c.y(), c.z());
            check(c.y() == anchor.getY() ? block.getType() == Material.BARRIER : block.isEmpty(), "only the four base blocks have collision");
        }
        check(gunner.getInventory().getItemInMainHand().isEmpty(), "one kit consumed");
        base = only("cannon/e_web_base");
        head = only("cannon/e_web_head");
        basePose = base.getLocation();
        check(observer.canSee(base) && observer.canSee(head) && base.isPersistent() && head.isPersistent(), "two public persistent displays");
        check(head.getLocation().toVector().distanceSquared(anchor.getLocation().add(0,.612,0).toVector()) < 1e-8, "head pivots on swivel");
        var oldId = head.getUniqueId();
        head.remove();
        later(24, () -> {
            head = only("cannon/e_web_head");
            check(!oldId.equals(head.getUniqueId()) && base.equals(only("cannon/e_web_base")), "repair replaces only missing head");
            aimAt(gunner, anchor.getLocation().add(.5,.65,.5));
            aimAt(observer, anchor.getLocation().add(.5,.65,.5));
            useBlock(gunner, anchor);
            useBlock(observer, anchor);
            gunner.setRotation(-67f, -21f);
            observer.setRotation(127f, 10f);
            later(24, this::operate);
        });
    }

    private void operate() throws Exception {
        check(base.getLocation().equals(basePose), "tripod orientation stays fixed");
        check(oriented(head, -67, -21), "head follows first operator across repair tick; second cannot take over");
        placements.breakTrophy(observer, entry());
        check(entry() != null, "occupied cannon cannot be packed");
        observerStation = observer.getLocation();
        check(observer.teleport(observerStation.clone().add(9, 0, 0)), "observer moves clear of the live-fire targets");
        gunner.setRotation(0, 0);
        var connection = connection(gunner);
        var loaded = connection.getClass().getDeclaredMethod("markClientLoaded");
        loaded.setAccessible(true);
        loaded.invoke(connection);
        // The roaming brown Jawa uses ModelEngine's native pig hitbox and has no attack target.
        target = (Mob) new MythicMobAccess().spawn("JawaBrown", anchor.getLocation().add(.25, 0, 22), 1);
        prepareTarget();
        later(2, this::rangedPunch);
    }

    private static boolean oriented(ItemDisplay display, float yaw, float pitch) {
        double difference = Math.IEEEremainder(display.getYaw() - yaw, 360);
        return Math.abs(difference) < .1 && Math.abs(display.getPitch() - pitch) < .1;
    }

    private void prepareTarget() {
        target.setAI(false);
        target.setGravity(false);
        target.setTarget(null);
        target.getAttribute(Attribute.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
    }

    private static Object connection(Player player) throws Exception {
        var handle = player.getClass().getMethod("getHandle").invoke(player);
        return handle.getClass().getField("connection").get(handle);
    }

    private void punch() throws Exception { punch(gunner); }

    static void punch(Player player) throws Exception {
        var packet = Class.forName("net.minecraft.network.protocol.game.ServerboundPunchPacket");
        var listener = connection(player);
        listener.getClass().getMethod("handlePunch", packet).invoke(listener, packet.getField("INSTANCE").get(null));
    }

    List<ItemDisplay> bolts() {
        return world.getNearbyEntities(anchor.getLocation(), 32, 16, 32).stream()
                .filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast)
                .filter(d -> BOLT.equals(String.valueOf(d.getItemStack().getItemMeta().getItemModel()))).toList();
    }

    private void rangedPunch() throws Exception {
        check(target instanceof Pig && target.getTarget() == null, "untargeted native brown Jawa hitbox");
        aimAt(gunner, target.getBoundingBox().getCenter().toLocation(world));
        punch();
        var active = bolts();
        check(active.size() == 1 && !active.getFirst().isPersistent(), "one visible red bolt for the native punch packet");
        var laser = active.getFirst();
        var start = laser.getLocation();
        check(target.getHealth() == 100, "distant mob remains unharmed at the instant of firing");
        punch();
        check(bolts().size() == 1, "paired click and swing and repeated punch use one recharge");
        later(2, () -> {
            check(laser.isValid() && laser.getLocation().distance(start) > 5, "red bolt travels independently of the gunner");
            check(target.getHealth() == 100, "shot still in flight at two ticks");
            later(5, () -> {
                check(!laser.isValid() && target.getHealth() > 0 && target.getHealth() < 100, "bolt hits a surviving brown Jawa beyond melee range");
                check(gunner.equals(target.getTarget()), "brown Jawa recognizes the gunner as its attacker");
                target.remove();
                later(18, this::barrierPunch);
            });
        });
    }

    private void barrierPunch() throws Exception {
        target = world.spawn(anchor.getLocation().add(.1, -.85, 6), Pig.class);
        prepareTarget();
        aimAt(gunner, target.getBoundingBox().getCenter().toLocation(world));
        var hit = gunner.rayTraceBlocks(4.5);
        check(hit != null && hit.getHitBlock().getType() == Material.BARRIER, "crosshair intersects the gun's pad");
        // Survival's handlePunch skips LEFT_CLICK_AIR when the ray sees one of the gun's barriers.
        punch();
        check(bolts().size() == 1, "arm swing fires even over the emplacement's hitbox");
        later(4, () -> {
            check(target.getHealth() < 100, "laser crossed its own pad and hit a passive mob");
            target.remove();
            later(18, this::closeAttack);
        });
    }

    private void closeAttack() throws Exception {
        target = world.spawn(anchor.getLocation().add(1.75, .05, -1.05), Husk.class);
        prepareTarget();
        aimAt(gunner, target.getBoundingBox().getCenter().toLocation(world));
        var sight = world.rayTraceEntities(gunner.getEyeLocation(), gunner.getEyeLocation().getDirection(),
                3, entity -> entity.equals(target));
        check(sight != null && sight.getHitPosition().subtract(head.getLocation().toVector())
                .dot(gunner.getEyeLocation().getDirection()) < 0, "close hostile is on the operator side of the hinge");
        var packet = Class.forName("net.minecraft.network.protocol.game.ServerboundAttackPacket");
        var listener = connection(gunner);
        listener.getClass().getMethod("handleAttack", packet)
                .invoke(listener, packet.getConstructor(int.class).newInstance(target.getEntityId()));
        check(bolts().size() == 1 && target.getHealth() == 100, "close entity attack launches the gun and consumes bare-hand melee");
        punch();
        check(bolts().size() == 1, "the follow-up punch does not duplicate the close shot");
        later(5, () -> {
            check(target.getHealth() < 100, "close hostile takes the red bolt's hit");
            release();
        });
    }

    private void release() throws Exception {
        target.remove();
        target = null;
        checks += EWebCombatChecks.run(mando, gunner, floor.getLocation().add(12.5,3.5,12.5));
        gunner.setRotation(-67f, -21f);
        later(80, () -> EWebHeatChecks.run(this, gunner, observer, this::handoff, this::afterHeat));
    }

    private void handoff() throws Exception {
        Bukkit.getPluginManager().callEvent(new PlayerToggleSneakEvent(gunner, true));
        check(observer.teleport(observerStation), "observer returns after live fire");
        aimAt(observer, anchor.getLocation().add(.5,.65,.5));
        useBlock(observer, anchor);
        observer.setRotation(44f, -12f);
        var listener = connection(observer);
        var loaded = listener.getClass().getDeclaredMethod("markClientLoaded");
        loaded.setAccessible(true);
        loaded.invoke(listener);
    }

    private void afterHeat() {
        later(4, () -> {
            check(oriented(head, 44f, -12f), "second player controls cannon after release");
            check(observer.teleport(observer.getLocation().add(6, 0, 0)), "observer teleports away to release the cannon");
            integrity = Bukkit.getServicesManager().load(EWebIntegrity.class);
            check(integrity != null && integrity.health(entry()) == 100, "fresh cannon has full health");
            observer.addAttachment(this, "weaponmechanics.use.*", true);
            var rifle = mando.items().create("e11");
            var vendor = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
            var tag = vendor.getClass().getClassLoader().loadClass("me.deecaad.weaponmechanics.utils.CustomTag");
            tag.getMethod("setInteger", ItemStack.class, int.class).invoke(tag.getField("AMMO_LEFT").get(null), rifle, 12);
            observer.getInventory().setItemInMainHand(rifle);
            later(24, () -> { fireHandheld(); later(12, this::packDamaged); });
        });
    }

    private void fireHandheld() throws Exception {
        aimAt(observer, anchor.getLocation().add(.5, .5, .5));
        var vendor = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        var loader = vendor.getClass().getClassLoader();
        var wrapperType = loader.loadClass("me.deecaad.weaponmechanics.wrappers.EntityWrapper");
        var triggerType = loader.loadClass("me.deecaad.weaponmechanics.weapon.trigger.TriggerType");
        var wrapper = vendor.getClass().getMethod("getPlayerWrapper", Player.class).invoke(vendor, observer);
        var weapons = vendor.getClass().getMethod("getWeaponHandler").invoke(vendor);
        var shoot = weapons.getClass().getMethod("getShootHandler").invoke(weapons);
        var accepted = shoot.getClass().getMethod("shootWithoutTrigger", wrapperType, String.class,
                ItemStack.class, EquipmentSlot.class, triggerType, boolean.class).invoke(shoot, wrapper, "E11",
                observer.getInventory().getItemInMainHand(), EquipmentSlot.HAND, triggerType.getField("LEFT_CLICK").get(null), false);
        check(Boolean.TRUE.equals(accepted), "held E-11 accepts a real trigger pull against the cannon");
    }

    private void packDamaged() {
        packedHealth = integrity.health(entry());
        check(packedHealth > 0 && packedHealth < 100, "flying E-11 projectile damages the emplacement");
        aimAt(gunner, anchor.getLocation().add(.5,.65,.5));
        Block aimed = gunner.rayTraceBlocks(4.5).getHitBlock();
        check(aimed.getType() == Material.BARRIER, "aimed at a selectable foot");
        Bukkit.getPluginManager().callEvent(new BlockDamageEvent(gunner, aimed, gunner.getInventory().getItemInMainHand(), false));
        later(40, this::recovered);
    }

    private void recovered() throws Exception {
        check(entry() == null && floors.stream().allMatch(b -> b.getRelative(BlockFace.UP).isEmpty()), "mining released all four carriers and footprint");
        check(!base.isValid() && !head.isValid(), "packing removed both displays");
        var drops = world.getNearbyEntitiesByType(Item.class, anchor.getLocation(), 4).stream()
                .filter(item -> isCannon(item.getItemStack())).toList();
        check(cannonCount() == 0 && drops.size() == 1 && drops.getFirst().getItemStack().getAmount() == 1,
                "exactly one damaged kit drops by the emplacement");
        NativeProbePlayers.pickup(gunner, drops.getFirst());
        check(cannonCount() == 1, "normal pickup collects the damaged kit");
        int slot = java.util.stream.IntStream.range(0, 9).filter(i -> isCannon(gunner.getInventory().getItem(i))).findFirst().orElseThrow();
        gunner.getInventory().setHeldItemSlot(slot);
        aimAt(gunner, floor.getLocation().add(.5, .99, .5));
        later(8, () -> { useBlock(gunner, floor); later(30, this::wear); });
    }

    private boolean isCannon(ItemStack stack) {
        return stack != null && "e_web_cannon".equals(mando.items().identify(stack));
    }

    private int cannonCount() {
        return Arrays.stream(gunner.getInventory().getContents()).filter(this::isCannon).mapToInt(ItemStack::getAmount).sum();
    }

    private void wear() throws Exception {
        check(entry() != null && integrity.health(entry()) == packedHealth, "packing and replacing preserves damage");
        base = only("cannon/e_web_base");
        head = only("cannon/e_web_head");
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        var state = clans.state();
        var owned = state.create("Hull" + java.util.UUID.randomUUID().toString().substring(0, 6), gunner.getUniqueId(), 1);
        try {
            state.claim(owned, LandRestoration.chunk(anchor), 4, clans::wilderness);
            check(!integrity.hit(anchor, observer, 55) && integrity.health(entry()) == packedHealth,
                    "outsider cannot damage an emplacement protected by the owner's claim");
            check(integrity.hit(anchor, gunner, 1) && integrity.health(entry()) == packedHealth - 1,
                    "placer can damage their own cannon inside their clan's territory");
        } finally { state.remove(owned); }
        check(integrity.hit(anchor, observer, integrity.health(entry()) - 56), "damage reached 56 hull");
        check(visibleHull("56/100"), "nearby players see remaining hull on the emplacement");
        actors.drainPackets(observer);
        later(45, () -> {
            lightSmoke = smoke();
            check(lightSmoke > 0, "damaged cannon emits smoke to a nearby player");
            check(integrity.hit(anchor, observer, 48), "damage reached critical hull");
            check(visibleHull("8/100"), "critical health bar updates on the same head");
            later(45, () -> {
                check(smoke() > lightSmoke, "critical damage emits more smoke over the same interval");
                explode();
            });
        });
    }

    private boolean visibleHull(String hp) {
        var label = head.customName();
        return head.isCustomNameVisible() && label != null
                && net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(label).contains(hp);
    }

    private int smoke() throws Exception {
        var parameter = Class.forName("net.minecraft.core.particles.ParticleOptions");
        var particleType = Class.forName("net.minecraft.core.particles.ParticleType");
        var convert = Class.forName("org.bukkit.craftbukkit.CraftParticle").getMethod("minecraftToBukkit", particleType);
        int count = 0;
        for (var packet : actors.drainPackets(observer)) {
            var type = packet.getClass();
            if (!type.getSimpleName().equals("ClientboundLevelParticlesPacket")) continue;
            var where = new Location(world, (double)type.getMethod("x").invoke(packet),
                    (double)type.getMethod("y").invoke(packet), (double)type.getMethod("z").invoke(packet));
            if (where.distanceSquared(anchor.getLocation()) > 9) continue;
            var particle = parameter.getMethod("getType").invoke(type.getMethod("particle").invoke(packet));
            if (((Particle)convert.invoke(null, particle)).name().contains("SMOKE")) count += (int)type.getMethod("count").invoke(packet);
        }
        return count;
    }

    private void explode() {
        target = world.spawn(anchor.getLocation().add(2.3, 0, -1.8), Pig.class);
        prepareTarget();
        testingDestruction = true;
        check(integrity.hit(anchor, observer, 30), "lethal hit accepted");
        check(!integrity.hit(anchor, observer, 30), "another hit during destruction cannot detonate the cannon twice");
        later(12, () -> {
            check(target.getHealth() < 100 && generatorHits == 1, "one blast hits the exposed mob and credits the attacker");
            check(generatorExplosions == 1, "exactly one terrain blast");
            check(entry() == null && !base.isValid() && !head.isValid(), "destroyed cannon is gone from the journal and world");
            check(cannonCount() == 0 && noCannonDrop(), "lethal damage never yields a packed cannon");
            for (var block : floors) if (block.isEmpty() && mando.explosions().reserved(block)) crater.add(block);
            check(!crater.isEmpty(), "blast creates a journaled wilderness crater");
            awaitTerrain(0);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void generatorDamage(EntityDamageByEntityEvent event) {
        if (testingDestruction && event.getEntity().equals(target) && observer.equals(event.getDamageSource().getCausingEntity())) {
            generatorHits++;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void generatorExplosion(EntityExplodeEvent event) {
        if (testingDestruction && event.getLocation().getWorld() == world && event.getLocation().distanceSquared(anchor.getLocation()) < 4) {
            generatorExplosions++;
        }
    }

    private boolean noCannonDrop() {
        return world.getNearbyEntities(anchor.getLocation(), 8, 8, 8).stream()
                .noneMatch(e -> e instanceof Item item && isCannon(item.getItemStack()));
    }

    private void awaitTerrain(int seconds) {
        if (crater.stream().anyMatch(b -> b.getType() != Material.STONE || mando.explosions().reserved(b))) {
            if (seconds > mando.explosions().settings().restoreSeconds() + 20) throw new AssertionError("crater did not regrow");
            later(20, () -> awaitTerrain(seconds + 1));
            return;
        }
        check(entry() == null && floors.stream().allMatch(b -> b.getRelative(BlockFace.UP).isEmpty()), "only terrain grows back");
        check(cannonCount() == 0 && noCannonDrop(), "restoration does not refund the cannon");
        getLogger().info("EWEB PROBE PASSED " + checks + " checks");
        Bukkit.getPluginManager().disablePlugin(this);
    }

    // Drive Paper's useItemOn path with the actual ray hit. This also exercises empty-hand event result flags.
    private void useBlock(Player player, Block expected) throws Exception {
        var hit = player.rayTraceBlocks(4.5);
        check(hit != null && (expected.equals(hit.getHitBlock()) || expected == anchor && hit.getHitBlock().getType() == Material.BARRIER
                && floors.contains(hit.getHitBlock().getRelative(BlockFace.DOWN))), "crosshair expected " + expected + ", got " + (hit == null ? null : hit.getHitBlock()));
        var clicked = hit.getHitBlock();
        var handle = player.getClass().getMethod("getHandle").invoke(player);
        var mode = handle.getClass().getField("gameMode").get(handle);
        var pos = Class.forName("net.minecraft.core.BlockPos").getConstructor(int.class,int.class,int.class)
                .newInstance(clicked.getX(), clicked.getY(), clicked.getZ());
        var handType = Class.forName("net.minecraft.world.InteractionHand");
        var hand = handType.getField("MAIN_HAND").get(null);
        var dir = Class.forName("net.minecraft.core.Direction").getField(hit.getHitBlockFace().name()).get(null);
        var v = hit.getHitPosition();
        var vec = Class.forName("net.minecraft.world.phys.Vec3").getConstructor(double.class,double.class,double.class)
                .newInstance(v.getX(),v.getY(),v.getZ());
        var nativeHit = Class.forName("net.minecraft.world.phys.BlockHitResult")
                .getConstructor(vec.getClass(),dir.getClass(),pos.getClass(),boolean.class).newInstance(vec,dir,pos,false);
        var level = world.getClass().getMethod("getHandle").invoke(world);
        var stack = handle.getClass().getMethod("getItemInHand",handType).invoke(handle,hand);
        Arrays.stream(mode.getClass().getMethods()).filter(m -> m.getName().equals("useItemOn") && m.getParameterCount() == 5)
                .findFirst().orElseThrow().invoke(mode, handle, level, stack, hand, nativeHit);
    }

    @Override public void onDisable() {
        if (target != null) target.remove();
        if (actors != null) actors.close();
        for (var block : floors) if (block.getType() == Material.STONE) block.setType(Material.AIR, false);
        for (var chunk : tickets) chunk.removePluginChunkTicket(this);
    }
}
