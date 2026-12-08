package net.mandomc.verification;

import com.google.gson.GsonBuilder;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import java.nio.file.*;
import java.util.*;
import net.mandomc.integrations.models.HerdModels;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable saddle_art world only. Export real ModelEngine poses and exercise equipment/riding. */
public final class HerdSaddleArtProbe extends JavaPlugin {
    private NativeProbePlayers actors;
    private HerdModels herd;
    private final Map<String,Horse> horses = new LinkedHashMap<>();
    private final Map<String,ActiveModel> models = new LinkedHashMap<>();
    private final Map<String,Player> riders = new LinkedHashMap<>();
    private final List<Object> frames = new ArrayList<>();
    private final List<String> checks = new ArrayList<>();
    private int frame;
    @Override public void onEnable() {
        if (!Bukkit.getWorlds().getFirst().getName().equals("saddle_art")) throw new IllegalStateException("Disposable saddle_art world required");
        later(120,this::start);
    }
    private void check(boolean ok,String text) { if (!ok) throw new AssertionError(text); checks.add(text); }
    private interface Step { void run() throws Exception; }
    private void later(long ticks,Step step) { Bukkit.getScheduler().runTaskLater(this,()->{try{step.run();}catch(Throwable e){fail(e);}},ticks); }
    private void start() throws Exception {
        herd = new HerdModels(this); actors = new NativeProbePlayers("SaddleArt");
        var world=Bukkit.getWorlds().getFirst();world.setTime(6000);world.setStorm(false);
        int x=0;
        for(String species:List.of("bantha","dewback")) {
            var at=new Location(world,x,20,0);world.getChunkAt(at).addPluginChunkTicket(this);
            var horse=world.spawn(at,Horse.class,h->{h.setAdult();h.setAI(false);h.setGravity(false);h.setInvulnerable(true);});
            var player=actors.createTracked(at.clone().add(0,0,3));horse.setOwner(player);
            var modeled=ModelEngineAPI.getOrCreateModeledEntity(horse);modeled.setBaseEntityVisible(false);
            var model=ModelEngineAPI.createActiveModel(species);model.setInvisUpdate(true);modeled.addModel(model,true);
            horses.put(species,horse);models.put(species,model);riders.put(species,player);x+=10;
        }
        later(20,()->{
            for(String id:models.keySet()) {
                var model=models.get(id);var saddle=model.getBone("saddle").orElseThrow();
                check(!saddle.isVisible(),id+" unequipped saddle hidden");
                check(model.getBone("mount").orElseThrow().getParent()==saddle.getParent(),id+" saddle and mount share animated body");
                check(model.getMountManager().orElseThrow().getDriverBone()!=null,id+" real driver locator loaded");
                horses.get(id).getInventory().setSaddle(new ItemStack(Material.SADDLE));
            }
            later(3,this::equipped);
        });
    }
    private void equipped() throws Exception {
        for(String id:models.keySet()) {
            var model=models.get(id);check(model.getBone("saddle").orElseThrow().isVisible(),id+" native saddle makes geometry visible");
            check(herd.mount(horses.get(id),riders.get(id)),id+" actual player mounts walking driver");
            check(model.getMountManager().orElseThrow().getDriver()==riders.get(id),id+" driver identity retained");
        }
        snapshot("idle");
        for(var model:models.values()) {
            model.getAnimationHandler().forceStopAllAnimations();model.getAnimationHandler().playAnimation("walk",0,0,1,true);
        }
        later(2,this::sample);
    }
    private void sample() throws Exception {
        snapshot("walk");
        if(++frame<80) {later(1,this::sample);return;}
        for(String id:models.keySet()) {
            var model=models.get(id);var manager=model.getMountManager().orElseThrow();
            check(manager.getDriver()==riders.get(id),id+" rider remains seated throughout walk");
            var saddle=model.getBone("saddle").orElseThrow();var mount=model.getBone("mount").orElseThrow();
            check(saddle.getParent()==mount.getParent(),id+" moving saddle remains body-parented beside mount");
            manager.dismountDriver();horses.get(id).getInventory().setSaddle(null);
        }
        later(3,()->{
            for(String id:models.keySet())check(!models.get(id).getBone("saddle").orElseThrow().isVisible(),id+" saddle removal hides geometry");
            Files.createDirectories(getDataFolder().toPath());
            Files.writeString(getDataFolder().toPath().resolve("poses.json"),new GsonBuilder().setPrettyPrinting().create().toJson(frames));
            Files.write(getDataFolder().toPath().resolve("PASSED.txt"),checks);getLogger().info("SADDLE ART PASSED "+checks.size()+" checks / "+frames.size()+" native pose frames");Bukkit.shutdown();
        });
    }
    private static List<Float> v(org.joml.Vector3f p) {return List.of(p.x,p.y,p.z);}
    private void snapshot(String phase) {
        var all=new LinkedHashMap<String,Object>();all.put("phase",phase);all.put("frame",frame);
        for(String id:models.keySet()) {
            var model=models.get(id);var bones=new LinkedHashMap<String,Object>();
            for(var entry:model.getBones().entrySet()) {
                var bone=entry.getValue();float[] matrix=new float[16];var transform=bone.getGlobalTransform();new org.joml.Matrix4f().translation(transform.getSafePosition()).rotate(transform.getSafeLeftQuaternion()).scale(transform.getSafeScale()).rotate(transform.getSafeRightQuaternion()).get(matrix);
                var renderer=(com.ticxo.modelengine.api.model.render.DisplayRenderer)model.getModelRenderer();
                var display=renderer.getQueued(entry.getKey());
                float[] renderMatrix=new float[16];
                if(display!=null)new org.joml.Matrix4f().translation(display.getPosition().get()).rotate(display.getLeftRotation().get()).scale(display.getScale().get()).rotate(display.getRightRotation().get()).get(renderMatrix);
                bones.put(entry.getKey(),Map.of("matrix",matrix,"renderMatrix",renderMatrix,"scale",bone.getBlueprintBone().getScale(),
                        "position",v(bone.getGlobalTransform().getSafePosition()),"modelScale",v(bone.getBlueprintBone().getModelScale()),
                        "blueprintPosition",v(bone.getBlueprintBone().getGlobalPosition()),"visible",bone.isVisible(),
                        "parent",bone.getParent()==null?"":bone.getParent().getBoneId()));
            }
            // getGlobalLocation() reuses a vector while ModelEngine's async tick rewrites it.
            // Snapshot the published safe transform and add the stable native base instead.
            var base=horses.get(id).getLocation();
            var socket=new org.joml.Vector3f(model.getBone("mount").orElseThrow().getGlobalTransform().getSafePosition());
            socket.add((float)base.getX(),(float)base.getY(),(float)base.getZ());
            all.put(id,Map.of("bones",bones,"mount",v(socket),
                    "riderY",riders.get(id).getLocation().getY()-horses.get(id).getLocation().getY(),
                    "base",List.of(horses.get(id).getLocation().getX(),horses.get(id).getLocation().getY(),horses.get(id).getLocation().getZ()),
                    "pivot",v(((com.ticxo.modelengine.api.model.render.DisplayRenderer)model.getModelRenderer()).getPivot().getPosition().get()),"animationTime",model.getAnimationHandler().isPlayingAnimation("walk")?model.getAnimationHandler().getAnimation("walk").getTime():-1));
        }
        frames.add(all);
    }
    private void fail(Throwable e) {
        getLogger().log(java.util.logging.Level.SEVERE,"SADDLE ART FAILED",e);
        try {Files.createDirectories(getDataFolder().toPath());Files.writeString(getDataFolder().toPath().resolve("FAILED.txt"),e.toString());}catch(Exception ignored){}
        Bukkit.shutdown();
    }
    @Override public void onDisable() {if(herd!=null)herd.close();if(actors!=null)actors.close();}
}
