package net.mandomc.gameplay.trophies;

import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.integrations.regions.NativeTerritoryAccess;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Slab;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import static net.mandomc.gameplay.trophies.TrophyJournal.*;

/** A protected decoration footprint plus one visual; inventory/world custody belongs to the durable journal. */
public final class RancorTrophies implements Listener,AutoCloseable {
    public static final String ITEM="rancor_skull";
    private static final NamespacedKey DISPLAY=new NamespacedKey("mandomc","rancor_trophy_display_v1");
    private static final NamespacedKey HEAD_DISPLAY = new NamespacedKey("mandomc", "e_web_head_display");
    private final Map<UUID, UUID> heads = new HashMap<>();
    private final NamespacedKey receipts=new NamespacedKey("mandomc","trophy_receipts_v1");
    private final JavaPlugin plugin;
    private final ItemCatalog items;
    private final BiPredicate<Player,Location> zoneEdits;
    private final YamlConfiguration config;
    private final TrophyJournal journal;
    private final ExecutorService writer=Executors.newSingleThreadExecutor();
    private final Set<UUID> operations=new HashSet<>(),reported=new HashSet<>();
    private final Map<UUID,UUID> players=new HashMap<>();
    private final Map<Cell,UUID> reservations=new HashMap<>();
    private final Set<Cell> breakingCells = new HashSet<>();
    private final Queue<Runnable> committedBreaks = new ConcurrentLinkedQueue<>();
    private final BukkitTask task;
    private final PlacementPreviews previews;
    private final DecorationMining mining;
    private final Map<UUID, Integer> refundSlots = new HashMap<>();
    private volatile boolean closed;
    private boolean checking;
    public RancorTrophies(JavaPlugin plugin,ItemCatalog items,BiPredicate<Player,Location> zoneEdits)throws Exception {
        this.plugin=plugin;this.items=items;this.zoneEdits=zoneEdits;
        String path="trophies/settings.yml";var file=new File(plugin.getDataFolder(),path);
        if(!file.isFile())plugin.saveResource(path,false);
        config=new YamlConfiguration();config.load(file);
        try(var reader=new java.io.InputStreamReader(Objects.requireNonNull(plugin.getResource(path)),java.nio.charset.StandardCharsets.UTF_8)){
            config.setDefaults(YamlConfiguration.loadConfiguration(reader));
        }
        if(config.getInt("schema-version")!=1 || !items.ids().contains(ITEM))throw new IllegalArgumentException(path+": require schema1 and rancor_skull catalog item");
        for(String key:List.of("space","denied","pending","save-failed"))
            if(!config.isString("text."+key))throw new IllegalArgumentException(path+": missing text."+key);
        journal=new TrophyJournal(plugin.getDataFolder().toPath().resolve("data/trophies.yml"),config.getInt("maximum-records"));
        for(var entry:journal.entries().values())decode(entry); // Validate native item bytes before touching any world.
        Bukkit.getPluginManager().registerEvents(this,plugin);
        Bukkit.getServicesManager().register(RancorTrophies.class,this,plugin,ServicePriority.Normal);
        task=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,2,20);
        previews=new PlacementPreviews(plugin,this::preview);
        mining = new DecorationMining(plugin, this, config.getInt("decoration-break-ticks"),
                config.getInt("machine-break-ticks"));
        for(var world:Bukkit.getWorlds()){for(var chunk:world.getLoadedChunks())cleanChunk(chunk);cleanDisplays(world.getEntities());}
    }
    private EWebCannons cannons;
    void cannons(EWebCannons value) { cannons = value; }
    private FuelStations stations;
    void stations(FuelStations stations) { this.stations = stations; }
    boolean editableAt(Player player, Block block) { return zoneEdits.test(player, block.getLocation()); }
    boolean ready(Entry e) {
        if (e == null || e.phase() != Phase.PLACED || operations.contains(e.id())) return false;
        Block b = loaded(e.cell());
        return b != null && ownsCarrier(b, e);
    }
    boolean cannonCarrier(Entry entry, Block block) {
        var cell = cell(block);
        return entry.cannon() && entry.hasCarrier(cell) && entry.equals(journal.at(cell)) && ownsCarrier(block, entry);
    }
    void updateItem(Entry entry, ItemStack item) {
        try {
            var next = journal.updateItem(entry, Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            var b = loaded(next.cell());
            if (b != null) ensureDisplay(next, b);
        } catch (Exception error) { throw new IllegalStateException("Cannot update placed station item", error); }
    }
    private Material carrier(Entry entry) {
        return entry.height() == 1 ? carrier(stationPart(entry)) : Material.BARRIER;
    }
    private static Material carrier(PreviewBlock type) {
        if (type == StationPart.PIPE) return Material.POLISHED_BLACKSTONE_WALL;
        if (type == StationPart.METAL) return Material.PETRIFIED_OAK_SLAB;
        return Material.BARRIER;
    }
    private static void setCarrier(Block block, Material material, boolean physics) {
        if (material == Material.PETRIFIED_OAK_SLAB) {
            var slab = (Slab) material.createBlockData();
            slab.setType(Slab.Type.DOUBLE);
            block.setBlockData(slab, physics);
        } else {
            block.setType(material, physics);
        }
    }
    private static boolean matchesCarrier(Block block, Material material) {
        return block.getType() == material && (material != Material.PETRIFIED_OAK_SLAB
                || block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.DOUBLE);
    }
    private boolean ownsCarrier(Block block, Entry entry) {
        return owned(block, entry) && matchesCarrier(block, carrier(entry));
    }
    private static boolean legacyCarrier(Block block, Material carrier) {
        return block.getType() == Material.BARRIER && carrier == Material.PETRIFIED_OAK_SLAB
                || block.getType() == Material.STRUCTURE_VOID && carrier == Material.POLISHED_BLACKSTONE_WALL;
    }
    private static boolean showsPreview(PreviewBlock type) {
        return type != null && type != StationPart.PIPE && type != StationPart.METAL;
    }
    StationPart stationPart(Entry entry) {
        var type = stations == null ? previewBlock(decode(entry)) : PreviewBlock.forId(stations.type(entry));
        return type instanceof StationPart part ? part : null;
    }
    public TrophyJournal journal(){return journal;}
    public boolean skull(ItemStack item){return ITEM.equals(items.identify(item));}
    /** Stable catalog IDs plus the native HEAD equipment component, never a display-name match. */
    public boolean helmet(ItemStack item){
        if(!Set.of("beskar_helmet","durasteel_helmet","plastoid_helmet","robes_helmet").contains(Objects.toString(items.identify(item),"")))return false;
        var equipment=item.getData(io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE);
        return equipment!=null&&equipment.slot()==EquipmentSlot.HEAD;
    }
    public boolean sign(ItemStack item){return SignShape.forItem(items.identify(item))!=null;}
    private SignShape shape(ItemStack item){return SignShape.forItem(items.identify(item));}
    private PreviewBlock previewBlock(ItemStack item){return PreviewBlock.forId(items.identify(item));}
    public boolean decoration(ItemStack item){return skull(item)||helmet(item)||sign(item)||previewBlock(item)!=null;}
    private PlacementPlan plan(Player player, ItemStack item, Block site, Face face) {
        var type = previewBlock(item);
        if (type != null) return type.plan(cell(site), BlockFace.valueOf(face.name()), player.getYaw());
        int yaw = switch (face) {
            case NORTH -> 180; case SOUTH -> 0; case EAST -> 270; case WEST -> 90;
            default -> Math.floorMod(Math.round(player.getYaw() / 90) * 90 + 180, 360);
        };
        var shape = shape(item);
        if (shape == null) return new PlacementPlan(cell(site), yaw, face, 1, 1);
        var anchor = face == Face.DOWN ? site.getRelative(0, 1 - shape.height(), 0) : site;
        return new PlacementPlan(cell(anchor), yaw, face, shape.width(), shape.height());
    }

    RayTraceResult aim(Player player) {
        var reach = player.getAttribute(org.bukkit.attribute.Attribute.BLOCK_INTERACTION_RANGE);
        return player.rayTraceBlocks(reach.getValue(), FluidCollisionMode.NEVER);
    }

    private PlacementPreviews.Target preview(Player player) {
        var hand = player.getInventory().getItemInMainHand();
        var type = previewBlock(hand);
        if (type == null) {
            hand = player.getInventory().getItemInOffHand();
            type = previewBlock(hand);
            if (type == null) { previews.reset(player); return null; }
        }
        if (!showsPreview(type)) { previews.reset(player); return null; }
        if (player.isDead() || players.containsKey(player.getUniqueId())
                || !(player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SURVIVAL)) return null;
        var hit = aim(player);
        if (hit == null) { previews.reset(player); return null; }
        if (previews.dismissed(player, cell(hit.getHitBlock()))) return null;
        var site = type.site(hit.getHitBlock(), hit.getHitBlockFace());
        var plan = type.plan(cell(site), hit.getHitBlockFace(), player.getYaw());
        return new PlacementPreviews.Target(plan, type.model(hand), denial(player, site, plan, null) == null);
    }

    private String denial(Player player, Block site, PlacementPlan plan, UUID ownReservation) {
        if (!nearby(player, site)) return "denied";
        if (plan.depth() > 1 && plan.face() != Face.UP) return "support";
        for (var cell : plan.cells()) {
            var reserved = reservations.get(cell);
            var saved = journal.at(cell);
            if (breakingCells.contains(cell) || (reserved != null && !reserved.equals(ownReservation))
                    || (saved != null && !saved.id().equals(ownReservation))) return "busy";
            var block = loaded(cell);
            if (block == null || !clear(block) || plan.depth() > 1 && !block.isEmpty()) return "space";
            if (plan.depth() > 1) {
                if (!NativeTerritoryAccess.mayPlace(player, block.getLocation(), false)) return "territory";
                if (cell.y() == plan.anchor().y()) {
                    if (!supported(block)) return "support";
                    if (!NativeTerritoryAccess.mayPlace(player, block.getRelative(BlockFace.DOWN).getLocation(), false))
                        return "territory";
                }
            } else if (!editableAt(player, block)) return "denied";
        }
        return null;
    }

    private static boolean supported(Block block) {
        return block.getY() > block.getWorld().getMinHeight() && block.getRelative(BlockFace.DOWN).getBlockData()
                .isFaceSturdy(BlockFace.UP, BlockSupport.FULL);
    }

    private boolean helmet(Entry entry){return helmet(decode(entry));}
    ItemStack decode(Entry entry) {
        var item = ItemStack.deserializeBytes(Base64.getDecoder().decode(entry.item()));
        var type = previewBlock(item);
        var sign = shape(item);
        int width = type != null ? type.width() : sign != null ? sign.width() : 1;
        int height = type != null ? type.height() : sign != null ? sign.height() : 1;
        if (!decoration(item) || item.getAmount() != 1 || entry.width() != width || entry.height() != height
                || entry.cannon() != (type == CannonBlock.INSTANCE))
            throw new IllegalArgumentException("Invalid saved decoration: " + entry.id());
        return item;
    }
    private String kind(ItemStack item) {
        var type = previewBlock(item);
        if (type != null) return type.messages();
        return sign(item) ? "sign-text." : helmet(item) ? "helmet-text." : "text.";
    }
    private void tell(Player p,String key,ItemStack item){
        if (p == null || !p.isOnline() || key.equals("busy")) return;
        var message = config.getString(kind(item) + key);
        if (message == null) message = config.getString("text." + key);
        p.sendActionBar(MiniMessage.miniMessage().deserialize(message,
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("item",java.util.Objects.requireNonNull(item.getItemMeta().displayName()))));
    }
    private <T> void io(UUID id,Callable<T> job,BiConsumer<T,Throwable> done){
        if(closed)return;
        writer.execute(()->{T result=null;Throwable error=null;try{result=job.call();}catch(Exception failure){error=failure;}var value=result;var failure=error;
            if(!closed&&plugin.isEnabled())Bukkit.getScheduler().runTask(plugin,()->{if(!closed){if(failure!=null&&reported.add(id))plugin.getLogger().log(java.util.logging.Level.SEVERE,"Trophy custody save failed: "+id,failure);done.accept(value,failure);}});
        });
    }
    static Cell cell(Block b){return new Cell(b.getWorld().getKey().toString(),b.getX(),b.getY(),b.getZ());}
    Block loaded(Cell c){var w=Bukkit.getWorld(NamespacedKey.fromString(c.world()));return w!=null&&c.y()>=w.getMinHeight()&&c.y()<w.getMaxHeight()&&w.isChunkLoaded(c.x()>>4,c.z()>>4)?w.getBlockAt(c.x(),c.y(),c.z()):null;}
    private NamespacedKey marker(Cell c){return new NamespacedKey("mandomc","trophy_"+(c.x()&15)+"_"+c.y()+"_"+(c.z()&15));}
    private boolean owned(Block b,Entry e){return e.id().toString().equals(b.getChunk().getPersistentDataContainer().get(marker(cell(b)),PersistentDataType.STRING));}
    private BoundingBox bounds(Block b){return new BoundingBox(b.getX()+.001,b.getY()+.001,b.getZ()+.001,b.getX()+.999,b.getY()+.999,b.getZ()+.999);}
    private boolean clear(Block b){
        if(!b.isReplaceable() || b.getY()<b.getWorld().getMinHeight() || b.getY()>=b.getWorld().getMaxHeight())return false;
        for(double x:new double[]{.001,.999})for(double z:new double[]{.001,.999})if(!b.getWorld().getWorldBorder().isInside(b.getLocation().add(x,.5,z)))return false;
        return b.getWorld().getNearbyEntities(bounds(b),e->e instanceof LivingEntity || e instanceof Vehicle || e instanceof Hanging).isEmpty();
    }
    private boolean nearby(Player p,Block b){return p!=null&&p.isOnline()&&!p.isDead()&&p.getWorld()==b.getWorld()&&p.getEyeLocation().distanceSquared(b.getLocation().add(.5,.5,.5))<=36
            && (p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.CREATIVE);}
    private Set<String> receipts(Player p){String raw=p.getPersistentDataContainer().get(receipts,PersistentDataType.STRING);return raw==null?new HashSet<>():new HashSet<>(List.of(raw.split("\n")));}
    private void receipts(Player p,Set<String> values){if(values.isEmpty())p.getPersistentDataContainer().remove(receipts);else p.getPersistentDataContainer().set(receipts,PersistentDataType.STRING,String.join("\n",new TreeSet<>(values)));}
    private boolean receipt(Player p,String value){return receipts(p).contains(value);}
    private void addReceipt(Player p,String value){var values=receipts(p);values.add(value);receipts(p,values);}
    private void release(Entry e){operations.remove(e.id());players.remove(e.owner(),e.id());for(var cell:e.cells())reservations.remove(cell,e.id());}
    /** Use the same provisional-block/event/rollback contract as native block placement. */
    private boolean authorizePlace(Player p,Block b,Block against,EquipmentSlot hand,ItemStack item){
        if(!zoneEdits.test(p,b.getLocation()))return false;
        var original=b.getState();boolean allowed;
        checking=true;
        try{setCarrier(b, carrier(previewBlock(item)), false);var event=new BlockPlaceEvent(b,original,against,item.clone(),p,true,hand);Bukkit.getPluginManager().callEvent(event);allowed=!event.isCancelled()&&event.canBuild();}
        finally{original.update(true,false);checking=false;}
        return allowed;
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent event){
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null && cannons != null) {
            var entry = journal.at(cell(event.getClickedBlock()));
            if (entry != null && entry.cannon() && !event.getPlayer().isSneaking()
                    && !decoration(event.getItem()) && !decoration(event.getPlayer().getInventory().getItemInOffHand())
                    && entry.hasCarrier(cell(event.getClickedBlock())) && ready(entry)) {
                if (event.getHand() == EquipmentSlot.OFF_HAND
                        || event.useInteractedBlock() == Event.Result.DENY
                        || cannons.use(event.getPlayer(), entry)) {
                    event.setCancelled(true);
                    return;
                }
            }
            if (cannons.connected(event.getPlayer())) {
                event.setCancelled(true);
                return;
            }
        }
        if(event.getAction()==Action.RIGHT_CLICK_BLOCK && (previewBlock(event.getItem())!=null || skull(event.getItem()) || sign(event.getItem()) || event.getPlayer().isSneaking()&&helmet(event.getItem()))){
            // Never override an earlier region/clan cancellation. Block-place events below are the final authority.
            boolean denied=event.useInteractedBlock()==Event.Result.DENY||event.useItemInHand()==Event.Result.DENY;
            event.setCancelled(true);if(denied)return;
            if(event.getClickedBlock()==null || !Set.of(BlockFace.UP,BlockFace.DOWN,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST).contains(event.getBlockFace()))return;
            var clicked=event.getClickedBlock();
            var type = previewBlock(event.getItem());
            if (type != null) {
                var hit = aim(event.getPlayer());
                if (hit == null || !clicked.equals(hit.getHitBlock()) || hit.getHitBlockFace() != event.getBlockFace()
                        || showsPreview(type) && previews.dismissed(event.getPlayer(), cell(clicked))) return;
                if (event.getHand() == EquipmentSlot.OFF_HAND && previewBlock(event.getPlayer().getInventory().getItemInMainHand()) != null) return;
            }
            var site = type != null ? type.site(clicked,event.getBlockFace())
                    : clicked.isReplaceable()?clicked:clicked.getRelative(event.getBlockFace());
            place(event.getPlayer(),site,event.getHand(),Face.valueOf(event.getBlockFace().name()),clicked);
        }
    }

    public void place(Player player,Block site,EquipmentSlot hand){place(player,site,hand,Face.UP,site.getRelative(BlockFace.DOWN));}
    public void place(Player player,Block site,EquipmentSlot hand,Face face,Block against){
        if(hand==null)return;
        var held=player.getInventory().getItem(hand);if(!decoration(held))return;
        ItemStack messageKind=held.clone();
        if(closed||players.containsKey(player.getUniqueId())||cannons != null && cannons.connected(player))return;
        var plan = plan(player, held, site, face);
        String denial = denial(player, site, plan, null);
        if (denial != null) { tell(player, denial, messageKind); return; }
        if (stations != null && !stations.mayPlace(player, site, held)) return;
        var stack=held.asOne();
        var entry=new Entry(UUID.randomUUID(),player.getUniqueId(),plan.anchor(),plan.yaw(),plan.face(),
                Base64.getEncoder().encodeToString(stack.serializeAsBytes()),Phase.PREPARED,plan.width(),plan.height(),plan.depth());
        boolean previewable = previewBlock(stack) != null;
        int sourceSlot = hand == EquipmentSlot.OFF_HAND ? 40 : player.getInventory().getHeldItemSlot();
        if (previewable) previews.clear(player);
        operations.add(entry.id());players.put(player.getUniqueId(),entry.id());for(var cell:entry.cells())reservations.put(cell,entry.id());
        io(entry.id(),()->{journal.reserve(entry);return null;},(v,error)->{
            if(error!=null){release(entry);tell(player,"save-failed",messageKind);return;}
            var current=player.getInventory().getItem(hand);
            if(!decoration(current)||!current.isSimilar(stack)||denial(player,site,plan,entry.id())!=null
                    || hand==EquipmentSlot.HAND && player.getInventory().getHeldItemSlot()!=sourceSlot
                    || stations != null && !stations.mayPlace(player,site,stack)
                    || previewable && !authorizePlace(player,entry,against,hand,stack)){abort(entry);tell(player,"denied",messageKind);return;}
            var remaining=current.clone();remaining.subtract(1);player.getInventory().setItem(hand,remaining.isEmpty()?null:remaining);addReceipt(player,entry.placeReceipt());
            try{player.saveData();}catch(RuntimeException failure){release(entry);tell(player,"save-failed",messageKind);plugin.getLogger().log(java.util.logging.Level.SEVERE,"Trophy player snapshot failed; prepared custody retained",failure);return;}
            var placed=entry.placed();
            io(entry.id(),()->{journal.replace(entry,placed);return null;},(ignored,problem)->{
                if(problem!=null){release(entry);tell(player,"save-failed",messageKind);return;}
                if(denial(player,site,plan,entry.id())!=null||!previewable&&!authorizePlace(player,entry,against,hand,stack)){
                    if (previewable) refundSlots.put(entry.id(), sourceSlot);
                    release(entry);returning(placed,player.getUniqueId());return;
                }
                if (showsPreview(previewBlock(stack))) previews.placed(player, cell(against), plan);
                var anchor = Objects.requireNonNull(loaded(placed.cell()));
                install(placed, anchor);
                var sound = soundData(anchor).getSoundGroup();
                anchor.getWorld().playSound(anchor.getLocation(), sound.getPlaceSound(), SoundCategory.BLOCKS,
                        sound.getVolume(), sound.getPitch());
                release(entry);prune(player);
            });
        });
    }
    private void abort(Entry entry){io(entry.id(),()->{journal.remove(entry);return null;},(v,error)->{release(entry);if(error!=null)tell(Bukkit.getPlayer(entry.owner()),"save-failed",decode(entry));});}
    private boolean editable(Player player,Entry entry){return entry.cells().stream().allMatch(c->{var b=loaded(c);return b!=null&&zoneEdits.test(player,b.getLocation());});}
    private boolean authorizePlace(Player player,Entry entry,Block against,EquipmentSlot hand,ItemStack item){
        for(var cell:entry.cells()){var b=loaded(cell);if(b==null||!authorizePlace(player,b,against,hand,item))return false;}
        return true;
    }
    private void install(Entry entry,Block anchor){
        for(var cell:entry.cells()){
            if (!entry.hasCarrier(cell)) continue;
            var b=Objects.requireNonNull(loaded(cell));
            var material = carrier(entry);
            setCarrier(b, material, material != Material.BARRIER);
            b.getChunk().getPersistentDataContainer().set(marker(cell),PersistentDataType.STRING,entry.id().toString());
        }
        ensureDisplay(entry,anchor);
        if (stations != null) stations.refreshAdjacentPipes(anchor);
    }
    private void ensureDisplay(Entry entry,Block b){
        var material = carrier(entry);
        if (material == Material.POLISHED_BLACKSTONE_WALL) {
            if (stations != null) stations.shapePipe(b);
            return;
        }
        if (material == Material.PETRIFIED_OAK_SLAB) return;
        if (entry.cannon()) ensureHead(entry, b);
        var matching = displays(entry, b);
        if(matching.stream().anyMatch(ItemDisplay.class::isInstance)){boolean keep=false;for(var e:matching){if(e instanceof ItemDisplay display&&!keep){configureDisplay(entry,b,display);keep=true;}else e.remove();}return;}
        matching.forEach(Entity::remove);
        b.getWorld().spawn(poseLocation(entry,b),ItemDisplay.class,display->{
            display.getPersistentDataContainer().set(DISPLAY,PersistentDataType.STRING,entry.id().toString());
            display.setItemStack(decode(entry));configureDisplay(entry,b,display);
            display.setPersistent(true);display.setInvulnerable(true);display.setGravity(false);display.setShadowRadius(0);display.setViewRange(1);display.setDisplayWidth(entry.width()+1);display.setDisplayHeight(entry.height()*2);
        });
    }
    private Location poseLocation(Entry entry,Block b){
        var location=b.getLocation().add(.5,.5,.5);
        if(previewBlock(decode(entry))!=null)return entry.plan().center(b.getWorld());
        if(sign(decode(entry))){location.setYaw(entry.yaw());return location;}
        double inset=helmet(entry)?.25:.0625;
        switch(entry.face()){
            case UP->location.add(0,-inset,0);
            case DOWN->location.add(0,inset,0);
            case NORTH->location.add(0,0,inset);
            case SOUTH->location.add(0,0,-inset);
            case EAST->location.add(-inset,0,0);
            case WEST->location.add(inset,0,0);
        }
        location.setYaw(entry.yaw());location.setPitch(entry.face()==Face.DOWN?90:0);return location;
    }
    private void configureDisplay(Entry entry,Block b,ItemDisplay display){
        var location=poseLocation(entry,b);
        if(display.getLocation().distanceSquared(location)>1e-8 || display.getYaw()!=location.getYaw() || display.getPitch()!=location.getPitch())display.teleport(location);
        var item = decode(entry);
        var type = previewBlock(item);
        if (type != null) {
            display.setItemStack(PlacementPreviews.visual(entry.cannon() ? CannonBlock.BASE : type.model(item)));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            return;
        }
        display.setItemStack(item);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        // Center the original head's Y=0..14 geometry before rotating onto a wall/ceiling.
        display.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0,sign(decode(entry))?shape(decode(entry)).verticalOffset():helmet(entry)?0:.0625f,0),new org.joml.Quaternionf(),new org.joml.Vector3f(sign(decode(entry))?shape(decode(entry)).modelScale():"robes_helmet".equals(items.identify(decode(entry)))?.5f:1),new org.joml.Quaternionf()));
    }
    private List<Entity> displays(Entry entry, Block anchor) { return displays(entry, anchor, DISPLAY); }

    private List<Entity> displays(Entry entry, Block anchor, NamespacedKey role) {
        return anchor.getWorld().getNearbyEntities(anchor.getLocation().add(.5,.5,.5),1,1,1).stream()
                .filter(e -> entry.id().toString().equals(e.getPersistentDataContainer().get(role,PersistentDataType.STRING)))
                .toList();
    }

    ItemDisplay cannonHead(Entry entry) {
        var id = heads.get(entry.id());
        if (id != null && Bukkit.getEntity(id) instanceof ItemDisplay display && display.isValid()) return display;
        var anchor = loaded(entry.cell());
        return entry.cannon() && ready(entry) && anchor != null ? ensureHead(entry, anchor) : null;
    }

    private ItemDisplay ensureHead(Entry entry, Block anchor) {
        ItemDisplay head = null;
        for (var entity : displays(entry, anchor, HEAD_DISPLAY)) {
            if (head == null && entity instanceof ItemDisplay display) head = display;
            else entity.remove();
        }
        var pivot = entry.plan().center(anchor.getWorld()).add(0, .112, 0);
        if (head == null) {
            pivot.setYaw(entry.yaw());
            head = anchor.getWorld().spawn(pivot, ItemDisplay.class, display -> {
                display.getPersistentDataContainer().set(HEAD_DISPLAY, PersistentDataType.STRING, entry.id().toString());
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                display.setItemStack(PlacementPreviews.visual(CannonBlock.HEAD));
                display.setPersistent(true);
                display.setInvulnerable(true);
                display.setGravity(false);
                display.setShadowRadius(0);
                display.setViewRange(1);
                display.setDisplayWidth(4);
                display.setDisplayHeight(4);
                display.setTeleportDuration(1);
            });
        } else if (head.getLocation().distanceSquared(pivot) > 1e-8) {
            pivot.setYaw(head.getYaw());
            pivot.setPitch(head.getPitch());
            head.teleport(pivot);
        }
        heads.put(entry.id(), head.getUniqueId());
        if (cannons != null) cannons.integrity().show(entry, head, true);
        return head;
    }
    boolean mayBreak(Player player, Entry entry, Block clicked) {
        return ready(entry) && (!entry.cannon() || player.getInventory().getItemInMainHand().isEmpty())
                && (cannons == null || !cannons.connected(player) && !cannons.occupied(entry.id()))
                && nearby(player, clicked) && ownsCarrier(clicked, entry) && editable(player, entry)
                && (stations == null || stations.mayRecover(player, entry));
    }
    public void breakTrophy(Player player, Entry entry) {
        for (var cell : entry.cells()) {
            if (!entry.hasCarrier(cell)) continue;
            var block = loaded(cell);
            if (block != null && nearby(player, block)) {
                finishMining(player, entry, block, null);
                return;
            }
        }
    }
    void finishMining(Player player, Entry entry, Block clicked, BlockBreakEvent nativeBreak) {
        var current = journal.at(cell(clicked));
        if (current == null || !current.id().equals(entry.id()) || !mayBreak(player, current, clicked)) return;
        boolean dropItems = nativeBreak == null || nativeBreak.isDropItems();
        for (var cell : current.cells()) {
            if (!current.hasCarrier(cell)) continue;
            var part = loaded(cell);
            if (part == null || !ownsCarrier(part, current)) return;
            if (nativeBreak != null && part.equals(clicked)) continue;
            var event = new BlockBreakEvent(part, player);
            checking = true;
            try { Bukkit.getPluginManager().callEvent(event); }
            finally { checking = false; }
            if (event.isCancelled()) return;
            dropItems &= event.isDropItems();
        }
        var world = clicked.getWorld();
        var dropAt = clicked.getLocation().add(.5, .5, .5);
        var stack = dropItems && Boolean.TRUE.equals(world.getGameRuleValue(GameRules.BLOCK_DROPS))
                ? breakDrop(current) : null;
        var tool = player.getInventory().getItemInMainHand().clone();
        int slot = player.getInventory().getHeldItemSlot();
        var particles = soundData(clicked);
        var footprint = current.cells();
        operations.add(current.id());
        breakingCells.addAll(footprint);
        Runnable finish = () -> {
            removeWorld(current);
            release(current);
            breakingCells.removeAll(footprint);
            if (stack != null) world.dropItemNaturally(dropAt, stack);
            world.playEffect(clicked.getLocation(), Effect.STEP_SOUND, particles);
            var hand = player.getInventory().getItem(slot);
            if (player.isOnline() && player.getGameMode() == GameMode.SURVIVAL && tool.equals(hand)
                    && Tag.ITEMS_PICKAXES.isTagged(tool.getType())) {
                player.getInventory().setItem(slot, hand.damage(1, player));
            }
        };
        io(current.id(), () -> {
            journal.breakPlaced(current);
            committedBreaks.add(finish);
            return null;
        }, (ignored, error) -> {
            if (error == null) {
                finishCommittedBreaks();
            } else {
                release(current);
                breakingCells.removeAll(footprint);
                tell(player, "save-failed", decode(current));
            }
        });
    }
    private void finishCommittedBreaks() {
        // Also drain after the writer stops so a clean shutdown completes accepted breaks.
        Runnable finish;
        while ((finish = committedBreaks.poll()) != null) finish.run();
    }
    private ItemStack breakDrop(Entry entry) {
        if (entry.cannon() && cannons != null) {
            var damaged = cannons.integrity().packedDamage(entry);
            if (damaged != null) return damaged;
        }
        return recoveredItem(entry);
    }
    static org.bukkit.block.data.BlockData soundData(Block block) {
        return block.getType() == Material.BARRIER ? Material.STONE.createBlockData() : block.getBlockData();
    }
    private void returning(Entry entry, UUID recipient) {
        if (operations.contains(entry.id())) return;
        String packed = cannons != null && entry.cannon() && entry.phase() == Phase.PLACED
                ? cannons.integrity().packed(entry) : null;
        operations.add(entry.id());
        io(entry.id(),()->{
            if (packed != null) return journal.returnCannon(entry, recipient, packed);
            var next = entry.returning(recipient);
            journal.replace(entry,next);
            return next;
        },(next,error)->{
            release(entry);
            if (error == null) {
                removeWorld(next);
                deliver(next);
            } else tell(Bukkit.getPlayer(recipient),"save-failed",decode(entry));
        });
    }
    /** Persist a final loss before touching the world. A replay clears this placement without awarding an item. */
    boolean destroyCannon(Entry entry, Runnable burst) {
        if (!entry.cannon() || !ready(entry) || !entry.equals(journal.entries().get(entry.id()))) return false;
        operations.add(entry.id());
        var lost = entry.destroyed();
        io(entry.id(), () -> { journal.replace(entry, lost); return null; }, (ignored, error) -> {
            release(entry);
            if (error == null) {
                removeWorld(lost);
                try { burst.run(); }
                finally { retireDestroyed(lost); }
            }
        });
        return true;
    }
    private void retireDestroyed(Entry entry) {
        operations.add(entry.id());
        io(entry.id(), () -> { journal.remove(entry); return null; }, (ignored, error) -> release(entry));
    }
    private void clearCarrier(Block b, Entry entry) {
        Material material = b.getType();
        if (material != Material.POLISHED_BLACKSTONE_WALL && material != Material.STRUCTURE_VOID
                && material != Material.BARRIER && !matchesCarrier(b, Material.PETRIFIED_OAK_SLAB)) return;
        if (entry != null && !matchesCarrier(b, carrier(entry)) && !legacyCarrier(b, carrier(entry))) return;
        b.setType(Material.AIR, material != Material.BARRIER);
    }
    private void removeWorld(Entry entry){
        heads.remove(entry.id());
        for(var cell:entry.cells()){
            if (!entry.hasCarrier(cell)) continue;
            var b=loaded(cell);if(b==null)continue;
            if(owned(b,entry)){clearCarrier(b,entry);b.getChunk().getPersistentDataContainer().remove(marker(cell));}
        }
        var b=loaded(entry.cell());if(b==null)return;
        if (entry.cannon()) EWebIntegrity.clear(entry, b.getChunk());
        if (stations != null) stations.refreshAdjacentPipes(b);
        displays(entry, b).forEach(Entity::remove);
        if (entry.cannon()) displays(entry, b, HEAD_DISPLAY).forEach(Entity::remove);
    }
    private void deliver(Entry entry){
        if(entry.cells().stream().anyMatch(c->{var b=loaded(c);return b!=null&&owned(b,entry);})||operations.contains(entry.id()))return; // RETURNING anchors in unloaded chunks are inert and cleaned on load.
        var player=Bukkit.getPlayer(entry.owner());if(player==null||!player.isOnline()||player.isDead())return;
        if(!receipt(player,entry.returnReceipt())){
            var stack = recoveredItem(entry);
            Integer slot=refundSlots.remove(entry.id());
            var previous=slot==null?null:player.getInventory().getItem(slot);
            if(slot!=null&&(previous==null||previous.isEmpty()))player.getInventory().setItem(slot,stack);
            else if(slot!=null&&previous.isSimilar(stack)&&previous.getAmount()<previous.getMaxStackSize())previous.add(1);
            else if(fits(player,stack))player.getInventory().addItem(stack);
            else {tell(player,"pending",stack);return;}
            addReceipt(player,entry.returnReceipt());
            try{player.saveData();}catch(RuntimeException failure){plugin.getLogger().log(java.util.logging.Level.SEVERE,"Trophy return snapshot failed; receipt retained",failure);return;}
        }else{
            // A prior save may have thrown after the in-memory receipt was installed. Re-save it before retiring custody.
            try{player.saveData();}catch(RuntimeException failure){return;}
        }
        operations.add(entry.id());
        io(entry.id(),()->{journal.remove(entry);return null;},(v,error)->{release(entry);if(error==null)prune(player);});
    }
    private ItemStack recoveredItem(Entry entry) {
        var stack = decode(entry);
        if (RhydoniumBarrel.ITEM.equals(items.identify(stack))) RhydoniumBarrel.fill(stack, RhydoniumBarrel.units(stack));
        return stack;
    }
    private boolean fits(Player player,ItemStack item){for(var slot:player.getInventory().getStorageContents())if(slot==null||slot.isEmpty()||slot.isSimilar(item)&&slot.getAmount()<slot.getMaxStackSize())return true;return false;}
    private void prune(Player player){var values=receipts(player);values.removeIf(value->{for(var e:journal.entries().values())if(e.owner().equals(player.getUniqueId())&&(e.phase()==Phase.PREPARED&&value.equals(e.placeReceipt())||e.phase()==Phase.RETURNING&&value.equals(e.returnReceipt())))return false;return true;});receipts(player,values);}
    public void recover(Player player){
        for(var e:List.copyOf(journal.entries().values()))if(e.owner().equals(player.getUniqueId())&&!operations.contains(e.id())){
            if(e.phase()==Phase.PREPARED){
                if(receipt(player,e.placeReceipt())){try{player.saveData();}catch(RuntimeException failure){continue;}returning(e,e.owner());}
                else{operations.add(e.id());abort(e);}
            }else if(e.phase()==Phase.RETURNING){removeWorld(e);deliver(e);}
        }
        prune(player);
    }
    private void tick(){
        if(closed)return;
        for(var e:List.copyOf(journal.entries().values()))if(!operations.contains(e.id())){
            if (e.phase() == Phase.DESTROYED) { removeWorld(e); retireDestroyed(e); continue; }
            if(e.phase()==Phase.RETURNING){removeWorld(e);deliver(e);continue;}
            var b=loaded(e.cell());if(b==null)continue;
            if(e.phase()==Phase.PLACED){
                migrateCarrier(b, e);
                // An absent/replaced anchor is returned, never blindly rebuilt over a reset or another player's blocks.
                if(e.cells().stream().anyMatch(c -> obstructed(e, c)))returning(e,e.owner());else ensureDisplay(e,b);
            }
        }
        var owners=new HashSet<UUID>();for(var e:journal.entries().values())if(e.phase()==Phase.PREPARED)owners.add(e.owner());
        for(var id:owners){var p=Bukkit.getPlayer(id);if(p!=null&&p.isOnline()&&!p.isDead())recover(p);}
    }
    private boolean obstructed(Entry entry, Cell cell) {
        var block = loaded(cell);
        if (block == null) return false;
        if (entry.cannon() && cell.y() == entry.cell().y() && !supported(block)) return true;
        return entry.hasCarrier(cell) ? !ownsCarrier(block, entry) : !block.isEmpty();
    }

    private void cleanDisplays(List<Entity> entities) {
        for (var entity : entities) {
            var pdc = entity.getPersistentDataContainer();
            String head = pdc.get(HEAD_DISPLAY, PersistentDataType.STRING);
            String id = head == null ? pdc.get(DISPLAY, PersistentDataType.STRING) : head;
            if (id == null) continue;
            Entry entry = null;
            try { entry = journal.entries().get(UUID.fromString(id)); }
            catch (IllegalArgumentException ignored) { }
            if (entry == null || entry.phase() != Phase.PLACED || !cell(entity.getLocation().getBlock()).equals(entry.cell())
                    || carrier(entry) != Material.BARRIER || head != null && !entry.cannon()) entity.remove();
        }
    }

    @EventHandler public void unload(EntitiesUnloadEvent event) {
        for (var entity : event.getEntities()) {
            var id = entity.getPersistentDataContainer().get(HEAD_DISPLAY, PersistentDataType.STRING);
            if (id != null) {
                try { heads.remove(UUID.fromString(id), entity.getUniqueId()); }
                catch (IllegalArgumentException ignored) { }
            }
        }
    }
    private void migrateCarrier(Block block, Entry entry) {
        var material = carrier(entry);
        if (owned(block, entry) && legacyCarrier(block, material)) {
            setCarrier(block, material, true);
            if (material == Material.PETRIFIED_OAK_SLAB) displays(entry, block).forEach(Entity::remove);
        }
    }
    private void cleanChunk(Chunk chunk){
        var pdc=chunk.getPersistentDataContainer();
        EWebIntegrity.clean(chunk, journal);
        for(var key:List.copyOf(pdc.getKeys()))if(key.getNamespace().equals("mandomc")&&key.getKey().startsWith("trophy_")){
            String raw=pdc.get(key,PersistentDataType.STRING);if(raw==null)continue;Entry e;try{e=journal.entries().get(UUID.fromString(raw));}catch(IllegalArgumentException invalid){continue;}
            String[] part=key.getKey().split("_");if(part.length!=4)continue;
            try{var b=chunk.getWorld().getBlockAt((chunk.getX()<<4)+Integer.parseInt(part[1]),Integer.parseInt(part[2]),(chunk.getZ()<<4)+Integer.parseInt(part[3]));
                if(e==null||e.phase()!=Phase.PLACED||!e.cells().contains(cell(b))){clearCarrier(b,e);pdc.remove(key);}
                else if (e.cell().equals(cell(b))) migrateCarrier(b, e);
            }catch(NumberFormatException invalid){plugin.getLogger().warning("Invalid trophy chunk marker: "+key);}
        }
    }
    @EventHandler public void chunk(ChunkLoadEvent e){cleanChunk(e.getChunk());}
    @EventHandler public void loaded(EntitiesLoadEvent e){cleanDisplays(e.getEntities());}
    @EventHandler public void join(PlayerJoinEvent e){Bukkit.getScheduler().runTask(plugin,()->recover(e.getPlayer()));}
    @EventHandler public void closeInventory(InventoryCloseEvent e){if(e.getPlayer() instanceof Player p)Bukkit.getScheduler().runTask(plugin,()->recover(p));}
    private boolean protectedBlock(Block b){
        var cell = cell(b);
        var here = journal.at(cell);
        return breakingCells.contains(cell) || here != null && here.phase() == Phase.PLACED;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void placeFallback(BlockPlaceEvent e){if(!checking&&(decoration(e.getItemInHand())||protectedBlock(e.getBlock())))e.setCancelled(true);}
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void breakBlock(BlockBreakEvent event) {
        var block = event.getBlock();
        var cell = cell(block);
        if (checking || !protectedBlock(block)) return;
        event.setCancelled(true); // Keep Paper from breaking the carrier or dropping its vanilla item.
        if (breakingCells.contains(cell)) return;
        var entry = journal.at(cell);
        if (entry == null || entry.phase() != Phase.PLACED) return;
        if (DecorationMining.canUse(event.getPlayer(), stationPart(entry))
                && (block.getType() != Material.BARRIER || event.getPlayer().getGameMode() == GameMode.CREATIVE)) {
            finishMining(event.getPlayer(), entry, block, event);
        }
    }
    private boolean blastProtected(Block block) {
        if (protectedBlock(block)) return true;
        if (block.getY() + 1 >= block.getWorld().getMaxHeight()) return false;
        var above = journal.at(cell(block.getRelative(BlockFace.UP)));
        return above != null && above.phase() == Phase.PLACED && above.cannon()
                && above.cell().y() == block.getY() + 1;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void entityExplosion(EntityExplodeEvent e){e.blockList().removeIf(this::blastProtected);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void blockExplosion(BlockExplodeEvent e){e.blockList().removeIf(this::blastProtected);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void piston(BlockPistonExtendEvent e){if(e.getBlocks().stream().anyMatch(b->protectedBlock(b)||protectedBlock(b.getRelative(e.getDirection()))))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void piston(BlockPistonRetractEvent e){if(e.getBlocks().stream().anyMatch(b->protectedBlock(b)||protectedBlock(b.getRelative(e.getDirection()))))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void burn(BlockBurnEvent e){if(protectedBlock(e.getBlock()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void fade(BlockFadeEvent e){if(protectedBlock(e.getBlock()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void entityChange(EntityChangeBlockEvent e){if(protectedBlock(e.getBlock()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void dispense(BlockDispenseEvent e){if(skull(e.getItem())||sign(e.getItem())||previewBlock(e.getItem())==CannonBlock.INSTANCE)e.setCancelled(true);}
    @EventHandler(priority=EventPriority.LOWEST) public void disable(PluginDisableEvent e){if(e.getPlugin()==plugin)close();}
    @Override public void close() {
        if (closed) return;
        closed = true;
        mining.close();
        previews.close();
        task.cancel();
        HandlerList.unregisterAll(this);
        Bukkit.getServicesManager().unregister(RancorTrophies.class, this);
        writer.shutdown();
        try {
            if (!writer.awaitTermination(20, TimeUnit.SECONDS))
                plugin.getLogger().severe("Trophy custody writer did not drain before shutdown");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        finishCommittedBreaks();
    }
}
