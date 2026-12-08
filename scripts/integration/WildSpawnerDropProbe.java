package net.mandomc.verification;

import java.util.*;
import java.util.function.Supplier;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.mobs.EncounterPlan;
import net.mandomc.gameplay.mobs.SandySpawns;
import net.mandomc.gameplay.spawners.MobSpawners;
import net.mandomc.integrations.mobs.MythicMobAccess;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Run on a disposable Tatooine fixture with mobs/spawners.yml wild-drop-chance set to 1.0. */
public final class WildSpawnerDropProbe extends JavaPlugin implements Listener {
    private static final NamespacedKey ENCOUNTER = new NamespacedKey("mandomc", "sandy_encounter_v1");
    private record Trial(String name, Supplier<LivingEntity> create, String expected, boolean remove) {}
    private final Queue<Trial> trials = new ArrayDeque<>();
    private final List<Item> observed = new ArrayList<>();
    private MandoPlugin mando;
    private MythicMobAccess mythic;
    private NativeProbePlayers actors;
    private Player player;
    private Location at;
    private int checks;
    private boolean collecting;

    @Override public void onEnable() {
        if (!"127.0.0.1".equals(Bukkit.getIp()) || Bukkit.getPort() != 25672) {
            throw new IllegalStateException("Requires the disposable loopback fixture on port 25672");
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        later(80, this::start);
    }

    private void start() throws Exception {
        mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        mythic = new MythicMobAccess();
        var wild = mando.mobs();
        World world = Bukkit.getWorld(NamespacedKey.fromString(wild.settings().world()));
        at = new Location(world, 800.5, 281, 1200.5);
        // Prepare loaded empty terrain for the real wilderness scheduler and the placed cage.
        for (int x = 720; x <= 880; x += 16) for (int z = 1120; z <= 1280; z += 16)
            world.getChunkAt(x >> 4, z >> 4).addPluginChunkTicket(this);
        for (int x = 720; x <= 880; x++) for (int z = 1120; z <= 1280; z++) {
            world.getBlockAt(x, 280, z).setType(Material.SANDSTONE, false);
            if (x % 4 == 0 && z % 4 == 0)
                world.setBiome(x, 281, z, Registry.BIOME.get(NamespacedKey.minecraft("desert")));
        }
        check(wild.biome(at) && mando.territories().edits(at), "eligible wilderness arena");
        actors = new NativeProbePlayers("Drops");
        player = actors.create(at.clone().add(7, 0, 0));
        player.setGameMode(GameMode.SURVIVAL);
        player.setInvulnerable(true);
        var online = List.of(player);
        var next = SandySpawns.class.getDeclaredField("nextJawaCheck");
        next.setAccessible(true);
        next.setInt(wild, Bukkit.getCurrentTick());
        var scheduler = SandySpawns.class.getDeclaredMethod("tryJawaEncounter", List.class, List.class, List.class, int.class);
        scheduler.setAccessible(true);
        List<LivingEntity> scheduled = new ArrayList<>();
        scheduler.invoke(wild, online, scheduled, online, 0);
        check(!scheduled.isEmpty() && scheduled.stream().allMatch(mando.jawas()::brown), "roaming Jawa group spawned");
        trials.add(new Trial("scheduled brown Jawa", scheduled::getFirst, "jawa_spawner", false));
        for (var row : MobSpawners.TYPES.entrySet()) {
            String id = row.getKey(), type = row.getValue();
            if (!type.equals("JawaBrown"))
                trials.add(new Trial("wilderness " + type, () -> wild(type), id, false));
            trials.add(new Trial("placed " + id, () -> placed(type, id), null, false));
            trials.add(new Trial("direct Mythic summon " + type, () -> mythic.spawn(type, at, 1), null, false));
        }
        trials.add(new Trial("staff or legacy brown Jawa group", () -> mando.jawas().spawnGroup(List.of(at)).getFirst(), null, false));
        trials.add(new Trial("Tusken wilderness patrol", () -> wild("TuskenRaiderMelee"), null, false));
        trials.add(new Trial("tamed wild Bantha", () -> {
            var entity = wild("Bantha");
            ((Tameable)entity).setTamed(true);
            return entity;
        }, null, false));
        trials.add(new Trial("wild Massiff with juvenile host", () -> {
            var entity = wild("Massiff");
            ((Ageable)entity).setBaby();
            return entity;
        }, "massiff_spawner", false));
        trials.add(new Trial("juvenile wild Dewback", () -> {
            var entity = wild("Dewback");
            ((Ageable)entity).setBaby();
            return entity;
        }, null, false));
        trials.add(new Trial("wilderness cleanup", () -> wild("Massiff"), null, true));
        runNext();
    }

    private LivingEntity wild(String type) {
        var plan = new EncounterPlan(List.of(new EncounterPlan.Member(type, 1)), 1);
        return mando.mobs().spawn(plan, List.of(at)).getFirst();
    }

    private LivingEntity placed(String type, String id) {
        try {
            var world = at.getWorld();
            Block cage = at.getBlock();
            cage.setType(Material.AIR, false);
            var previous = cage.getState();
            cage.setType(Material.SPAWNER, false);
            var placement = new BlockPlaceEvent(cage, previous, cage.getRelative(0, -1, 0),
                    mando.items().create(id), player, true, EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(placement);
            var state = (CreatureSpawner)cage.getState();
            check(!placement.isCancelled() && id.equals(state.getPersistentDataContainer().get(MobSpawners.TYPE,
                    PersistentDataType.STRING)), "placed " + id + " block");
            state.getPersistentDataContainer().set(MobSpawners.COUNT, PersistentDataType.INTEGER, 64);
            state.update();
            var field = MandoPlugin.class.getDeclaredField("spawners");
            field.setAccessible(true);
            var spawners = (MobSpawners)field.get(mando);
            spawners.loaded(new ChunkLoadEvent(cage.getChunk(), false));
            var tick = MobSpawners.class.getDeclaredMethod("tick");
            tick.setAccessible(true);
            var existing = new HashSet<UUID>();
            world.getNearbyLivingEntities(at, 7).forEach(e -> existing.add(e.getUniqueId()));
            for (int i = 0; i < 140; i++) {
                tick.invoke(spawners);
                for (var entity : world.getNearbyLivingEntities(at, 7)) {
                    if (entity.isValid() && !entity.isDead() && entity.getHealth() > 0
                            && !existing.contains(entity.getUniqueId()) && type.equals(mythic.type(entity))) {
                        cage.setType(Material.AIR, false);
                        check(!entity.getPersistentDataContainer().has(ENCOUNTER), "cage produced unmarked " + type);
                        return entity;
                    }
                }
            }
            throw new AssertionError("Cage did not spawn " + type);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void groundItem(ItemSpawnEvent event) {
        if (collecting) observed.add(event.getEntity());
    }

    private void runNext() {
        var trial = trials.poll();
        if (trial == null) {
            getLogger().info("WILD SPAWNER DROPS PASSED " + checks + " assertions");
            actors.close();
            Bukkit.shutdown();
            return;
        }
        var entity = trial.create().get();
        check(entity != null && entity.isValid(), trial.name() + " exists");
        observed.clear();
        collecting = true;
        if (trial.remove()) mythic.remove(entity);
        else entity.setHealth(0);
        later(2, () -> {
            collecting = false;
            var spawners = new ArrayList<String>();
            for (var item : observed) {
                var stack = item.getItemStack();
                var id = mando.items().identify(stack);
                if (id != null && MobSpawners.TYPES.containsKey(id))
                    for (int i = 0; i < stack.getAmount(); i++) spawners.add(id);
            }
            var expected = trial.expected() == null ? List.<String>of() : List.of(trial.expected());
            check(spawners.equals(expected), trial.name() + " ground spawners " + spawners + ", expected " + expected);
            if ("bantha_spawner".equals(trial.expected())) check(observed.stream().anyMatch(item ->
                    "bantha_hide".equals(mando.items().identify(item.getItemStack()))), "Bantha still drops its hide");
            runNext();
        });
    }

    private void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
        checks++;
        getLogger().info("PASS " + message);
    }
    private interface Checked { void run() throws Exception; }
    private void later(int delay, Checked action) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                action.run();
            } catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "WILD SPAWNER DROPS FAILED", error);
                if (actors != null) actors.close();
                Bukkit.shutdown();
            }
        }, delay);
    }
}
