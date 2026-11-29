package net.mandomc.verification;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.trophies.RancorTrophies;
import net.mandomc.gameplay.trophies.TrophyJournal;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Exercises player input, durable placement, and combat only in the isolated loopback rehearsal. */
public final class EWebProbe extends JavaPlugin {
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
    private Location basePose;
    private Husk target;
    private int checks;

    @FunctionalInterface private interface Step { void run() throws Exception; }

    @Override public void onEnable() {
        if (Bukkit.getPort() == 25728 && "127.0.0.1".equals(Bukkit.getIp())) later(80, this::begin);
    }

    private void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); }
            catch (Throwable failure) {
                getLogger().log(java.util.logging.Level.SEVERE, "EWEB PROBE FAILED", failure);
                Bukkit.getPluginManager().disablePlugin(this);
            }
        }, ticks);
    }

    private void check(boolean condition, String fact) {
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
        gunner.setRotation(0, 0);
        target = world.spawn(anchor.getLocation().add(0,.05,7), Husk.class, mob -> {
            mob.setAI(false); mob.setGravity(false); mob.setSilent(true); mob.setRemoveWhenFarAway(false);
        });
        target.getAttribute(Attribute.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        aimAt(gunner, target.getBoundingBox().getCenter().toLocation(world));
        fire(0);
    }

    private static boolean oriented(ItemDisplay display, float yaw, float pitch) {
        double difference = Math.IEEEremainder(display.getYaw() - yaw, 360);
        return Math.abs(difference) < .1 && Math.abs(display.getPitch() - pitch) < .1;
    }

    private void fire(int mode) {
        double health = target.getHealth();
        if (mode == 2) {
            var attack = new PrePlayerAttackEntityEvent(gunner, target, true);
            Bukkit.getPluginManager().callEvent(attack);
            check(attack.isCancelled(), "entity attack consumed");
        } else {
            boolean block = mode == 1;
            var attack = new PlayerInteractEvent(gunner, block ? Action.LEFT_CLICK_BLOCK : Action.LEFT_CLICK_AIR, null,
                    block ? anchor : null, block ? BlockFace.NORTH : BlockFace.SELF, EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(attack);
            check(attack.useItemInHand() == org.bukkit.event.Event.Result.DENY, "attack interaction consumed " + mode);
        }
        check(target.getHealth() < health, "mounted firing input damaged enemy " + mode);
        double after = target.getHealth();
        Bukkit.getPluginManager().callEvent(new PrePlayerAttackEntityEvent(gunner, target, true));
        check(after == target.getHealth(), "duplicate input cannot fire twice " + mode);
        if (mode < 2) later(24, () -> fire(mode + 1));
        else later(24, this::release);
    }

    private void release() throws Exception {
        target.remove();
        target = null;
        checks += EWebCombatChecks.run(mando, gunner, floor.getLocation().add(12.5,3.5,12.5));
        Bukkit.getPluginManager().callEvent(new PlayerToggleSneakEvent(gunner, true));
        aimAt(observer, anchor.getLocation().add(.5,.65,.5));
        useBlock(observer, anchor);
        observer.setRotation(44f, -12f);
        later(4, () -> {
            check(oriented(head, 44f, -12f), "second player controls cannon after release");
            observer.teleport(observer.getLocation().add(6, 0, 0));
            gunner.setRotation(-100, 0);
            aimAt(gunner, anchor.getLocation().add(.5,.65,.5));
            Block aimed = gunner.rayTraceBlocks(4.5).getHitBlock();
            check(aimed.getType() == Material.BARRIER, "aimed at a selectable foot");
            Bukkit.getPluginManager().callEvent(new BlockDamageEvent(gunner, aimed, gunner.getInventory().getItemInMainHand(), false));
            later(40, this::recovered);
        });
    }

    private void recovered() {
        check(entry() == null && floors.stream().allMatch(b -> b.getRelative(BlockFace.UP).isEmpty()), "mining released all four carriers and footprint");
        check(!base.isValid() && !head.isValid(), "packing removed both displays");
        int quantity = Arrays.stream(gunner.getInventory().getContents()).filter(i -> i != null && i.isSimilar(kit)).mapToInt(ItemStack::getAmount).sum();
        check(quantity == 1, "exactly one kit returned");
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
