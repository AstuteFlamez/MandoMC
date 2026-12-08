package net.mandomc.gameplay.clans;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.zip.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;

/** Pristine chunk terrain, captured before the first player edit or claim, never seed-regenerated.
 * Snapshot compression and atomic persistence use the shared IO worker. Only loaded chunks animate.
 * No inventories are copied: restoration cannot replenish looted containers.
 */
public final class LandRestoration implements AutoCloseable, org.bukkit.event.Listener {
    private static final class Land {
        final ClanState.Chunk chunk;
        final int minY, maxY;
        String[] blocks;
        boolean loading;
        final BitSet staff = new BitSet();
        long due;
        int cursor;
        boolean ready;
        boolean forced;
        Land(ClanState.Chunk chunk, int minY, int maxY, String[] blocks, long due) {
            this.chunk=chunk; this.minY=minY; this.maxY=maxY; this.blocks=blocks; this.due=due;
        }
    }
    private final JavaPlugin plugin;
    private final ExecutorService io;
    private final Path folder;
    private final OreTerrainOverlay ores;
    private final Set<Land> abandoned = new LinkedHashSet<>();
    private final int budget;
    private final Set<ClanState.Chunk> oreQueue = new LinkedHashSet<>();
    private boolean oreReading;
    private final NeuraniumVeins populator = new NeuraniumVeins();
    private void registerOreWorld(World world) {
        if (world.getKey().toString().equals("minecraft:tatooine_review") && !world.getPopulators().contains(populator))
            world.getPopulators().add(populator);
    }
    @org.bukkit.event.EventHandler public void worldLoad(org.bukkit.event.world.WorldInitEvent event) {
        registerOreWorld(event.getWorld());
    }
    private static final NamespacedKey VEIN = new NamespacedKey("mandomc", "neuranium_vein_v1");
    private final Predicate<ClanState.Chunk> claimed;
    private final Map<ClanState.Chunk,Land> lands = new LinkedHashMap<>();
    private final BukkitTask task;
    private Set<ClanState.Chunk> preparedScope = Set.of();
    private boolean failed;
    private volatile boolean closed;


    public LandRestoration(JavaPlugin plugin, ExecutorService io, int budget,
                           Predicate<ClanState.Chunk> claimed) throws Exception {
        this.plugin=plugin; this.io=io; this.budget=budget; this.claimed=claimed;
        folder=plugin.getDataFolder().toPath().resolve("data/land-baselines");
        var data=plugin.getDataFolder().toPath().resolve("data");
        var oreTerrain=data.resolve("planet-ore-terrain.yml");
        ores=new OreTerrainOverlay(Files.exists(oreTerrain)?oreTerrain:data.resolve("coal-terrain.yml"));
        if (Files.exists(folder)) try (var paths=Files.list(folder)) {
            for (Path path:paths.filter(p->p.toString().endsWith(".gz")).toList()) {
                Land land=read(path,false);
                Path metadata=path.resolveSibling(path.getFileName()+".meta");
                if(Files.exists(metadata)) {
                    var lines=Files.readString(metadata).split("\\n",-1);
                    land.due=Long.parseLong(lines[0]);land.cursor=Integer.parseInt(lines[1]);
                    if(land.cursor<0||land.cursor>=(land.maxY-land.minY)*256)throw new IOException("Invalid restore cursor");
                    land.staff.or(BitSet.valueOf(Base64.getDecoder().decode(lines[2])));
                    land.forced=lines.length>3&&Boolean.parseBoolean(lines[3]);
                }
                if (land.forced) {
                    abandoned.add(land);
                } else if (land.due != 0 || land.cursor != 0) {
                    // Retire old wilderness deadlines, including partially applied resets.
                    land.due = 0;
                    land.cursor = 0;
                    checkpoint(land);
                }
                land.ready=true; lands.put(land.chunk,land);
            }
        }
        Bukkit.getPluginManager().registerEvents(this,plugin);
        Bukkit.getWorlds().forEach(this::registerOreWorld);
        for (var world : Bukkit.getWorlds()) for (var chunk : world.getLoadedChunks()) queueOre(chunk);
        task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            try{tick();}catch(RuntimeException error){failed=true;failure(error);}
        },5,5);
    }
    @org.bukkit.event.EventHandler public void oreLoad(org.bukkit.event.world.ChunkLoadEvent event) {
        queueOre(event.getChunk());
    }
    private void queueOre(org.bukkit.Chunk chunk) {
        var key = new ClanState.Chunk(chunk.getWorld().getKey().toString(), chunk.getX(), chunk.getZ());
        if (NeuraniumVeins.eligible(key) && !chunk.getPersistentDataContainer().has(VEIN) && lands.containsKey(key))
            oreQueue.add(key);
    }
    public boolean originalGround(Block block) {
        var key = chunk(block);
        var land = lands.get(key);
        if (land == null || !land.ready) return false;
        try {
            var original = read(path(key),true);
            int i = (block.getY() - original.minY)*256 + (block.getZ()&15)*16 + (block.getX()&15);
            return i >= 0 && i < original.blocks.length && !land.staff.get(i)
                    && original.blocks[i].equals(block.getBlockData().getAsString());
        } catch (Exception error) { failure(error); return false; }
    }
    private void advanceOre() {
        if (oreReading || oreQueue.isEmpty()) return;
        var it = oreQueue.iterator(); var key = it.next(); it.remove();
        World world = Bukkit.getWorld(NamespacedKey.fromString(key.world()));
        if (world == null || !world.isChunkLoaded(key.x(),key.z()) || claimed.test(key)) return;
        var center = world.getBlockAt(key.x()*16+8,world.getSeaLevel(),key.z()*16+8);
        var territory = net.mandomc.integrations.regions.NativeTerritoryAccess.current();
        if (territory == null || !territory.edits(center.getLocation())) return;
        oreReading = true;
        io.execute(() -> {
            try {
                var base = read(path(key), true);
                var cells = NeuraniumVeins.select(key, base.minY, base.blocks);
                if (closed) return;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    oreReading = false;
                    if (closed || !world.isChunkLoaded(key.x(),key.z()) || claimed.test(key) || restoring(key)) return;
                    var chunk = world.getChunkAt(key.x(),key.z());
                    if (chunk.getPersistentDataContainer().has(VEIN)) return;
                    for (var cell : cells) {
                        int i = cell.index();
                        var block = world.getBlockAt(key.x()*16+(i&15),base.minY+i/256,key.z()*16+(i>>4&15));
                        if (!lands.get(key).staff.get(i) && block.getType() == cell.before()) block.setType(cell.ore(),false);
                    }
                    chunk.getPersistentDataContainer().set(VEIN,org.bukkit.persistence.PersistentDataType.BYTE,(byte)1);
                });
            } catch (Exception e) { failure(e); }
        });
    }
    public static ClanState.Chunk chunk(Block block) {
        return new ClanState.Chunk(block.getWorld().getKey().toString(),block.getX()>>4,block.getZ()>>4);
    }
    public static ClanState.Chunk chunk(Location l) {
        return new ClanState.Chunk(l.getWorld().getKey().toString(),l.getBlockX()>>4,l.getBlockZ()>>4);
    }
    private Path path(ClanState.Chunk c) {
        return folder.resolve(c.world().replace(':','_').replace('/','_')+"_"+c.x()+"_"+c.z()+".gz");
    }
    /** Player actions only use durable originals; they never sample or refresh the world. */
    public boolean prepare(World world, int x, int z) {
        return ready(new ClanState.Chunk(world.getKey().toString(),x,z));
    }
    public boolean prepare(World world, int x, int z, Map<Integer,String> originals) {
        return prepare(world,x,z);
    }
    public void preparedScope(Set<ClanState.Chunk> chunks) {
        // Adjacent terrain coordinates form long probe chains in Set.copyOf's flat table.
        preparedScope = Collections.unmodifiableSet(new HashSet<>(chunks));
    }
    public boolean supported(ClanState.Chunk chunk) { return preparedScope.contains(chunk); }
    public boolean failed() { return failed; }
    public Path baselinePath(ClanState.Chunk chunk) { return path(chunk); }
    /** Explicit batch preparation only. Caller must have loaded an existing chunk without generation. */
    public boolean capture(World world, int x, int z) {
        var key=new ClanState.Chunk(world.getKey().toString(),x,z);
        var old=lands.get(key);
        if (failed) return false;
        if (old!=null) return old.ready && old.cursor==0 && !old.forced;
        if (!preparedScope.contains(key) || !world.isChunkLoaded(x,z)) return false;
        var snapshot=world.getChunkAt(x,z).getChunkSnapshot(true,false,false);
        int min=world.getMinHeight(), max=world.getMaxHeight();
        // ChunkSnapshot is safe to read on the worker; no live world access occurs there.
        var land=new Land(key,min,max,new String[(max-min)*256],0);
        lands.put(key,land);
        io.execute(()->{
            try {
                var palette=new HashMap<String,String>();
                for(int y=min;y<max;y++) for(int z1=0;z1<16;z1++) for(int x1=0;x1<16;x1++) {
                    String data=snapshot.getBlockData(x1,y,z1).getAsString();
                    land.blocks[(y-min)*256+z1*16+x1]=palette.computeIfAbsent(data,k->k);
                }
                write(land,0,0,new BitSet());
                if(!closed&&plugin.isEnabled())Bukkit.getScheduler().runTask(plugin,()->{land.blocks=null;land.ready=true;});
            } catch(Exception error) { failure(error); }
        });
        return false;
    }
    public boolean ready(ClanState.Chunk chunk) {
        var land=lands.get(chunk); return !failed && land!=null && land.ready && land.cursor==0 && !land.forced;
    }
    public boolean restoring(ClanState.Chunk chunk) {
        var land=lands.get(chunk); return land!=null && (land.cursor>0||land.forced);
    }
    public boolean hasBaseline(ClanState.Chunk chunk) { return lands.containsKey(chunk); }
    public void restoreAbandoned(ClanState.Chunk chunk) {
        var land = lands.get(chunk);
        if (land == null) throw new IllegalStateException("Missing land baseline for " + chunk);
        land.forced = true;
        land.due = System.currentTimeMillis();
        abandoned.add(land);
        checkpoint(land);
    }
    public void staffEdit(Block block) {
        var land=lands.get(chunk(block)); if(land==null)return;
        land.staff.set((block.getY()-land.minY)*256+(block.getZ()&15)*16+(block.getX()&15));
        checkpoint(land);
    }
    private void checkpoint(Land land) {
        String metadata=land.due+"\n"+land.cursor+"\n"+Base64.getEncoder().encodeToString(land.staff.toByteArray())+"\n"+land.forced+"\n";
        Path target=path(land.chunk).resolveSibling(path(land.chunk).getFileName()+".meta");
        io.execute(()->{try {net.mandomc.config.AtomicData.write(target,metadata);}catch(Exception e){failure(e);}});
    }
    private void failure(Exception error) {
        plugin.getLogger().log(java.util.logging.Level.SEVERE,"Cannot persist land restoration; edits fail closed",error);
        if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin,()->failed=true);
    }
    private void tick() {
        if(failed)return;
        advanceOre();
        int remaining=budget;
        int scanBudget=4096;
        for(var iterator=abandoned.iterator();iterator.hasNext();) {
            var land=iterator.next();
            if(remaining<=0||scanBudget<=0)break;
            if(!land.ready||claimed.test(land.chunk))continue;
            World world=Bukkit.getWorld(NamespacedKey.fromString(land.chunk.world()));
            if(world==null||!world.isChunkLoaded(land.chunk.x(),land.chunk.z()))continue;
            if(land.blocks==null) {
                if(!land.loading) {
                    land.loading=true;
                    io.execute(()->{try {
                        var loaded=read(path(land.chunk),true);
                        for (var ore : NeuraniumVeins.select(land.chunk, loaded.minY, loaded.blocks))
                            loaded.blocks[ore.index()] = ore.ore().getKey().toString();
                        if(!closed&&plugin.isEnabled())Bukkit.getScheduler().runTask(plugin,()->{land.blocks=loaded.blocks;land.loading=false;});
                    }catch(Exception error){failure(error);}});
                }
                continue;
            }
            int scanned=0; boolean changed=false;
            // Bounded scans keep even large air/unchanged runs from monopolizing a tick.
            while(land.cursor<land.blocks.length&&remaining>0&&scanBudget>0) {
                scanBudget--;scanned++;
                int i=land.cursor, y=land.minY+i/256, x=land.chunk.x()*16+(i&15), z=land.chunk.z()*16+(i%256)/16;
                Block block=world.getBlockAt(x,y,z);
                if(!land.staff.get(i) && !block.getBlockData().getAsString().equals(land.blocks[i])) {
                    var data=Bukkit.createBlockData(land.blocks[i]);
                    var box=new BoundingBox(x,y,z,x+1,y+1,z+1);
                    if(data.getMaterial().isSolid()&&!world.getNearbyEntities(box,
                            e->e instanceof LivingEntity && e.getBoundingBox().overlaps(box)).isEmpty())break;
                    block.setBlockData(data,false);
                    if(scanned%3==0)world.spawnParticle(Particle.CLOUD,x+.5,y+.5,z+.5,2,.2,.2,.2,.01);
                    remaining--; changed=true;
                }
                land.cursor++;
            }
            if(land.cursor==land.blocks.length) {
                // Keep the same immutable terrain baseline for future edits; staff exclusions survive.
                land.cursor=0; land.due=0; land.forced=false; land.blocks=null; iterator.remove(); checkpoint(land);
            } else if(changed||scanned>1) checkpoint(land);
        }
    }
    private void write(Land land,long due,int cursor,BitSet staff) throws Exception {
        Files.createDirectories(folder);
        Path target=path(land.chunk), temporary=target.resolveSibling(target.getFileName()+".tmp");
        try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(temporary)))) {
            out.writeInt(1); out.writeUTF(land.chunk.world()); out.writeInt(land.chunk.x()); out.writeInt(land.chunk.z());
            out.writeInt(land.minY); out.writeInt(land.maxY); out.writeLong(due); out.writeInt(cursor);
            var palette=new LinkedHashMap<String,Integer>();
            for(String data:land.blocks)palette.computeIfAbsent(data,k->palette.size());
            out.writeInt(palette.size()); for(String data:palette.keySet())out.writeUTF(data);
            for(String data:land.blocks)out.writeInt(palette.get(data));
            byte[] bits=staff.toByteArray();out.writeInt(bits.length);out.write(bits);
        }
        try(var channel=java.nio.channels.FileChannel.open(temporary,StandardOpenOption.WRITE)){channel.force(true);}
        Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    private Land read(Path path,boolean includeBlocks) throws Exception {
        try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
            if(in.readInt()!=1)throw new IOException("Invalid baseline schema: "+path);
            var chunk=new ClanState.Chunk(in.readUTF(),in.readInt(),in.readInt());
            int min=in.readInt(),max=in.readInt();long due=in.readLong();int cursor=in.readInt();
            if(max<=min||max-min>4096)throw new IOException("Invalid baseline heights");
            if(!includeBlocks)return new Land(chunk,min,max,null,due);
            int count=in.readInt();if(count<1||count>65536)throw new IOException("Invalid baseline palette");
            var palette=new String[count];for(int i=0;i<count;i++){palette[i]=in.readUTF();}
            var blocks=new String[(max-min)*256];
            for(int i=0;i<blocks.length;i++){int index=in.readInt();if(index<0||index>=count)throw new IOException("Invalid palette index");blocks[i]=palette[index];}
            if(cursor<0||cursor>=blocks.length)throw new IOException("Invalid restoration cursor");
            var land=new Land(chunk,min,max,blocks,due);land.cursor=cursor;
            int bytes=in.readInt();if(bytes<0||bytes>(blocks.length+7)/8)throw new IOException("Invalid staff mask");
            land.staff.or(BitSet.valueOf(in.readNBytes(bytes)));
            ores.apply(chunk,min,blocks,land.staff);return land;
        }
    }
    @Override public void close(){closed=true;task.cancel();org.bukkit.event.HandlerList.unregisterAll(this);
        Bukkit.getWorlds().forEach(w -> w.getPopulators().remove(populator));}
}
