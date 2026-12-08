package net.mandomc.verification;

import java.nio.file.Files;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.crates.CrateService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable Paper 26.3 integration check, including a second-boot placement recovery. */
public final class ModeledCratesProbe extends JavaPlugin {
    private static final int PORT=25664;
    private static final String CAM="crates/camtono_crate";
    private static final String IMP="crates/imperial_crate";
    private NativeProbePlayers actors;
    private MandoPlugin plugin;
    private CrateService crates;
    private World world;
    private Block cam;
    private Block imp;
    private Block impOther;
    private Player admin;
    private Player friend;
    private ItemStack fixed;
    private ItemStack interrupted;
    private int checks;

    @Override public void onEnable() {
        if (Bukkit.getPort()!=PORT || !Bukkit.getIp().equals("127.0.0.1"))
            throw new IllegalStateException("Expected loopback disposable crate fixture");
        await(() -> Bukkit.getServicesManager().load(CrateService.class)!=null,this::setup,220);
    }

    private void setup() throws Exception {
        plugin=(MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        crates=Bukkit.getServicesManager().load(CrateService.class);
        world=Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        check(world!=null,"Development world loaded");
        cam=world.getBlockAt(34,206,32);
        imp=world.getBlockAt(42,206,32);
        impOther=imp.getRelative(BlockFace.WEST);
        check(crates.definitions().get("vote").name().contains("Camtono"),"Camtono takes the existing vote rewards");
        check(crates.definitions().get("koth").name().contains("Imperial"),"Imperial takes the existing KOTH rewards");
        if (Files.exists(getDataFolder().toPath().resolve("restart"))) {
            check(cam.getType()==Material.BARRIER,"Camtono persisted through restart");
            check(imp.getType()==Material.BARRIER && impOther.getType()==Material.BARRIER,"Both Imperial cells persisted");
            check(displays(CAM).size()==1 && displays(IMP).size()==1,"Exactly one idle shell per restored location");
            check(labelContains("Camtono Crate Key") && labelContains("Imperial Crate Key"),"Required key labels recovered");
            check(displays(CAM+"/body").isEmpty() && displays(IMP+"/lid").isEmpty(),"No animation displays persisted");
            success("MODELED CRATES RESTART PASSED");
            return;
        }
        for (var anchor:List.of(cam,imp)) {
            // Clear the native eye ray independently of copied fixture terrain.
            for (int x=-2;x<=2;x++) for (int z=-4;z<=1;z++) for (int y=0;y<=3;y++)
                anchor.getRelative(x,y,z).setType(Material.AIR);
        }
        for (var b:List.of(cam,imp,impOther)) {
            b.setType(Material.AIR);
            b.getRelative(BlockFace.UP).setType(Material.AIR);
            b.getRelative(BlockFace.DOWN).setType(Material.STONE);
        }
        impOther.getRelative(BlockFace.DOWN).setType(Material.AIR);
        actors=new NativeProbePlayers("CrateProbe");
        admin=actors.createTracked(view(cam));
        friend=actors.createTracked(view(cam).add(2,0,0));
        admin.setOp(true);
        check(Bukkit.dispatchCommand(admin,"staff on") && net.mandomc.gameplay.admin.StaffMode.active(admin),
                "The operator enters the supported staff placement mode");
        friend.getInventory().clear();
        check(Bukkit.dispatchCommand(admin,"setcrate camtono"),"Canonical Camtono placement command dispatches");
        aim(admin,cam.getRelative(BlockFace.DOWN));
        var hit=admin.rayTraceBlocks(5);
        check(hit!=null && hit.getHitBlock().equals(cam.getRelative(BlockFace.DOWN)) && hit.getHitBlockFace()==BlockFace.UP,
                "Native placement aim hits the top of the intended support");
        check(net.mandomc.integrations.regions.NativeTerritoryAccess.mayPlace(admin,cam.getLocation(),true),
                "The actor can build at the prospective footprint");
        await(()->displays("placement/blue/"+CAM).size()==1,this::cancelPreview,35);
    }

    private void cancelPreview() throws Exception {
        var ghost=displays("placement/blue/"+CAM).getFirst();
        check(admin.canSee(ghost) && !friend.canSee(ghost),"Placement hologram is private");
        check(cam.isEmpty(),"Preview leaves the world untouched");
        check(click(admin,Action.LEFT_CLICK_AIR,null).isCancelled(),"Left-click exits preview");
        check(!ghost.isValid() && cam.isEmpty(),"Exit removes the preview without placing");
        Bukkit.dispatchCommand(admin,"setcrate camtono");
        check(click(admin,Action.RIGHT_CLICK_BLOCK,cam.getRelative(BlockFace.DOWN)).isCancelled(),"Right-click confirms placement");
        await(()->cam.getType()==Material.BARRIER && displays(CAM).size()==1,this::camPlaced,80);
    }

    private void camPlaced() throws Exception {
        check(displays("placement/blue/"+CAM).isEmpty(),"Confirmed preview is removed");
        check(labelContains("Camtono Crate Key") && labelContains("Left-click to preview"),"Idle Camtono advertises its key and clicks");
        admin.teleport(view(imp));
        aim(admin,imp.getRelative(BlockFace.DOWN));
        Bukkit.dispatchCommand(admin,"setcrate imperial");
        await(()->displays("placement/red/"+IMP).size()==1,this::blockedImperial,35);
    }

    private void blockedImperial() throws Exception {
        click(admin,Action.RIGHT_CLICK_BLOCK,imp.getRelative(BlockFace.DOWN));
        check(imp.isEmpty() && impOther.isEmpty(),"Unsupported second cell rejects the entire oversized crate");
        impOther.getRelative(BlockFace.DOWN).setType(Material.STONE);
        await(()->displays("placement/blue/"+IMP).size()==1,()->{
            click(admin,Action.RIGHT_CLICK_BLOCK,imp.getRelative(BlockFace.DOWN));
            await(()->imp.getType()==Material.BARRIER && impOther.getType()==Material.BARRIER
                    && displays(IMP).size()==1,this::imperialPlaced,80);
        },35);
    }

    private void imperialPlaced() throws Exception {
        check(labelContains("Imperial Crate Key"),"Imperial idle hologram names its key");
        var breaking=new BlockBreakEvent(impOther,admin);
        Bukkit.getPluginManager().callEvent(breaking);
        check(breaking.isCancelled(),"Both cells are protected against mining");
        click(admin,Action.LEFT_CLICK_BLOCK,impOther);
        later(2,()->{
            check(title(admin).contains("Imperial Crate"),"The second block opens the real reward preview");
            admin.closeInventory();
            Bukkit.dispatchCommand(admin,"staff off");
            check(!net.mandomc.gameplay.admin.StaffMode.active(admin),"The opener returns to normal player inventory");
            admin.teleport(view(cam));
            var vote=crates.definitions().get("vote");
            var imperial=crates.definitions().get("koth");
            var voteBalance=new NamespacedKey("mandomc","crate_keys_vote");
            var imperialBalance=new NamespacedKey("mandomc","crate_keys_koth");
            var data=admin.getPersistentDataContainer();
            data.set(voteBalance,PersistentDataType.INTEGER,2);
            data.set(imperialBalance,PersistentDataType.INTEGER,1);
            check(!vote.virtual() && !imperial.virtual(),"Both modeled crates are physical");
            crates.open(admin,vote);
            crates.open(admin,imperial);
            check(!data.has(CrateService.PENDING) && crates.keys(admin,vote)==0 && crates.keys(admin,imperial)==0,
                    "An old virtual balance cannot open either crate or count as an available key");
            admin.getInventory().clear();
            for (int slot=0;slot<36;slot++) admin.getInventory().setItem(slot,new ItemStack(Material.STONE,64));
            crates.claim(admin);
            check(data.get(voteBalance,PersistentDataType.INTEGER)==2 && data.get(imperialBalance,PersistentDataType.INTEGER)==1,
                    "A full inventory preserves both old balances");
            admin.getInventory().clear();
            crates.claim(admin);
            crates.claim(admin);
            check(!data.has(voteBalance) && !data.has(imperialBalance) && crates.keys(admin,vote)==2 && crates.keys(admin,imperial)==1,
                    "Claim converts each balance exactly once into inventory items");
            admin.getInventory().clear();
            crates.enqueueKey(admin,"camtono",1);
            crates.enqueueKey(friend,"vote",1);
            crates.enqueueKey(friend,"imperial",1);
            check(crates.keys(admin,vote)==0 && crates.keys(friend,vote)==0 && crates.keys(friend,imperial)==0,
                    "Queued keys cannot be spent from the mailbox");
            crates.claim(admin);
            crates.claim(friend);
            check(crates.keys(admin,vote)==1 && crates.keys(friend,vote)==1 && crates.keys(friend,imperial)==1,
                    "Canonical and legacy award aliases deliver tagged physical keys");
            click(admin,Action.RIGHT_CLICK_BLOCK,cam);
            click(friend,Action.RIGHT_CLICK_BLOCK,cam);
            later(4,this::rolling);
        });
    }

    private void rolling() throws Exception {
        var vote=crates.definitions().get("vote");
        check(crates.keys(admin,vote)==0 && crates.keys(friend,vote)==1,"Only the opener spends a key");
        var raw=admin.getPersistentDataContainer().get(CrateService.PENDING,PersistentDataType.BYTE_ARRAY);
        check(raw!=null,"Winning stack was saved before the animation");
        fixed=ItemStack.deserializeBytes(raw);
        check(labelContains("Your reward"),"The roulette shows a selector label");
        check(displays(CAM).getFirst().getTransformation().getTranslation().lengthSquared()>0,"Display transform shakes the closed crate");
        checkReel("front");
        crates.claim(admin);
        check(admin.getPersistentDataContainer().has(CrateService.PENDING),"Claim cannot skip a running model animation");
        admin.teleport(cam.getLocation().add(2.65,.1,.5));
        aim(admin,cam);
        later(2,()->{
            checkReel("side");
            later(63,()->{
                var center=displays(CAM).getFirst().getLocation().add(0,1.42,0);
                var winner=carousel().stream().min(java.util.Comparator.comparingDouble(item->item.getLocation().distanceSquared(center)));
                check(winner.isPresent() && winner.get().getItemStack().equals(fixed)
                        && winner.get().getLocation().distanceSquared(center)<.02,"The chosen prize settles beneath the arrow");
            });
        });
        await(()->displays(CAM+"/front_flap").size()==1,this::revealed,100);
    }

    private List<ItemDisplay> carousel() {
        return world.getEntitiesByClass(ItemDisplay.class).stream()
                .filter(d->d.getItemDisplayTransform()==ItemDisplay.ItemDisplayTransform.GUI)
                .filter(d->d.getLocation().distanceSquared(cam.getLocation())<16)
                .toList();
    }

    private void checkReel(String angle) throws Exception {
        var center=displays(CAM).getFirst().getLocation();
        var radial=admin.getEyeLocation().subtract(center).toVector().setY(0).normalize();
        var right=new org.bukkit.util.Vector(radial.getZ(),0,-radial.getX());
        var icons=carousel();
        check(icons.size()==5,"Five reward candidates appear from the " + angle);
        check(icons.stream().allMatch(icon->icon.getBillboard()==org.bukkit.entity.Display.Billboard.CENTER
                && Math.abs(icon.getLocation().subtract(center).toVector().dot(radial))<.01
                && icon.getTransformation().getScale().x<.5), "Icons face the player in one plane from the " + angle);
        var positions=icons.stream().mapToDouble(icon->icon.getLocation().subtract(center).toVector().dot(right)).sorted().toArray();
        for (int i=1;i<positions.length;i++) {
            check(Math.abs(positions[i]-positions[i-1]-.8)<.01,"Adjacent icons stay separated from the " + angle);
        }
    }

    private void revealed() throws Exception {
        check(displays(CAM+"/body").size()==1 && displays(CAM+"/left_flap").size()==1
                && displays(CAM+"/right_flap").size()==1,"Camtono reveals its three independent articulated panels");
        check(world.getEntitiesByClass(ItemDisplay.class).stream().anyMatch(d->d.getItemStack().equals(fixed)),
                "The displayed winner matches the exact saved item stack");
        later(4,()->{
            check(displays(CAM+"/front_flap").getFirst().getTransformation().getLeftRotation().x<-.5f,
                    "The front hinge actually receives its open pose");
            await(()->admin.getInventory().containsAtLeast(fixed,fixed.getAmount()),this::settled,60);
        });
    }

    private void settled() throws Exception {
        check(!admin.getPersistentDataContainer().has(CrateService.PENDING),"Flight completes the stored reward transaction");
        check(!friend.getInventory().containsAtLeast(fixed,1),"A bystander cannot collect the visual prize");
        check(world.getEntitiesByClass(Item.class).stream().noneMatch(e->e.getLocation().distanceSquared(cam.getLocation())<36),
                "Animation introduces no stealable item entity");
        await(()->displays(CAM).size()==1 && displays(CAM+"/front_flap").isEmpty(),()->{
            check(labelContains("Camtono Crate Key"),"After closing, the key hologram returns");
            admin.teleport(view(imp));
            crates.enqueueKey(admin,"koth",1);
            crates.claim(admin);
            click(admin,Action.RIGHT_CLICK_BLOCK,impOther);
            await(()->displays(IMP+"/lid").size()==1,this::interruption,110);
        },35);
    }

    private void interruption() throws Exception {
        var raw=admin.getPersistentDataContainer().get(CrateService.PENDING,PersistentDataType.BYTE_ARRAY);
        check(raw!=null && crates.keys(admin,crates.definitions().get("koth"))==0,"Imperial spends the physical legacy key and saves a reward");
        interrupted=ItemStack.deserializeBytes(raw);
        Bukkit.getPluginManager().callEvent(new PlayerQuitEvent(admin,(Component)null));
        check(displays(IMP).size()==1 && displays(IMP+"/lid").isEmpty(),"Disconnect clears the animation and restores the idle shell");
        check(admin.getPersistentDataContainer().has(CrateService.PENDING),"Disconnect leaves the prize queued");
        crates.claim(admin);
        check(admin.getInventory().containsAtLeast(interrupted,interrupted.getAmount()),"A later claim receives the interrupted prize");
        check(!admin.getPersistentDataContainer().has(CrateService.PENDING),"The interrupted prize is recorded as delivered");
        Files.createDirectories(getDataFolder().toPath());
        Files.writeString(getDataFolder().toPath().resolve("restart"),"placed");
        success("MODELED CRATES PLAY PASSED");
    }

    private List<ItemDisplay> displays(String route) {
        var model=new NamespacedKey("mandomc",route);
        return world.getEntitiesByClass(ItemDisplay.class).stream()
                .filter(d->model.equals(d.getItemStack().getItemMeta()==null ? null : d.getItemStack().getItemMeta().getItemModel())).toList();
    }

    private boolean labelContains(String value) {
        var plain=PlainTextComponentSerializer.plainText();
        return world.getEntitiesByClass(TextDisplay.class).stream()
                .anyMatch(d->plain.serialize(d.text()).contains(value));
    }

    private static String title(Player p) {
        return PlainTextComponentSerializer.plainText().serialize(p.getOpenInventory().title());
    }

    private Location view(Block b) { return b.getLocation().add(.5,.1,-1.65); }
    private void aim(Player p,Block b) {
        var direction=b.getLocation().add(.5,.995,.5).subtract(p.getEyeLocation()).toVector();
        var angles=new Location(world,0,0,0).setDirection(direction);
        p.setRotation(angles.getYaw(),angles.getPitch());
    }

    private PlayerInteractEvent click(Player p,Action action,Block b) {
        var event=new PlayerInteractEvent(p,action,ItemStack.empty(),b,BlockFace.UP,EquipmentSlot.HAND);
        event.setUseInteractedBlock(Event.Result.DEFAULT);
        event.setUseItemInHand(Event.Result.DEFAULT);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    @FunctionalInterface private interface Step { void run() throws Exception; }
    private void later(int ticks,Step step) {
        Bukkit.getScheduler().runTaskLater(this,()->{
            try { step.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE,"MODELED CRATES PROBE FAILED",error);
                if (actors!=null) { actors.close(); actors=null; }
                Bukkit.shutdown();
            }
        },ticks);
    }
    private void await(BooleanSupplier ready,Step next,int attempts) {
        later(1,()->{
            if (ready.getAsBoolean()) next.run();
            else if (attempts>0) await(ready,next,attempts-1);
            else {
                if (admin!=null) getLogger().info("Crate test context: "+admin.getLocation()
                        +" / "+admin.getGameMode()+" / "+
                        actors.drain(admin).stream().map(PlainTextComponentSerializer.plainText()::serialize).toList());
                throw new AssertionError("Timed out waiting for crate check after "+checks+" assertions");
            }
        });
    }
    private void check(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
    private void success(String result) {
        if (actors!=null) { actors.close(); actors=null; }
        getLogger().info(result+" ("+checks+" assertions)");
        Bukkit.shutdown();
    }
}
