package net.mandomc.verification;

import io.lumine.mythic.bukkit.MythicBukkit;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.admin.StaffMode;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Exercise the actual spawn command and world item transfers in a disposable DevWorld. */
public final class DevWorldPlaytestProbe extends JavaPlugin implements Listener {
    private final Map<UUID, String> guards = new HashMap<>();
    private final Map<String, Integer> shots = new HashMap<>();
    private NativeProbePlayers actors;
    private MandoPlugin mando;
    private Player player;
    private World world;
    private int checks;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25586) throw new IllegalStateException("Disposable test server required");
        Bukkit.getPluginManager().registerEvents(this, this);
        later(160, this::start);
    }
    private interface Step { void run() throws Exception; }
    private void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "DEVWORLD FAILED", error);
                Bukkit.shutdown();
            }
        }, ticks);
    }
    private void check(boolean pass, String reason) {
        if (!pass) throw new IllegalStateException(reason);
        checks++;
    }
    private void start() throws Exception {
        mando = (MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        mando.events().stop(false);
        world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        actors = new NativeProbePlayers("GuardStaff");
        Location start = new Location(world, 40.5, 80, 40.5);
        for (int cx = 1; cx <= 3; cx++) for (int cz = 1; cz <= 3; cz++)
            world.getChunkAt(cx, cz).addPluginChunkTicket(this);
        for (int x = 37; x <= 44; x++)
            for (int z = 30; z <= 43; z++) world.getBlockAt(x, 79, z).setType(Material.STONE);
        player = actors.createTracked(start);
        player.setOp(true);
        mando.ranks().apply(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().setItem(5, new ItemStack(Material.DIAMOND, 7));
        check(Bukkit.dispatchCommand(player, "staff on") && StaffMode.active(player), "staff entered");
        checkItemTransfer(GameMode.CREATIVE);
        check(Bukkit.dispatchCommand(player, "gms"), "staff switches to survival");
        checkItemTransfer(GameMode.SURVIVAL);
        for (String type : Set.of("BeskarGunslinger", "BeskarSentry")) {
            var prior = world.getEntitiesByClass(Villager.class).stream().map(Entity::getUniqueId).collect(java.util.stream.Collectors.toSet());
            check(Bukkit.dispatchCommand(player, "spawnmob " + type), "actual /spawnmob " + type);
            var mob = world.getEntitiesByClass(Villager.class).stream().filter(entity -> {
                var active = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(entity);
                return active != null && active.getMobType().equals(type) && !prior.contains(entity.getUniqueId());
            }).findFirst().orElseThrow();
            guards.put(mob.getUniqueId(), type);
            check(mob.teleport(start.clone().add(guards.size() * 2 - 3, 0, -8)), "relocates guard to clear lane");
            mob.setAI(false);
        }
        check(Bukkit.dispatchCommand(player, "staff off") && !StaffMode.active(player), "staff exited");
        check(player.getInventory().contains(Material.DIAMOND, 7) && !player.getInventory().contains(Material.COAL),
                "original inventory restored");
        check(mando.events().activeId() == null, "no active event");
        later(140, () -> {
            checkShots();
            shots.clear();
            mando.events().reload();
            later(120, this::duringEvent);
        });
    }
    private void checkItemTransfer(GameMode mode) throws Exception {
        check(StaffMode.active(player) && player.getGameMode() == mode, "active staff in " + mode);
        player.getInventory().setHeldItemSlot(0);
        var ground = world.dropItem(player.getLocation(), new ItemStack(Material.COAL, 5));
        ground.setPickupDelay(0);
        Object nativeItem = ground.getClass().getMethod("getHandle").invoke(ground);
        Object nativePlayer = player.getClass().getMethod("getHandle").invoke(player);
        nativeItem.getClass().getMethod("playerTouch", Class.forName("net.minecraft.world.entity.player.Player"))
                .invoke(nativeItem, nativePlayer);
        check(!ground.isValid() && player.getInventory().getItemInMainHand().getAmount() == 5, "staff pickup " + mode);
        check(player.dropItem(true), "staff drops stack " + mode);
        check(player.getInventory().getItemInMainHand().isEmpty(), "dropped stack leaves hand " + mode);
        var dropped = world.getNearbyEntitiesByType(Item.class, player.getLocation(), 4).stream()
                .filter(item -> item.getItemStack().isSimilar(new ItemStack(Material.COAL)) && item.getItemStack().getAmount() == 5)
                .findFirst().orElseThrow();
        dropped.remove();
    }
    private void duringEvent() {
        checkShots();
        check(mando.events().start("beskar"), "event starts with manual guards present");
        later(80, () -> {
            var mine = Bukkit.getWorld(NamespacedKey.minecraft("mandalore_review"));
            check(mine.getEntities().stream().filter(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")).count() == 11,
                    "eleven owned defenders spawned");
            mando.events().stop(false);
            check(mine.getEntities().stream().noneMatch(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")),
                    "event defenders cleared");
            for (var id : guards.keySet()) check(world.getEntity(id) != null, "manual guard survived event stop");
            shots.clear();
            later(140, () -> {
                checkShots();
                for (var id : guards.keySet()) world.getEntity(id).remove();
                actors.close();
                getLogger().info("DEVWORLD PASSED " + checks + " checks " + shots);
                Bukkit.shutdown();
            });
        });
    }
    private void checkShots() {
        check(shots.getOrDefault("Westar35", 0) > 0, "manual Gunslinger fired WESTAR in DevWorld " + shots);
        check(shots.getOrDefault("Galaar15", 0) > 0, "manual Sentry fired GALAAR in DevWorld " + shots);
    }
    @EventHandler public void shot(WeaponShootEvent event) {
        if (guards.containsKey(event.getShooter().getUniqueId())) shots.merge(event.getWeaponTitle(), 1, Integer::sum);
    }
    @EventHandler public void damage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() == player) event.setCancelled(true);
    }
}
