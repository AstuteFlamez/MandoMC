package net.mandomc.gameplay.mobs;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import org.bukkit.*;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import net.mandomc.gameplay.explosions.ThermalDetonations;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.commands.RootCommand;

/** Shared grenade flight and owner limits for player throws and Bossk's Dioxis attack. */
public final class BosskDioxis implements Listener, AutoCloseable {
    private enum Grenade {
        DIOXIS("dioxis_grenade"), THERMAL("thermal_detonator");

        final String id;
        final NamespacedKey projectile;

        Grenade(String id) {
            this.id = id;
            this.projectile = new NamespacedKey("mandomc", "projectiles/" + id);
        }
    }

    private record Flight(Grenade grenade, UUID owner, ItemDisplay display, GrenadeTrajectory trajectory, int start) { }
    private static final class Cloud {
        final UUID owner; final Location center; final int end;
        Cloud(UUID owner,Location center,int end){this.owner=owner;this.center=center;this.end=end;}
    }
    private record Hold(UUID source, Location anchor, int end) { }
    private record Exposure(int poisonEnd, int immuneUntil) { }
    private final JavaPlugin plugin;
    private final ItemCatalog items;
    private final ThermalDetonations thermal;
    private final Map<UUID,Integer> playerCooldowns=new HashMap<>();
    private final DioxisSettings settings;
    private Function<Entity,String> mobType;
    private final Predicate<Location> allowed;
    private Function<LivingEntity,Location> muzzle;
    private final java.util.function.Consumer<Player> combatTag;
    private final List<Flight> flights=new ArrayList<>();
    private final List<Cloud> clouds=new ArrayList<>();
    private final Map<UUID,Hold> holds=new HashMap<>();
    private final Map<UUID,Exposure> exposures=new HashMap<>();
    private final org.bukkit.scheduler.BukkitTask task;

    public BosskDioxis(JavaPlugin plugin, DioxisSettings settings, Predicate<Location> allowed,
            java.util.function.Consumer<Player> combatTag, ItemCatalog items, ThermalDetonations thermal) {
        this.plugin = plugin;
        this.settings = settings;
        this.allowed = allowed;
        this.combatTag = combatTag;
        this.items = items;
        this.thermal = thermal;
        Bukkit.getPluginManager().registerEvents(this,plugin);
        task=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,1,1);
    }

    public void enableBossk(RootCommand root, Function<Entity,String> mobType, Function<LivingEntity,Location> muzzle) {
        this.mobType = mobType;
        this.muzzle = muzzle;
        root.register("bosskgrenade","mandomc.admin.status",(sender,args)->{
            if(!(sender instanceof ConsoleCommandSender)||args.length!=2)return;
            try {
                Entity owner=Bukkit.getEntity(UUID.fromString(args[0])),target=Bukkit.getEntity(UUID.fromString(args[1]));
                if(owner instanceof LivingEntity caster && target instanceof LivingEntity victim) launch(caster,victim);
            }catch(IllegalArgumentException ignored){ /* Malformed/stale Mythic placeholders are denied without side effects. */ }
        },(sender,args)->List.of());
    }
    public boolean launch(LivingEntity caster,LivingEntity victim) {
        if(mobType==null||!caster.isValid()||caster.isDead()||!"Bossk".equals(mobType.apply(caster))||!victim.isValid()||victim.isDead()
                ||caster.getWorld()!=victim.getWorld()||caster.getLocation().distanceSquared(victim.getLocation())>32*32
                ||!caster.hasLineOfSight(victim)||!allowed.test(caster.getLocation())||!allowed.test(victim.getLocation())
                ||flights.size()+clouds.size()>=32)return false;
        var trajectory = new GrenadeTrajectory(muzzle.apply(caster), victim.getLocation().add(0, 0.15, 0),
                settings.arcHeight(), settings.flightTicks());
        return startFlight(Grenade.DIOXIS, caster, trajectory);
    }
    private boolean hasCapacity(UUID owner) {
        if (flights.size() + clouds.size() >= 32) return false;
        long active = flights.stream().filter(f -> f.owner.equals(owner)).count()
                + clouds.stream().filter(c -> c.owner.equals(owner)).count();
        return active < 2;
    }

    private boolean allowed(Grenade grenade, Location location) {
        return grenade == Grenade.THERMAL ? thermal.allowed(location) : allowed.test(location);
    }

    private boolean startFlight(Grenade grenade, LivingEntity caster, GrenadeTrajectory trajectory) {
        var start = trajectory.origin();
        if (!allowed(grenade, start) || !allowed(grenade, trajectory.destination()) || !hasCapacity(caster.getUniqueId())) return false;
        var item=new ItemStack(Material.ECHO_SHARD);var meta=item.getItemMeta();
        meta.setItemModel(grenade.projectile);item.setItemMeta(meta);
        var display=start.getWorld().spawn(start,ItemDisplay.class,e->{e.setItemStack(item);e.setPersistent(false);e.setInvulnerable(true);e.setTeleportDuration(1);
            var transform=e.getTransformation();transform.getScale().set(0.5f);e.setTransformation(transform);});
        flights.add(new Flight(grenade, caster.getUniqueId(), display, trajectory, Bukkit.getCurrentTick()));
        start.getWorld().playSound(start,Sound.BLOCK_DISPENSER_LAUNCH,0.9f,0.7f);
        start.getWorld().playSound(start,Sound.ENTITY_FIREWORK_ROCKET_LAUNCH,0.65f,0.55f);return true;
    }
    private Grenade heldGrenade(ItemStack stack) {
        if (stack == null) return null;
        String id = stack.getPersistentDataContainer().get(ItemCatalog.ITEM_ID, org.bukkit.persistence.PersistentDataType.STRING);
        Grenade grenade;
        if (Grenade.THERMAL.id.equals(id)) grenade = Grenade.THERMAL;
        else if (mobType != null && Grenade.DIOXIS.id.equals(id)) grenade = Grenade.DIOXIS;
        else return null;
        return id.equals(items.identify(stack)) ? grenade : null;
    }

    private boolean canThrow(Player player, Grenade grenade, int now) {
        return !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
                && now >= playerCooldowns.getOrDefault(player.getUniqueId(), 0)
                && allowed(grenade, player.getLocation()) && hasCapacity(player.getUniqueId())
                && !net.mandomc.gameplay.vehicles.VehicleService.blocksHandheldWeapon(plugin, player);
    }

    public boolean launchPlayer(Player player) {
        var grenade = heldGrenade(player.getInventory().getItemInMainHand());
        return grenade != null && launchPlayer(player, grenade);
    }

    private boolean launchPlayer(Player player, Grenade grenade) {
        int now = Bukkit.getCurrentTick();
        if (!canThrow(player, grenade, now)) return false;
        if (!startFlight(grenade, player, GrenadeTrajectory.aim(player, settings))) return false;
        playerCooldowns.put(player.getUniqueId(), now + 20);
        return true;
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void use(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        var grenade = heldGrenade(e.getItem());
        if (grenade == null) return;
        if(!e.getAction().isRightClick())return;
        if(e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_AIR&&e.useItemInHand()==Event.Result.DENY)return;
        e.setCancelled(true);
        if(launchPlayer(e.getPlayer(),grenade)&&e.getPlayer().getGameMode()!=GameMode.CREATIVE) {
            var stack=e.getPlayer().getInventory().getItemInMainHand();stack.subtract(1);
            e.getPlayer().getInventory().setItemInMainHand(stack);
        }
    }
    private boolean ownerAlive(UUID id){var e=Bukkit.getEntity(id);return e instanceof LivingEntity l&&l.isValid()&&!l.isDead()&&(e instanceof Player p?p.isOnline():mobType!=null&&"Bossk".equals(mobType.apply(e)));}
    private void tick() {
        int now=Bukkit.getCurrentTick();
        for(var it=flights.iterator();it.hasNext();) {
            var f=it.next();if(!ownerAlive(f.owner)||!f.display.isValid()){f.display.remove();it.remove();continue;}
            var step = f.trajectory.step(f.display.getLocation(), now - f.start);
            var next = step.position();
            if(!allowed(f.grenade,next)){f.display.remove();it.remove();continue;}
            next.setYaw((now-f.start)*24);f.display.teleport(next);
            if(step.finished()) {
                f.display.remove();it.remove();
                if (f.grenade == Grenade.THERMAL) {
                    var thrower = Bukkit.getPlayer(f.owner);
                    if (thrower != null) thermal.detonate(next, thrower);
                } else {
                    clouds.add(new Cloud(f.owner,next,now+settings.cloudTicks()));
                    next.getWorld().playSound(next,Sound.BLOCK_FIRE_EXTINGUISH,1,0.6f);
                }
            }
        }
        if (now % GrenadeAimPreview.REFRESH_TICKS == 0) {
            for (var player : Bukkit.getOnlinePlayers()) {
                var grenade = heldGrenade(player.getInventory().getItemInMainHand());
                if (grenade != null && canThrow(player, grenade, now)) {
                    GrenadeAimPreview.render(player, settings, location -> allowed(grenade, location));
                }
            }
        }
        clouds.removeIf(c->now>=c.end||!ownerAlive(c.owner));
        if(now%5==0)for(var c:clouds){
            c.center.getWorld().spawnParticle(Particle.DUST,c.center.clone().add(0,0.8,0),30,settings.radius()*0.65,0.6,settings.radius()*0.65,0,
                    new Particle.DustOptions(Color.fromRGB(80,170,35),1.5f));
            c.center.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE,c.center.clone().add(0,0.6,0),6,settings.radius()*0.55,0.25,settings.radius()*0.55,0.005);
            for(Player player:c.center.getWorld().getPlayers())if(!player.getUniqueId().equals(c.owner)&&eligible(player,c.center))expose(c,player,now);
        }
        for(var it=holds.entrySet().iterator();it.hasNext();) {
            var entry=it.next();var p=Bukkit.getPlayer(entry.getKey());var h=entry.getValue();
            if(p==null||!p.isOnline()||p.isDead()||now>=h.end||!ownerAlive(h.source)||!allowed.test(p.getLocation())
                    ||p.getWorld()!=h.anchor.getWorld()||p.getGameMode()!=GameMode.SURVIVAL&&p.getGameMode()!=GameMode.ADVENTURE){it.remove();continue;}
            if(now%settings.fakeHitInterval()==0){p.playHurtAnimation(0);p.getWorld().playSound(p.getLocation(),Sound.ENTITY_PLAYER_HURT,0.3f,1.2f);}
        }
        exposures.entrySet().removeIf(e->now>=Math.max(e.getValue().poisonEnd,e.getValue().immuneUntil));
    }
    public static Location arc(Location origin,Location destination,double t,double height) {
        return GrenadeTrajectory.arc(origin, destination, t, height);
    }
    private boolean eligible(Player p,Location center){
        return !p.isDead()&&(p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
                &&p.getLocation().distanceSquared(center)<=settings.radius()*settings.radius()
                &&Math.abs(p.getY()-center.getY())<=2.5&&allowed.test(p.getLocation())&&allowed.test(center)
                &&p.getWorld().rayTraceBlocks(center.clone().add(0,0.4,0),p.getEyeLocation().toVector().subtract(center.clone().add(0,0.4,0).toVector()).normalize(),
                        Math.max(0.01,p.getEyeLocation().distance(center.clone().add(0,0.4,0))),FluidCollisionMode.NEVER,true)==null;
    }
    private void expose(Cloud c,Player p,int now){
        var before=exposures.get(p.getUniqueId());int immunity=before==null?0:before.immuneUntil;
        if(now>=immunity){holds.put(p.getUniqueId(),new Hold(c.owner,p.getLocation(),now+settings.stunTicks()));immunity=now+settings.immunityTicks();}
        if(now%20==0||before==null){
            if(p.addPotionEffect(new PotionEffect(PotionEffectType.POISON,settings.poisonTicks(),settings.poisonAmplifier(),false,true,true))){
                combatTag.accept(p);var owner=Bukkit.getEntity(c.owner);if(owner instanceof Player attacker)combatTag.accept(attacker);
            }
        }
        exposures.put(p.getUniqueId(),new Exposure(now+settings.poisonTicks(),immunity));
    }
    public boolean stunned(Player p){return holds.containsKey(p.getUniqueId());}
    public int activeFlights(){return flights.size();}
    public int activeClouds(){return clouds.size();}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(e instanceof PlayerTeleportEvent)return;var h=holds.get(e.getPlayer().getUniqueId());
        if(h==null||e.getTo()==null)return;
        if(!e.hasChangedPosition())return;
        var to=e.getTo();var anchor=h.anchor.clone();anchor.setYaw(to.getYaw());anchor.setPitch(to.getPitch());
        // Cancelling a move rewinds without creating a teleport event; setTo would invoke combat travel checks.
        e.setFrom(anchor);e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void poisonDamage(EntityDamageEvent e){
        if(e.getCause()!=EntityDamageEvent.DamageCause.POISON||!(e.getEntity() instanceof Player p)||!exposures.containsKey(p.getUniqueId()))return;
        if(!allowed.test(p.getLocation()))e.setCancelled(true);else combatTag.accept(p);
    }
    @EventHandler public void teleport(PlayerTeleportEvent e){if(!e.isCancelled())holds.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void quit(PlayerQuitEvent e){holds.remove(e.getPlayer().getUniqueId());exposures.remove(e.getPlayer().getUniqueId());playerCooldowns.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void died(org.bukkit.event.entity.PlayerDeathEvent e){holds.remove(e.getEntity().getUniqueId());exposures.remove(e.getEntity().getUniqueId());}
    @Override public void close(){task.cancel();HandlerList.unregisterAll(this);flights.forEach(f->f.display.remove());flights.clear();clouds.clear();holds.clear();exposures.clear();playerCooldowns.clear();}
}
