package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import io.lumine.mythic.bukkit.MythicBukkit;
import java.util.*;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.events.beskar.BeskarEvent;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** End-to-end encounter rehearsal in a disposable copy of the Mandalore mine. */
public final class BreakoutProbe extends JavaPlugin implements Listener {
    private MandoPlugin mando;
    private BeskarEvent event;
    private World world;
    private final Map<String, Integer> shots = new HashMap<>();
    private final Map<String, Mob> enemies = new HashMap<>();
    private NativeProbePlayers actors;
    private final Set<Player> miners = new HashSet<>();
    private Player bossTarget;
    private boolean pulled, struck, blasterHit;
    private int checks;
    private final List<String> playerShots = new ArrayList<>();
    private double pulledAt, birdSpacing;

    public void onEnable() {
        if (Bukkit.getPort() != 25588) throw new IllegalStateException("Disposable rehearsal port required");
        Bukkit.getPluginManager().registerEvents(this, this);
        later(120, this::start);
    }
    private interface Step { void run() throws Exception; }
    private void later(long ticks, Step action) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { action.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "BREAKOUT FAILED", error);
                Bukkit.shutdown();
            }
        }, ticks);
    }
    private void check(boolean ok, String fact) {
        if (!ok) throw new IllegalStateException(fact);
        checks++;
    }
    private void start() throws Exception {
        mando = (MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        world = Bukkit.getWorld(NamespacedKey.minecraft("mandalore_review"));
        event = (BeskarEvent)mando.events().event("beskar");
        mando.events().stop(false);
        check(event.displayName().equals("Beskar Breakout"), "display name");
        for (String id : List.of("westar35","galaar15","ib94","amban","precision_power_cells")) {
            var stack = mando.items().create(id);
            check(stack != null && stack.getItemMeta().getItemModel().getKey().endsWith(id), "vendor item " + id);
        }
        for (var rig : Map.of("din_djarin",7,"mandalorian_j",8,"mandalorian_c",5).entrySet()) {
            var animations = ModelEngineAPI.getBlueprint(rig.getKey()).getAnimations();
            check(animations.size() == rig.getValue(), "animation count " + rig.getKey());
            for (var clip : animations.values()) check(clip.isOverride(), rig.getKey() + " override " + clip.getName());
        }
        var din = ModelEngineAPI.getBlueprint("din_djarin");
        check(!din.getFlatMap().containsKey("grappling_hook") && din.getFlatMap().containsKey("grapple_socket"),
                "Din wrist socket and absent prop: " + din.getFlatMap().keySet());
        checkRarities();
        check(mando.events().start("beskar"), "normal event entry point");
        later(45, this::inspect);
    }
    private List<Entity> defenders() {
        return world.getEntities().stream().filter(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")).toList();
    }
    private void inspect() throws Exception {
        check(event.miningActive() && event.remainingCount() == 10, "ten exposed seams");
        var counts = new HashMap<String,Integer>();
        for (var entity : defenders()) {
            var mob = (Mob)entity;
            String type = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(mob).getMobType();
            counts.merge(type, 1, Integer::sum);
            enemies.put(type, mob);
            check(ModelEngineAPI.getModeledEntity(mob) != null, "rendered " + type);
            if (!type.equals("DinDjarin")) check(event.hosts().stream().anyMatch(host ->
                    Math.hypot(host.stand().x() + 0.5 - mob.getX(), host.stand().z() + 0.5 - mob.getZ()) < 6), "guard at a seam");
        }
        check(counts.equals(Map.of("DinDjarin",1,"BeskarSentry",5,"BeskarGunslinger",5)), "roster " + counts);
        var boss = enemies.get("DinDjarin");
        check(Math.hypot(boss.getX() - 11.5, boss.getZ() - 0.5) < 6, "center boss");
        actors = new NativeProbePlayers("Breakout");
        for (String type : List.of("DinDjarin", "BeskarGunslinger", "BeskarSentry")) {
            var mob = enemies.get(type);
            mob.setAI(false);
            var position = clearLane(mob);
            Player miner = actors.createTracked(position);
            miner.setGameMode(GameMode.SURVIVAL);
            miners.add(miner);
            if (type.equals("DinDjarin")) bossTarget = miner;
        }
        checkCells(bossTarget);
        checkClicks(bossTarget);
        later(340, () -> {
            getLogger().info("Observed shots " + shots + ", bird=" + struck + ", hook=" + pulled + ", bolt hit=" + blasterHit);
            for (String id : List.of("Westar35","Galaar15","IB94","AmbanRifle"))
                check(shots.containsKey(id), "live weapon projectile " + id + " " + shots);
            check(struck, "homing bird damages a survival player");
            check(pulled, "hook impact pulls a survival player");
            check(blasterHit, "enemy blaster damages a survival player");
            checkBirdVolley();
        });
    }
    private void checkClicks(Player player) {
        // Native probe players bypass the join handler that grants members weapon access.
        player.addAttachment(this, "weaponmechanics.use.*", true);
        var wm = me.deecaad.weaponmechanics.WeaponMechanics.getInstance();
        var tag = me.deecaad.weaponmechanics.utils.CustomTag.AMMO_LEFT;
        for (String id : List.of("Westar35","Galaar15","IB94","AmbanRifle","E11","A280","CyclerRifle","RelbyV10",
                "SE14C","EE3","Jawa_Ionization_Blaster","TwilekA280","QuarrenSE14C")) {
            var config = wm.getWeaponConfigurations();
            var type = me.deecaad.weaponmechanics.weapon.trigger.Trigger.class;
            var shoot = config.getObject(id+".Shoot.Trigger",type);
            var scope = config.getObject(id+".Scope.Trigger",type);
            check(shoot!=null && shoot.getMainhand().name().equals("LEFT_CLICK") && shoot.getOffhand()==shoot.getMainhand(),
                    "both fire inputs " + id);
            check(scope!=null && scope.getMainhand().name().equals("RIGHT_CLICK") && scope.getOffhand()==scope.getMainhand(),
                    "both ADS inputs " + id);
            check(!wm.getWeaponHandler().getInfoHandler().denyDualWielding(shoot.getMainhand(),player,id,"Westar35"),
                    "vendor permits the selected main hand with a second gun equipped " + id);
        }
        var main = mando.items().create("galaar15");
        var off = mando.items().create("westar35");
        tag.setInteger(main, 8);
        tag.setInteger(off, 8);
        player.getInventory().setItemInMainHand(main);
        player.getInventory().setItemInOffHand(off);
        var legacy = mando.items().create("ee3");
        var mode = me.deecaad.weaponmechanics.utils.CustomTag.SELECTIVE_FIRE;
        mode.setInteger(legacy, 2);
        check(net.mandomc.gameplay.items.ItemPresentationRefresh.refresh(mando.items(),legacy)
                && mode.getInteger(legacy)==1, "retired EE-3 automatic mode moves to burst");
        later(35, () -> {
            click(player, org.bukkit.event.block.Action.LEFT_CLICK_AIR);
            check(playerShots.contains("Galaar15:HAND") && !playerShots.contains("Westar35:OFF_HAND"), "two guns select the main hand " + playerShots);
            check(tag.getInteger(player.getInventory().getItemInMainHand())==7 && tag.getInteger(player.getInventory().getItemInOffHand())==8,
                    "only the main hand spent a round");
            var wrapper = wm.getPlayerWrapper(player);
            check(!wrapper.isZooming(), "shooting does not zoom");
            click(player, org.bukkit.event.block.Action.RIGHT_CLICK_AIR);
            check(wrapper.getMainHandData().getZoomData().isZooming() && !wrapper.getOffHandData().getZoomData().isZooming(), "only the main hand enters ADS");
            check(tag.getInteger(player.getInventory().getItemInMainHand())==7 && tag.getInteger(player.getInventory().getItemInOffHand())==8,
                    "right click spent no ammo");
            wrapper.getMainHandData().getZoomData().ifZoomingForceZoomOut();
            wrapper.getOffHandData().getZoomData().ifZoomingForceZoomOut();
            var tap = mando.items().create("e11");
            var burst = mando.items().create("a280");
            tag.setInteger(tap,8);tag.setInteger(burst,8);
            player.getInventory().setItemInMainHand(tap);
            player.getInventory().setItemInOffHand(burst);
            later(35,()->{
                click(player, org.bukkit.event.block.Action.LEFT_CLICK_AIR);
                later(12,()->{
                    check(Collections.frequency(playerShots,"E11:HAND")==1 && Collections.frequency(playerShots,"A280:OFF_HAND")==0,
                            "offhand burst suppressed while main gun is equipped: "+playerShots);
                    check(tag.getInteger(player.getInventory().getItemInMainHand())==7 && tag.getInteger(player.getInventory().getItemInOffHand())==8,
                            "offhand burst magazine stays full");
                    player.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STICK));
                    later(35, () -> {
                        click(player, org.bukkit.event.block.Action.LEFT_CLICK_AIR);
                        later(12, () -> check(Collections.frequency(playerShots,"A280:OFF_HAND")==3
                                && tag.getInteger(player.getInventory().getItemInOffHand())==5,
                                "standalone offhand can fire its three-shot burst"));
                    });
                });
            });
        });
    }
    private static void click(Player player, org.bukkit.event.block.Action action) {
        var event = new org.bukkit.event.player.PlayerInteractEvent(player,action,player.getInventory().getItemInMainHand(),
                null, org.bukkit.block.BlockFace.SELF, org.bukkit.inventory.EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
    }
    private void checkBirdVolley() throws Exception {
        var boss=enemies.get("DinDjarin");
        var home=boss.getLocation();
        var mine=bossTarget.getLocation();
        miners.stream().filter(p->p!=bossTarget).forEach(p->p.setGameMode(GameMode.SPECTATOR));
        Location lane=home.clone();lane.setY(180);
        boss.setGravity(false);boss.teleport(lane);bossTarget.teleport(lane.clone().add(14,0,0));
        var combatField=BeskarEvent.class.getDeclaredField("combat");combatField.setAccessible(true);
        var combat=combatField.get(event);
        var dartsField=combat.getClass().getDeclaredField("darts");dartsField.setAccessible(true);
        var dart=Class.forName(combat.getClass().getName()+"$Dart");
        var bird=dart.getDeclaredField("bird");bird.setAccessible(true);
        var position=dart.getDeclaredField("pos");position.setAccessible(true);
        var peaks=new ArrayList<Double>();
        var survey=Bukkit.getScheduler().runTaskTimer(this,()->{
            var points=new ArrayList<Location>();
            try {
                for(Object flight:(List<?>)dartsField.get(combat))
                    if(bird.get(flight)!=null)points.add(((Location)position.get(flight)).clone());
            } catch(IllegalAccessException error){throw new IllegalStateException(error);}
            if(points.size()!=3)return;
            double min=Math.min(points.get(0).distance(points.get(1)),Math.min(points.get(1).distance(points.get(2)),points.get(2).distance(points.get(0))));
            peaks.add(min);birdSpacing=Math.max(birdSpacing,min);
        },1,1);
        later(350,()->{
            survey.cancel();
            check(peaks.size()>5 && birdSpacing>0.7,"three live birds fly distinct lanes: "+peaks);
            boss.teleport(home);bossTarget.teleport(mine);
            checkHookRange();
        });
    }
    private void checkHookRange() {
        var boss = enemies.get("DinDjarin");
        var home = boss.getLocation();
        var mine = bossTarget.getLocation();
        miners.stream().filter(p -> p!=bossTarget).forEach(p->p.setGameMode(GameMode.SPECTATOR));
        Location lane = home.clone(); lane.setY(180);
        boss.setGravity(false);
        boss.teleport(lane);
        bossTarget.teleport(lane.clone().add(32,0,0));
        bossTarget.setVelocity(new org.bukkit.util.Vector());
        var wall = new ArrayList<org.bukkit.block.BlockState>();
        for (int dy=0;dy<4;dy++) for (int dz=-1;dz<=1;dz++) {
            var block = lane.clone().add(16,dy,dz).getBlock();
            wall.add(block.getState());
            block.setType(Material.STONE,false);
        }
        // This socket-free actor does not acknowledge movement packets after its teleport.
        var survey = Bukkit.getScheduler().runTaskTimer(this, () -> {
            var towardBoss = boss.getLocation().toVector().subtract(bossTarget.getLocation().toVector());
            var velocity = bossTarget.getVelocity();
            if (pulledAt == 0 && velocity.lengthSquared() > 0.7 && velocity.dot(towardBoss) > 0)
                pulledAt = towardBoss.length();
        }, 1, 1);
        later(105,()->{
            check(pulledAt==0, "a stone wall prevents the distant grapple");
            wall.forEach(b->b.update(true,false));
            later(150,()->{
                survey.cancel();
                check(pulledAt>=30 && pulledAt<=36,"particle grapple pulled from " + pulledAt + " blocks");
                getLogger().info("Measured grapple pull at "+pulledAt+" blocks and three simultaneous bird trails spaced at least "+birdSpacing+" blocks apart.");
                boss.teleport(home);boss.setGravity(true);bossTarget.teleport(mine);
                verifyPursuit();
            });
        });
    }
    private void checkRarities() {
        var items = mando.items();
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        for (var tier : Map.of("westar35","rare","galaar15","rare","ib94","epic","amban","legendary").entrySet()) {
            var stack = items.create(tier.getKey());
            var meta = stack.getItemMeta();
            var lore = new ArrayList<>(meta.lore());
            var expected = plain.serialize(items.badges(tier.getValue(),"weapons"));
            check(plain.serialize(items.catalogBadges().get(tier.getKey())).equals(expected), "catalog badge " + tier);
            check(plain.serialize(lore.getFirst()).equals(expected), "new weapon badge " + tier);
            lore.set(0, items.badges("uncommon","weapons"));
            meta.lore(lore);
            var name = net.kyori.adventure.text.Component.text("Named for the rehearsal");
            meta.displayName(name);
            stack.setItemMeta(meta);
            var dataBefore = stack.getPersistentDataContainer().getKeys();
            check(net.mandomc.gameplay.items.ItemPresentationRefresh.refresh(items,stack), "legacy weapon refresh " + tier);
            var after = stack.getItemMeta();
            check(plain.serialize(after.displayName()).equals(plain.serialize(name))
                    && plain.serialize(after.lore().getFirst()).equals(expected)
                    && after.lore().subList(1,lore.size()).equals(lore.subList(1,lore.size()))
                    && dataBefore.equals(stack.getPersistentDataContainer().getKeys()), "preserves weapon data " + tier);
            check(!net.mandomc.gameplay.items.ItemPresentationRefresh.refresh(items,stack), "repeat refresh " + tier);
        }
    }
    private void verifyPursuit() {
        var origins = new HashMap<Mob,Location>();
        var posts = defenders().stream().map(Entity::getLocation).toList();
        for (var mob : enemies.values()) {
            var home = mob.getLocation();
            origins.put(mob,home);
            var far = posts.stream().max(Comparator.comparingDouble(home::distanceSquared)).orElseThrow();
            check(far.distance(home) > 36, "distant cave post");
            mob.setAI(false);
            check(mob.teleport(far), "move defender to distant cave");
        }
        later(45, () -> {
            for (var entry : origins.entrySet())
                check(entry.getKey().isValid() && entry.getKey().getLocation().distance(entry.getValue()) > 30,
                        "defender stays beyond old recall distance");
            mando.events().stop(false);
            check(defenders().isEmpty(), "stop removes all defenders");
            check(!event.miningActive(), "mine closes");
            getLogger().info("BREAKOUT PASSED " + checks + " assertions, shots " + shots);
            actors.close();
            Bukkit.shutdown();
        });
    }
    private void checkCells(Player miner) {
        var matrix = new org.bukkit.inventory.ItemStack[9];
        matrix[1] = mando.items().create("agrinium");
        matrix[3] = mando.items().create("electrum");
        matrix[4] = mando.items().create("basic_power_cell");
        matrix[5] = mando.items().create("electrum");
        var made = Bukkit.craftItemResult(matrix, world, miner).getResult();
        check(made.getAmount() == 32 && made.isSimilar(mando.items().create("precision_power_cells")), "32 crafted yellow cells");
        var wm = me.deecaad.weaponmechanics.WeaponMechanics.getInstance();
        for (String id : List.of("Westar35", "Galaar15")) {
            var gun = me.deecaad.weaponmechanics.WeaponMechanicsAPI.generateWeapon(id);
            var ammo = wm.getWeaponConfigurations().getObject(id + ".Reload.Ammo", me.deecaad.weaponmechanics.weapon.reload.ammo.AmmoConfig.class);
            miner.getInventory().clear();
            miner.getInventory().setItemInMainHand(gun);
            miner.getInventory().addItem(mando.items().create("standard_plasma_cells").asQuantity(32));
            var wrapper = wm.getPlayerWrapper(miner);
            check(!ammo.hasAmmo(id, gun, wrapper), id + " rejects red cells");
            miner.getInventory().addItem(made.clone());
            check(ammo.hasAmmo(id, gun, wrapper) && ammo.removeAmmo(gun, wrapper, 8, 8) == 8, id + " consumes crafted yellow cells");
        }
    }
    private Location clearLane(Mob mob) {
        for (int distance = 6; distance >= 3; distance--)
            for (int angle = 0; angle < 360; angle += 15) {
                double dx = Math.cos(Math.toRadians(angle)), dz = Math.sin(Math.toRadians(angle));
                var delta = new org.bukkit.util.Vector(dx, 0, dz);
                if (world.rayTraceBlocks(mob.getEyeLocation(),delta,distance + 0.5, FluidCollisionMode.NEVER,true) != null)
                    continue;
                Location feet = mob.getLocation().add(dx * distance,0,dz * distance);
                if (feet.getBlock().isPassable() && feet.clone().add(0,1,0).getBlock().isPassable()) return feet;
            }
        throw new IllegalStateException("No clear lane at " + mob.getLocation());
    }
    @EventHandler public void shot(WeaponShootEvent e) {
        if (miners.contains(e.getShooter())) playerShots.add(e.getWeaponTitle()+":"+e.getHand());
        if (e.getShooter().getScoreboardTags().contains("mandomc_beskar_defender"))
            shots.merge(e.getWeaponTitle(), 1, Integer::sum);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hit(EntityDamageEvent e) {
        if (miners.contains(e.getEntity()) && e.getFinalDamage() > 0) {
            if (e.getDamageSource().getDamageType() == org.bukkit.damage.DamageType.MAGIC) struck = true;
            else blasterHit = true;
            e.setCancelled(true);
        }
    }
    @EventHandler public void pull(PlayerVelocityEvent e) {
        if (e.getPlayer() == bossTarget && e.getVelocity().lengthSquared() > 0.7) {
            var towardBoss = enemies.get("DinDjarin").getLocation().subtract(bossTarget.getLocation()).toVector();
            if (e.getVelocity().dot(towardBoss) > 0) pulled = true;
        }
    }
}
