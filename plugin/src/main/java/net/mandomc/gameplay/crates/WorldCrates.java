package net.mandomc.gameplay.crates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.mandomc.gameplay.trophies.PlacementPlan;
import net.mandomc.gameplay.trophies.PlacementPreviews;
import net.mandomc.gameplay.trophies.TrophyJournal.Cell;
import net.mandomc.gameplay.trophies.TrophyJournal.Face;
import net.mandomc.integrations.regions.NativeTerritoryAccess;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Placed models and their temporary displays. Reward decisions remain in the crate service. */
final class WorldCrates implements Listener, AutoCloseable {
    static final int ROLL = 76;
    static final int REVEAL = 15;
    static final int FLIGHT = 18;
    static final int CLOSE = 11;
    private static final int SLOTS = 5;
    private static final int CENTER_SLOT = SLOTS / 2;
    static final int STEPS = 24;
    private static final double REEL_SPACING = .8;
    private static final double REEL_HEIGHT = 1.42;
    private static final float REEL_ICON_SCALE = .48f;
    private final CrateService service;
    private final PlacementPreviews previews;
    private final Map<UUID, CrateDefinition> placing = new HashMap<>();
    private final Map<Cell, Site> cells = new HashMap<>();
    private final Map<Site, Opening> openings = new HashMap<>();
    private final Map<UUID, Opening> players = new HashMap<>();
    private PlacementPlan reserved;
    private List<Cell> reservedCells = List.of();

    record Site(PlacementPlan plan, Location center, CrateDefinition crate, CrateModel model,
                ItemDisplay shell, TextDisplay label, ItemDisplay key, ItemStack keyStack, Component hint) {
        World world() { return center.getWorld(); }
        Location offset(double x, double y, double z) {
            return center.clone().add(new Vector(x,y,z).rotateAroundY(-Math.toRadians(plan.yaw())));
        }
        void idle(boolean visible) {
            label.text(visible ? hint : Component.empty());
            key.setItemStack(visible ? keyStack : ItemStack.empty());
        }
        void remove() { shell.remove(); label.remove(); key.remove(); }
    }

    WorldCrates(JavaPlugin plugin, CrateService service) {
        this.service = service;
        previews = new PlacementPreviews(plugin, this::target);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void begin(Player player, CrateDefinition crate) {
        placing.put(player.getUniqueId(), crate);
        service.send(player, "placement-start", "crate", crate.name());
    }

    private void stop(Player player) {
        placing.remove(player.getUniqueId());
        previews.clear(player);
    }

    private PlacementPreviews.Target target(Player player) {
        var crate = placing.get(player.getUniqueId());
        if (crate==null || player.isDead() || !player.hasPermission("mandomc.crates.admin")
                || player.getGameMode()!=GameMode.SURVIVAL && player.getGameMode()!=GameMode.CREATIVE) return null;
        var reach = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        var hit = reach == null ? null : player.rayTraceBlocks(reach.getValue(), FluidCollisionMode.NEVER);
        if (hit == null || hit.getHitBlock() == null) return null;
        var block = hit.getHitBlock().getRelative(BlockFace.UP);
        var model = CrateModel.byId(crate.id());
        int yaw = Math.floorMod(Math.round(player.getYaw()/90f)+2,4)*90;
        var plan = new PlacementPlan(cell(block), yaw, Face.UP, model.width, 1, 1);
        return new PlacementPreviews.Target(plan, model.model(), hit.getHitBlockFace()==BlockFace.UP && clear(player, plan));
    }

    private boolean clear(Player player, PlacementPlan plan) {
        if (reserved != null) return false;
        var world = player.getWorld();
        if (plan.anchor().y() <= world.getMinHeight() || plan.anchor().y() >= world.getMaxHeight()) return false;
        for (var c : plan.cells()) {
            if (!world.isChunkLoaded(c.x() >> 4, c.z() >> 4)) return false;
            var block = world.getBlockAt(c.x(),c.y(),c.z());
            if (!block.isEmpty() || cells.containsKey(c) || service.boundContainer(block)) return false;
            var low=block.getLocation();
            if (!world.getNearbyEntities(BoundingBox.of(low,low.clone().add(1,1,1)),
                    entity->entity instanceof LivingEntity && !entity.isDead()).isEmpty()) return false;
            var support = block.getRelative(BlockFace.DOWN);
            if (!support.getBlockData().isFaceSturdy(BlockFace.UP,BlockSupport.FULL)) return false;
            if (!NativeTerritoryAccess.mayPlace(player,block.getLocation(),true)
                    || !NativeTerritoryAccess.mayPlace(player,support.getLocation(),true)) return false;
        }
        return true;
    }

    boolean intercept(PlayerInteractEvent event) {
        var player = event.getPlayer();
        var crate = placing.get(player.getUniqueId());
        if (crate == null) return false;
        event.setCancelled(true);
        if (event.getHand()==EquipmentSlot.OFF_HAND) return true;
        if (event.getAction()==Action.LEFT_CLICK_AIR || event.getAction()==Action.LEFT_CLICK_BLOCK) {
            stop(player);
            service.send(player,"placement-cancelled");
        } else if (event.getAction()==Action.RIGHT_CLICK_BLOCK || event.getAction()==Action.RIGHT_CLICK_AIR) {
            if (reserved != null) { service.send(player,"binding-busy"); return true; }
            var target=target(player);
            if (target == null || !target.allowed()) service.send(player,"placement-blocked");
            else if (service.savePlacement(player,crate,target.plan())) stop(player);
        }
        return true;
    }

    void reserve(PlacementPlan plan) { reserved=plan; reservedCells=plan.cells(); }
    void release() { reserved=null; reservedCells=List.of(); }

    boolean add(CrateDefinition crate, CrateBindings.Point point) {
        var model=CrateModel.byId(crate.id());
        var world = Bukkit.getWorld(NamespacedKey.fromString(point.world()));
        if (model==null || world==null || point.y()<=world.getMinHeight() || point.y()>=world.getMaxHeight()) return false;
        var plan=new PlacementPlan(new Cell(point.world(),point.x(),point.y(),point.z()),point.yaw(),
                Face.UP,model.width,1,1);
        for (var cell : plan.cells()) {
            var block=world.getBlockAt(cell.x(),cell.y(),cell.z());
            if (cells.containsKey(cell) || service.boundContainer(block)
                    || (!block.isEmpty() && block.getType()!=Material.BARRIER)) return false;
        }
        for (var cell : plan.cells()) {
            var block=world.getBlockAt(cell.x(),cell.y(),cell.z());
            service.holdChunk(block.getChunk());
            if (block.isEmpty()) block.setType(Material.BARRIER,false);
        }
        var center=plan.center(world);
        var shell=display(center,PlacementPreviews.visual(model.model()),ItemDisplay.ItemDisplayTransform.NONE);
        shell.setDisplayWidth(model.width+1);
        shell.setDisplayHeight(2.5f);
        var label=label(center.clone().add(0,1.42,0));
        var icon=service.keyIcon(crate);
        var key=display(center.clone().add(0,.95,0),icon,ItemDisplay.ItemDisplayTransform.GROUND);
        transform(key,new Vector3f(),new Quaternionf(),.9f,0);
        var hint=service.message("modeled-hint","crate",crate.name(),"key",model.keyName);
        var site=new Site(plan,center,crate,model,shell,label,key,icon,hint);
        site.idle(true);
        for (var cell:plan.cells()) cells.put(cell,site);
        return true;
    }

    Site site(Block block) { return cells.get(cell(block)); }
    boolean occupies(Block block) { return site(block)!=null || reservedCells.contains(cell(block)); }
    boolean protects(Block block) { return occupies(block) || occupies(block.getRelative(BlockFace.UP)); }
    boolean busy(Site site) { return openings.containsKey(site); }
    boolean rolling(Player player) { return players.containsKey(player.getUniqueId()); }

    Site nearby(Player player, CrateDefinition crate) {
        var world=player.getWorld();
        var eye=player.getEyeLocation();
        var hit=player.rayTraceBlocks(6,FluidCollisionMode.NEVER);
        var looked=hit==null || hit.getHitBlock()==null ? null : site(hit.getHitBlock());
        if (looked!=null && looked.crate().equals(crate)) return looked;
        return cells.values().stream().distinct()
                .filter(site -> site.world()==world && site.crate().equals(crate) && site.center().distanceSquared(eye)<=25)
                .filter(site -> {
                    var to=site.offset(0,.56,0).toVector().subtract(eye.toVector());
                    return to.lengthSquared()<.01 || world.rayTraceBlocks(eye,to,to.length(),FluidCollisionMode.NEVER,true)==null;
                })
                .min(java.util.Comparator.comparingDouble(site -> site.center().distanceSquared(eye))).orElse(null);
    }

    private static Cell cell(Block b) { return new Cell(b.getWorld().getKey().toString(),b.getX(),b.getY(),b.getZ()); }

    private static ItemDisplay display(Location at, ItemStack stack, ItemDisplay.ItemDisplayTransform style) {
        return at.getWorld().spawn(at,ItemDisplay.class,d->{
            d.setPersistent(false);
            d.setGravity(false);
            d.setInvulnerable(true);
            d.setShadowRadius(0);
            d.setItemDisplayTransform(style);
            d.setItemStack(stack);
        });
    }

    private static TextDisplay label(Location at) {
        return at.getWorld().spawn(at,TextDisplay.class,d->{
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0));
            d.setPersistent(false);
            d.setInvulnerable(true);
            d.setViewRange(.6f);
        });
    }

    private static void transform(ItemDisplay d,Vector3f offset,Quaternionf rotation,float scale,int duration) {
        d.setInterpolationDuration(duration);
        d.setInterpolationDelay(0);
        d.setTransformation(new Transformation(offset,rotation,new Vector3f(scale),new Quaternionf()));
    }

    List<ItemStack> tape(CrateDefinition crate,ItemStack reward,java.util.function.Function<CrateDefinition,ItemStack> sample) {
        var items=new ArrayList<ItemStack>(STEPS+SLOTS);
        for(int i=0;i<STEPS+SLOTS;i++) items.add(i==STEPS+CENTER_SLOT ? reward.clone() : sample.apply(crate));
        return items;
    }

    void open(Site site, Player player, String transaction, ItemStack reward, List<ItemStack> tape, long tick) {
        var opening=new Opening(site,player.getUniqueId(),transaction,reward,tape,tick);
        openings.put(site,opening);
        players.put(opening.player,opening);
        try {
            opening.start(player);
        } catch (RuntimeException error) {
            finish(opening,player);
            throw error;
        }
    }

    void tick(long tick) {
        for (var opening : List.copyOf(openings.values())) {
            var player=Bukkit.getPlayer(opening.player);
            if (player==null || player.isDead() || player.getWorld()!=opening.site.world()
                    || player.getLocation().distanceSquared(opening.site.center())>225) {
                finish(opening,player);
                continue;
            }
            if (tick-opening.start>=ROLL+REVEAL+FLIGHT+CLOSE) {
                finish(opening,player);
                continue;
            }
            try {
                opening.advance(player,(int)(tick-opening.start));
            } catch (RuntimeException error) {
                service.animationFailed(error);
                finish(opening,player);
            }
        }
    }

    private void finish(Opening opening, Player player) {
        openings.remove(opening.site,opening);
        players.remove(opening.player,opening);
        opening.close();
        if (!opening.closing && player!=null && player.isOnline() && !player.isDead())
            service.finishTransaction(player,opening.transaction);
    }

    void quit(Player player) {
        stop(player);
        var opening=players.get(player.getUniqueId());
        if (opening!=null) finish(opening,null);
    }

    @EventHandler public void worldChanged(PlayerChangedWorldEvent event) { stop(event.getPlayer()); }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectPlace(BlockPlaceEvent event) {
        if (occupies(event.getBlock())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectExplosion(EntityExplodeEvent event) { event.blockList().removeIf(this::protects); }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectExplosion(BlockExplodeEvent event) { event.blockList().removeIf(this::protects); }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectFlow(BlockFromToEvent event) {
        if (occupies(event.getToBlock())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectFallingBlock(EntityChangeBlockEvent event) {
        if (protects(event.getBlock())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectPiston(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> protects(block) || occupies(block.getRelative(event.getDirection()))))
            event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectPiston(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> protects(block) || occupies(block.getRelative(event.getDirection()))))
            event.setCancelled(true);
    }

    @Override public void close() {
        previews.close();
        HandlerList.unregisterAll(this);
        for (var opening : List.copyOf(openings.values())) finish(opening,Bukkit.getPlayer(opening.player));
        cells.values().stream().distinct().forEach(Site::remove);
        cells.clear();
        placing.clear();
        release();
    }

    private final class Opening {
        private final Site site;
        private final UUID player;
        private final String transaction;
        private final ItemStack reward;
        private final List<ItemStack> tape;
        private final long start;
        private final List<ItemDisplay> carousel=new ArrayList<>();
        private final List<ItemDisplay> movingParts=new ArrayList<>();
        private TextDisplay pointer;
        private ItemDisplay prize;
        private Vector reelRight;
        private int firstSlot;
        private boolean unfolded;
        private boolean closing;

        Opening(Site site,UUID player,String transaction,ItemStack reward,List<ItemStack> tape,long start) {
            this.site=site; this.player=player; this.transaction=transaction; this.reward=reward;
            this.tape=tape; this.start=start;
        }

        void start(Player recipient) {
            site.idle(false);
            pointer=label(site.offset(0,1.96,0));
            pointer.text(service.message("winner"));
            double yaw = Math.toRadians(recipient.getYaw());
            reelRight = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
            faceReel(recipient);
            for (int slot = 0; slot < SLOTS; slot++) {
                var icon = display(reelPosition(slot - CENTER_SLOT), tape.get(slot), ItemDisplay.ItemDisplayTransform.GUI);
                icon.setBillboard(Display.Billboard.CENTER);
                transform(icon, new Vector3f(), new Quaternionf(), REEL_ICON_SCALE, 0);
                carousel.add(icon);
            }
        }

        private void faceReel(Player recipient) {
            var towardPlayer = recipient.getEyeLocation().subtract(site.center());
            var right = new Vector(towardPlayer.getZ(), 0, -towardPlayer.getX());
            if (right.lengthSquared() >= .0625) reelRight = right.normalize();
        }

        private Location reelPosition(double slot) {
            double distance = slot * REEL_SPACING;
            return site.center().clone().add(reelRight.getX() * distance, REEL_HEIGHT, reelRight.getZ() * distance);
        }

        void advance(Player recipient,int age) {
            if (age<ROLL) { roll(recipient,age); return; }
            if (!unfolded) reveal();
            else if (age==ROLL+1) animateHinges();
            int elapsed=age-ROLL-REVEAL;
            if (elapsed<0) return;
            if (elapsed<FLIGHT) { fly(recipient,elapsed); return; }
            if (!closing) {
                closing=true;
                prize.remove();
                pointer.remove();
                for(int i=0;i<movingParts.size();i++)
                    transform(movingParts.get(i),site.model().hinges.get(i).offset(),new Quaternionf(),1,CLOSE);
                service.finishTransaction(recipient,transaction);
                site.world().playSound(site.center(),Sound.BLOCK_COPPER_DOOR_CLOSE,.55f,1.15f);
            }
        }

        private void roll(Player recipient, int age) {
            double t=age/(double)ROLL;
            double progress=STEPS*(1-Math.pow(1-t,2.5));
            int next = (int) Math.round(progress);
            faceReel(recipient);
            for (int slot = next; slot < next + SLOTS; slot++) {
                var icon = carousel.get(slot % SLOTS);
                // Reuse the icon that left the strip at the opposite end, without interpolating its wrap.
                if (slot >= firstSlot + SLOTS) icon.setItemStack(tape.get(slot));
                icon.teleport(reelPosition(slot - CENTER_SLOT - progress));
            }
            if (firstSlot != next) site.world().playSound(site.center(),Sound.BLOCK_NOTE_BLOCK_XYLOPHONE,.45f,1.35f);
            firstSlot = next;
            float inertia=(float)(1-t*.75);
            transform(site.shell(),new Vector3f((float)Math.sin(age*1.7)*.038f*inertia,
                    (float)Math.abs(Math.sin(age*1.1))*.028f,0),
                    new Quaternionf().rotationZ((float)Math.sin(age*1.55)*.045f*inertia),1,2);
        }

        private void reveal() {
            unfolded=true;
            carousel.forEach(Entity::remove);
            carousel.clear();
            pointer.text(service.message("winner").append(Component.newline()).append(reward.effectiveName()));
            transform(site.shell(),new Vector3f(),new Quaternionf(),1,0);
            site.shell().setItemStack(PlacementPreviews.visual(site.model().part("body")));
            for (var hinge:site.model().hinges) {
                var part=display(site.center(),PlacementPreviews.visual(site.model().part(hinge.name())),
                        ItemDisplay.ItemDisplayTransform.NONE);
                transform(part,hinge.offset(),new Quaternionf(),1,0);
                movingParts.add(part);
            }
            prize=display(site.offset(0,1.25,0),reward,ItemDisplay.ItemDisplayTransform.GROUND);
            prize.setTeleportDuration(2);
            transform(prize,new Vector3f(),new Quaternionf(),1.15f,0);
            site.world().playSound(site.center(),Sound.BLOCK_COPPER_DOOR_OPEN,.65f,1.05f);
        }

        private void fly(Player recipient,int elapsed) {
            if (elapsed==0) pointer.text(Component.empty());
            double t=(elapsed+1)/(double)FLIGHT;
            var from=site.offset(0,.86,0);
            var to=recipient.getLocation().add(0,.95,0);
            var next=from.clone().add(to.toVector().subtract(from.toVector()).multiply(t));
            next.add(0,Math.sin(Math.PI*t)*.74,0);
            prize.teleport(next);
            transform(prize,new Vector3f(),new Quaternionf().rotationY(elapsed*.34f),(float)(1.15-.35*t),2);
        }

        void animateHinges() {
            for (int i=0;i<movingParts.size();i++) {
                var hinge=site.model().hinges.get(i);
                transform(movingParts.get(i),hinge.offset(),hinge.rotation(),1,9);
            }
        }

        void close() {
            carousel.forEach(Entity::remove);
            movingParts.forEach(Entity::remove);
            if (pointer!=null) pointer.remove();
            if (prize!=null) prize.remove();
            transform(site.shell(),new Vector3f(),new Quaternionf(),1,0);
            site.shell().setItemStack(PlacementPreviews.visual(site.model().model()));
            site.idle(true);
        }
    }
}
