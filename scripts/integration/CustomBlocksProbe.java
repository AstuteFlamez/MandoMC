package net.mandomc.verification;

import java.util.List;
import java.util.concurrent.Callable;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.trophies.RancorTrophies;
import net.mandomc.gameplay.trophies.RhydoniumBarrel;
import net.mandomc.gameplay.trophies.TrophyJournal.Cell;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Runs only in a disposable Paper fixture on loopback port 25650. */
public final class CustomBlocksProbe extends JavaPlugin implements Listener {
    private NativeProbePlayers actors;
    private MandoPlugin mando;
    private RancorTrophies trophies;
    private Player miner;
    private Block floor;
    private Block site;
    private Block protectedPart;
    private int checks;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25650) throw new IllegalStateException("Expected disposable fixture port");
        Bukkit.getPluginManager().registerEvents(this, this);
        later(5, this::setup);
    }

    private void setup() throws Exception {
        mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        trophies = Bukkit.getServicesManager().load(RancorTrophies.class);
        World world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        check(world != null && trophies != null, "dev world and decoration service are available");
        floor = world.getBlockAt(47, 205, 47);
        site = floor.getRelative(BlockFace.UP);
        for (int x = -2; x <= 2; x++) {
            for (int z = -3; z <= 2; z++) floor.getRelative(x, 0, z).setType(Material.STONE);
        }
        site.setType(Material.AIR);
        site.getRelative(BlockFace.UP).setType(Material.AIR);
        actors = new NativeProbePlayers("CustomBlocks");
        miner = actors.createTracked(floor.getLocation().add(.5, .2, -2.5));
        miner.setGameMode(GameMode.SURVIVAL);
        miner.getInventory().clear();
        aim(floor.getLocation().add(.5, .99, .5));
        miner.getInventory().setItemInMainHand(mando.items().create("neuranium_block"));
        later(6, this::placeMetal);
    }

    private void placeMetal() {
        check(displays() == 0, "holding neuranium creates no colored preview");
        click(floor);
        await(this::metal, () -> {
            check(displays() == 0, "placed neuranium is a full native slab with no display overlay");
            var entry = trophies.journal().at(cell(site));
            site.setType(Material.BARRIER);
            site.getWorld().spawn(site.getLocation().add(.5, .5, .5), ItemDisplay.class, display ->
                    display.getPersistentDataContainer().set(new NamespacedKey("mandomc", "rancor_trophy_display_v1"),
                            PersistentDataType.STRING, entry.id().toString()));
            await(this::metal, () -> mineMetal(entry.id()));
        });
    }

    private boolean metal() {
        return site.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.DOUBLE;
    }

    private void mineMetal(java.util.UUID id) throws Exception {
        check(trophies.journal().at(cell(site)).id().equals(id) && displays() == 0,
                "migration preserves the journal ID and removes the old item display");
        aim(site.getLocation().add(.5, .5, .5));
        miner.getInventory().setItemInMainHand(ItemStack.of(Material.STONE_PICKAXE));
        check(!miner.breakBlock(site) && metal(), "a stone pickaxe cannot recover refined neuranium");
        miner.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_PICKAXE));
        int ticks = miningTicks(site);
        check(ticks > 1 && ticks < 250, "refined neuranium has native pickaxe mining progress");
        dig(site, "START_DESTROY_BLOCK");
        check(metal(), "starting a native dig leaves the block in place");
        later(ticks, () -> {
            dig(site, "STOP_DESTROY_BLOCK");
            await(site::isEmpty, () -> {
                var drop = requireDrop(site, "neuranium_block");
                check(drop.getPickupDelay() > 0 && drop.getOwner() == null,
                        "Paper gives the drop its normal pickup delay and no owner lock");
                check(((Damageable) miner.getInventory().getItemInMainHand().getItemMeta()).getDamage() == 1,
                        "successful recovery spends one durability");
                check(actors.drain(miner).isEmpty(), "placement and recovery produce no chat");
                await(() -> drop.getPickupDelay() == 0, () -> {
                    NativeProbePlayers.pickup(miner, drop);
                    check(count("neuranium_block") == 1 && !drop.isValid(), "native pickup collects the dropped item");
                    placeBarrel();
                });
            });
        });
    }

    private void placeBarrel() {
        var barrel = mando.items().create(RhydoniumBarrel.ITEM);
        RhydoniumBarrel.fill(barrel, 187);
        miner.getInventory().setItemInMainHand(barrel);
        aim(floor.getLocation().add(.5, .99, .5));
        click(floor);
        await(() -> site.getType() == Material.BARRIER && site.getRelative(BlockFace.UP).getType() == Material.BARRIER,
                this::tapBarrel);
    }

    private void tapBarrel() throws Exception {
        miner.getInventory().setItemInMainHand(ItemStack.empty());
        var upper = site.getRelative(BlockFace.UP);
        aim(upper.getLocation().add(.5, .35, .5));
        actors.drainPackets(miner);
        var click = click(upper);
        later(2, () -> {
            var plain = PlainTextComponentSerializer.plainText();
            var readings = actors.drainActionBars(miner).stream().map(plain::serialize).toList();
            check(readings.stream().anyMatch(text -> text.contains("187/500")),
                    "barrel gauge above the hotbar: " + readings + ", event " + click.useInteractedBlock());
            mineBarrel(upper);
        });
    }

    private void mineBarrel(Block upper) throws Exception {
        dig(upper, "START_DESTROY_BLOCK");
        check(upper.getType() == Material.BARRIER, "a tap does not recover the barrel");
        later(3, () -> {
            dig(upper, "ABORT_DESTROY_BLOCK");
            later(18, () -> {
                check(upper.getType() == Material.BARRIER && drops(upper, RhydoniumBarrel.ITEM).isEmpty(),
                        "releasing attack cancels the dig");
                testProtectedBarrel(upper);
            });
        });
    }

    @EventHandler
    public void denyBreak(BlockBreakEvent event) {
        if (event.getBlock().equals(protectedPart)) event.setCancelled(true);
    }

    private void testProtectedBarrel(Block upper) throws Exception {
        protectedPart = site;
        dig(upper, "START_DESTROY_BLOCK");
        later(24, () -> {
            check(!site.isEmpty() && !upper.isEmpty() && drops(upper, RhydoniumBarrel.ITEM).isEmpty(),
                    "protection on the other half prevents removal and drops");
            protectedPart = null;
            dig(upper, "ABORT_DESTROY_BLOCK");
            for (int slot = 1; slot < 36; slot++) miner.getInventory().setItem(slot, ItemStack.of(Material.STONE, 64));
            dig(upper, "START_DESTROY_BLOCK");
            await(() -> site.isEmpty() && upper.isEmpty(), () -> {
                var drop = requireDrop(upper, RhydoniumBarrel.ITEM);
                check(RhydoniumBarrel.units(drop.getItemStack()) == 187, "the drop retains the exact fuel");
                check(actors.drain(miner).isEmpty(), "barrel recovery produces no chat");
                await(() -> drop.getPickupDelay() == 0, () -> {
                    miner.getInventory().setItemInMainHand(ItemStack.of(Material.STONE, 64));
                    NativeProbePlayers.pickup(miner, drop);
                    check(drop.isValid() && count(RhydoniumBarrel.ITEM) == 0, "a full inventory leaves the drop in the world");
                    miner.getInventory().clear();
                    NativeProbePlayers.pickup(miner, drop);
                    check(count(RhydoniumBarrel.ITEM) == 1 && !drop.isValid(), "making space lets normal pickup collect it");
                    placePump();
                });
            });
        });
    }

    private void placePump() {
        miner.getInventory().setItemInMainHand(mando.items().create("rhydonium_pump"));
        aim(floor.getLocation().add(.5, .99, .5));
        click(floor);
        await(() -> site.getType() == Material.BARRIER, () -> {
            aim(site.getLocation().add(.5, .5, .5));
            miner.getInventory().setItemInMainHand(ItemStack.of(Material.GOLDEN_PICKAXE));
            dig(site, "START_DESTROY_BLOCK");
            later(24, () -> {
                check(site.getType() == Material.BARRIER, "a gold pickaxe has insufficient mining tier for the pump");
                dig(site, "ABORT_DESTROY_BLOCK");
                miner.getInventory().setItemInMainHand(mando.items().create("agrinium_pickaxe"));
                dig(site, "START_DESTROY_BLOCK");
                await(site::isEmpty, () -> {
                    requireDrop(site, "rhydonium_pump").remove();
                    placePipe();
                });
            });
        });
    }

    private void placePipe() {
        miner.getInventory().setItemInMainHand(mando.items().create("rhydonium_pipe"));
        aim(floor.getLocation().add(.5, .99, .5));
        click(floor);
        await(() -> site.getType() == Material.POLISHED_BLACKSTONE_WALL, () -> {
            aim(site.getLocation().add(.5, .45, .5));
            miner.getInventory().setItemInMainHand(ItemStack.empty());
            check(!miner.breakBlock(site) && site.getType() == Material.POLISHED_BLACKSTONE_WALL,
                    "breaking a pipe by hand keeps it in place");
            miner.getInventory().setItemInMainHand(ItemStack.of(Material.WOODEN_PICKAXE));
            dig(site, "START_DESTROY_BLOCK");
            later(miningTicks(site), () -> {
                dig(site, "STOP_DESTROY_BLOCK");
                await(site::isEmpty, () -> {
                    requireDrop(site, "rhydonium_pipe").remove();
                    testBlockDropsRule();
                });
            });
        });
    }

    private void testBlockDropsRule() {
        miner.getInventory().setItemInMainHand(mando.items().create("rhydonium_pipe"));
        aim(floor.getLocation().add(.5, .99, .5));
        click(floor);
        await(() -> site.getType() == Material.POLISHED_BLACKSTONE_WALL, () -> {
            site.getWorld().setGameRule(GameRules.BLOCK_DROPS, false);
            miner.getInventory().setItemInMainHand(ItemStack.of(Material.WOODEN_PICKAXE));
            miner.breakBlock(site);
            await(site::isEmpty, () -> {
                check(drops(site, "rhydonium_pipe").isEmpty() && count("rhydonium_pipe") == 0,
                        "disabled block drops suppress the recovery item");
                actors.close();
                getLogger().info("CUSTOM BLOCKS PASSED " + checks + " checks");
                Bukkit.shutdown();
            });
        });
    }

    private Item requireDrop(Block broken, String id) {
        var nearby = drops(broken, id);
        check(nearby.size() == 1 && nearby.getFirst().getItemStack().getAmount() == 1 && count(id) == 0,
                "breaking produces one " + id + " by the broken block");
        return nearby.getFirst();
    }

    private List<Item> drops(Block broken, String id) {
        return broken.getWorld().getNearbyEntitiesByType(Item.class, broken.getLocation().add(.5, .5, .5), 1.5)
                .stream().filter(item -> id.equals(mando.items().identify(item.getItemStack()))).toList();
    }

    private int miningTicks(Block block) {
        return (int) Math.ceil(1 / block.getBreakSpeed(miner)) + 2;
    }

    private void aim(Location target) {
        var direction = target.subtract(miner.getEyeLocation()).toVector();
        var angles = new Location(miner.getWorld(), 0, 0, 0).setDirection(direction);
        miner.setRotation(angles.getYaw(), angles.getPitch());
    }

    private PlayerInteractEvent click(Block block) {
        var face = miner.rayTraceBlocks(4.5).getHitBlockFace();
        var event = new PlayerInteractEvent(miner, Action.RIGHT_CLICK_BLOCK, miner.getInventory().getItemInMainHand(),
                block, face, EquipmentSlot.HAND, block.getLocation().toVector().add(new org.bukkit.util.Vector(.5, .5, .5)));
        event.setUseInteractedBlock(Event.Result.DEFAULT);
        event.setUseItemInHand(Event.Result.DEFAULT);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    private void dig(Block block, String action) throws Exception {
        var handle = miner.getClass().getMethod("getHandle").invoke(miner);
        var gameMode = handle.getClass().getField("gameMode").get(handle);
        var pos = Class.forName("net.minecraft.core.BlockPos");
        var direction = Class.forName("net.minecraft.core.Direction");
        var input = Class.forName("net.minecraft.network.protocol.game.ServerboundPlayerActionPacket$Action");
        gameMode.getClass().getMethod("handleBlockBreakAction", pos, input, direction, int.class, int.class)
                .invoke(gameMode, pos.getConstructor(int.class, int.class, int.class).newInstance(block.getX(), block.getY(),
                        block.getZ()), input.getField(action).get(null), direction.getField("NORTH").get(null),
                        block.getWorld().getMaxHeight(), 0);
    }

    private Cell cell(Block block) {
        return new Cell(block.getWorld().getKey().toString(), block.getX(), block.getY(), block.getZ());
    }

    private long displays() {
        return site.getWorld().getNearbyEntities(site.getLocation().add(.5, .5, .5), 1, 2, 1).stream()
                .filter(ItemDisplay.class::isInstance).count();
    }

    private long count(String id) {
        return java.util.Arrays.stream(miner.getInventory().getStorageContents())
                .filter(item -> id.equals(mando.items().identify(item))).mapToInt(ItemStack::getAmount).sum();
    }

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }

    private interface Step { void run() throws Exception; }

    private void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "CUSTOM BLOCKS FAILED after " + checks + " checks", error);
                Bukkit.shutdown();
            }
        }, ticks);
    }

    private void await(Callable<Boolean> condition, Step next) { await(condition, next, 100); }

    private void await(Callable<Boolean> condition, Step next, int remaining) {
        later(2, () -> {
            if (condition.call()) next.run();
            else if (remaining > 0) await(condition, next, remaining - 1);
            else throw new AssertionError("Timed out after " + checks + " checks");
        });
    }
}
