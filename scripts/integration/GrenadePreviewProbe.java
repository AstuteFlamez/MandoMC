package net.mandomc.verification;

import java.util.*;
import java.util.logging.Level;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.clans.LandRestoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/** Disposable Paper fixture. Checks packets received by two actors and the normal explosion journal. */
public final class GrenadePreviewProbe extends JavaPlugin implements Listener {
    private NativeProbePlayers actors;
    private Player thrower, observer;
    private org.bukkit.entity.Cow target;
    private World world;
    private MandoPlugin mando;
    private ClanService clans;
    private final List<Block> slab = new ArrayList<>();
    private List<Vector> predicted;
    private Location blast;
    private boolean finished;
    private int checks;

    @Override public void onEnable() {
        if (!Boolean.getBoolean("mandomc.grenade.fixture")) return;
        getServer().getPluginManager().registerEvents(this, this);
        later(50, this::prepare);
    }

    private void prepare() throws Exception {
        mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        require(mando != null && mando.isEnabled() && mando.bosskDioxis() != null, "grenade service started");
        world = Objects.requireNonNull(Bukkit.getWorld(NamespacedKey.minecraft("overworld")));
        clans = Objects.requireNonNull(Bukkit.getServicesManager().load(ClanService.class));
        var base = world.getBlockAt(-146, 295, -138);
        var key = LandRestoration.chunk(base);
        world.getChunkAt(key.x(), key.z()).addPluginChunkTicket(this);
        clans.land().preparedScope(Set.of(key));
        clans.land().capture(world, key.x(), key.z());
        waitForLand(base, 0);
    }

    private void waitForLand(Block base, int attempt) {
        if (!clans.land().ready(LandRestoration.chunk(base))) {
            if (attempt > 100) throw new AssertionError("Terrain snapshot did not finish");
            later(5, () -> waitForLand(base, attempt + 1));
            return;
        }
        for (int x=-151; x<=-141; x++) for (int z=-160; z<=-132; z++) {
            var b=world.getBlockAt(x, 295, z);
            b.setType(Material.CHISELED_SANDSTONE, false);
            slab.add(b);
        }
        later(1, this::hold);
    }

    private void hold() throws Exception {
        actors = new NativeProbePlayers("GrenadeProbe");
        thrower = actors.create(new Location(world,-145.5,296,-154.5));
        observer = actors.create(new Location(world,-143.5,296,-138.5));
        thrower.setGameMode(GameMode.SURVIVAL);
        target=world.spawn(new Location(world,-147.5,296,-138.5), org.bukkit.entity.Cow.class, cow->{
            cow.setAI(false);
            cow.setGravity(false);
        });
        var stack=mando.items().create("thermal_detonator");
        require("thermal_detonator".equals(mando.items().identify(stack)), "thermal item resolves in native catalog");
        stack.setAmount(2);
        thrower.getInventory().setItemInMainHand(stack);
        thrower.setRotation(20, -40);
        later(12, this::reAim);
    }

    private void reAim() throws Exception {
        var first=bluePackets(thrower);
        require(first.size() >= 3, "holder receives blue trajectory dots");
        require(bluePackets(observer).isEmpty(), "observer receives no aiming dots");
        thrower.setRotation(0, 0);
        later(12, () -> {
            predicted=bluePackets(thrower);
            require(predicted.size() >= 3 && first.getLast().getX() < predicted.getLast().getX()-1, "turning changes the preview");
            require(first.stream().mapToDouble(Vector::getY).max().orElseThrow() >
                    predicted.stream().mapToDouble(Vector::getY).max().orElseThrow()+1, "raising the camera raises the predicted arc");
            click(thrower);
            require(thrower.getInventory().getItemInMainHand().getAmount()==1, "successful throw consumes one grenade");
            click(thrower);
            require(thrower.getInventory().getItemInMainHand().getAmount()==1, "cooldown prevents second consumption");
            require(mando.bosskDioxis().activeFlights()==1, "single animated grenade in flight");
            var display=world.getNearbyEntities(thrower.getEyeLocation(),3,3,3).stream()
                    .filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast)
                    .anyMatch(e -> Optional.ofNullable(e.getItemStack().getItemMeta().getItemModel())
                            .map(Object::toString).orElse("").contains("thermal_detonator"));
            require(display, "flight uses the thermal model");
            thrower.getInventory().setItemInMainHand(null);
            later(25, this::impact);
        });
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void explosion(EntityExplodeEvent event) {
        if (thrower != null && event.getLocation().getWorld()==world
                && event.getLocation().distanceSquared(thrower.getLocation())<25*25) blast=event.getLocation().clone();
    }

    private void impact() throws Exception {
        require(blast!=null && mando.bosskDioxis().activeFlights()==0, "thermal detonates on landing");
        require(target.isDead() || target.getHealth()<target.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue(),
                "an exposed wilderness mob takes explosion damage");
        require(predicted.getLast().distance(blast.toVector())<0.01, "last preview dot matches the actual impact");
        require(bluePackets(thrower).isEmpty(), "switching away ends the aiming packets");
        long holes=slab.stream().filter(b->b.getType().isAir()).count();
        require(holes>0 && holes<=mando.explosions().settings().maxBlocks(), "wilderness blast opens a capped crater");
        require(slab.stream().filter(b->b.getType().isAir()).allMatch(b->mando.explosions().reserved(b)), "every hole is journaled");
        require(slab.stream().filter(b->!mando.territories().edits(b.getLocation()))
                .anyMatch(b->b.getLocation().add(.5,.5,.5).distance(blast)<4), "protected blocks are within blast radius");
        require(observer.getLocation().distance(blast)<4 && observer.getHealth()==20, "player beside the impact inside the safezone takes no splash damage");
        require(slab.stream().filter(b->!mando.territories().edits(b.getLocation()))
                .allMatch(b->b.getType()==Material.CHISELED_SANDSTONE), "blast respects safezone boundary");
        var safe=actors.create(new Location(world,-140,296,-138));
        safe.getInventory().setItemInMainHand(mando.items().create("thermal_detonator"));
        click(safe);
        require(safe.getInventory().getItemInMainHand().getAmount()==1 && mando.bosskDioxis().activeFlights()==0, "safezone throw denied without consuming");
        thrower.getInventory().setItemInMainHand(mando.items().create("dioxis_grenade"));
        later(12, ()->{
            require(bluePackets(thrower).size()>=3, "Dioxis uses the blue preview too");
            require(bluePackets(safe).isEmpty(), "protected holder receives no aiming dots");
            click(thrower);
            later(24, ()->{
                require(mando.bosskDioxis().activeClouds()==1, "Dioxis still releases its gas cloud");
                awaitRepair(0);
            });
        });
    }

    private void awaitRepair(int seconds) {
        if (slab.stream().anyMatch(b->b.getType()!=Material.CHISELED_SANDSTONE)) {
            if (seconds>mando.explosions().settings().restoreSeconds()+20) throw new AssertionError("wilderness crater did not restore");
            later(20, ()->awaitRepair(seconds+1));
            return;
        }
        require(slab.stream().noneMatch(b->mando.explosions().reserved(b)), "original blocks restored and reservations released");
        getLogger().info("GRENADE PROBE PASSED: "+checks+" checks");
        stop();
    }

    private void click(Player player) {
        var event=new PlayerInteractEvent(player,Action.RIGHT_CLICK_AIR,player.getInventory().getItemInMainHand(),null,org.bukkit.block.BlockFace.SELF,EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
    }

    private List<Vector> bluePackets(Player player) throws Exception {
        var result=new ArrayList<Vector>();
        for (var packet : actors.drainPackets(player)) {
            Class<?> type=packet.getClass();
            if (!type.getSimpleName().equals("ClientboundLevelParticlesPacket")) continue;
            var particle=type.getMethod("particle").invoke(packet);
            if (!particle.getClass().getSimpleName().equals("TrailParticleOption")) continue;
            int rgb=(int)particle.getClass().getMethod("color").invoke(particle);
            int red=(rgb >>> 16) & 255, green=(rgb >>> 8) & 255, blue=rgb & 255;
            if (blue<=red || blue<green) continue;
            result.add(new Vector((double)type.getMethod("x").invoke(packet),(double)type.getMethod("y").invoke(packet),(double)type.getMethod("z").invoke(packet)));
        }
        return result;
    }

    private interface Check { void run() throws Exception; }
    private void later(int ticks, Check action) {
        Bukkit.getScheduler().runTaskLater(this, ()->{
            if (finished) return;
            try { action.run(); }
            catch (Throwable failure) { getLogger().log(Level.SEVERE,"GRENADE PROBE FAILED",failure); stop(); }
        }, ticks);
    }
    private void require(boolean success, String message) {
        if (!success) throw new AssertionError(message);
        checks++;
        getLogger().info("PASS "+message);
    }
    private void stop() {
        finished=true;
        try {
            if (target!=null) target.remove();
            if (actors!=null) actors.close();
        }
        finally { Bukkit.shutdown(); }
    }
}
