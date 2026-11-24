package net.mandomc.gameplay.decor;

import java.io.File;
import net.mandomc.bootstrap.MandoPlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.scheduler.BukkitTask;

/** Starts after the existing world/territory/model owners; supplies one typed scenery service. */
public final class DecorFeature implements AutoCloseable {
    private final MandoPlugin plugin;
    private BukkitTask startup;
    private int attempts;
    private DecorService service;
    private TravelGuides guides;
    private AmbientMassiffs massiffs;
    public DecorFeature(MandoPlugin plugin){
        this.plugin=plugin;
        startup=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            try{
                if(Bukkit.getServicesManager().load(DecorService.class)!=null){startup.cancel();plugin.getLogger().warning("Spawn decor already has an owner; duplicate startup ignored.");return;}
                var file=new File(plugin.getDataFolder(),"decor/placements.yml");if(!file.exists())plugin.saveResource("decor/placements.yml",false);
                var config=new YamlConfiguration();config.load(file);if(!config.getBoolean("enabled",false)){startup.cancel();return;}
                if(config.getMapList("placements").stream().anyMatch(row->!net.mandomc.integrations.models.DecorModel.available(java.util.Objects.toString(row.get("model"),"")))){
                    if(++attempts<40)return;
                    throw new IllegalStateException("Spawn decoration models were not ready within 20 seconds");
                }
                service=new DecorService(plugin,config);Bukkit.getServicesManager().register(DecorService.class,service,plugin,ServicePriority.Normal);
                var guideFile=new File(plugin.getDataFolder(),"decor/travel-guides.yml");
                if(!guideFile.exists())plugin.saveResource("decor/travel-guides.yml",false);
                var guideConfig=new YamlConfiguration();guideConfig.load(guideFile);
                if(guideConfig.getBoolean("enabled",false)){
                    guides=new TravelGuides(plugin,guideConfig);
                    Bukkit.getServicesManager().register(TravelGuides.class,guides,plugin,ServicePriority.Normal);
                }
                if (plugin.tutorial() != null) {
                    var anchors = new java.util.HashMap<String, org.bukkit.Location>();
                    service.definitions().forEach(npc -> anchors.put(npc.id(), npc.location()));
                    if (guides != null) guides.bodies().forEach((id, body) -> anchors.put(id, body.getLocation()));
                    plugin.tutorial().entrances().place(anchors);
                }
                if(guideConfig.getBoolean("massiffs.enabled",false)){
                    massiffs=new AmbientMassiffs(plugin,guideConfig.getConfigurationSection("massiffs"));
                    Bukkit.getServicesManager().register(AmbientMassiffs.class,massiffs,plugin,ServicePriority.Normal);
                }
                startup.cancel();
            }catch(Exception error){startup.cancel();plugin.getLogger().log(java.util.logging.Level.SEVERE,"Spawn decoration unavailable; existing gameplay owners retained",error);}
        },1,10);
        if(Bukkit.getServicesManager().load(DecorFeature.class)==null)Bukkit.getServicesManager().register(DecorFeature.class,this,plugin,ServicePriority.Normal);
    }
    public static void start(MandoPlugin plugin){if(Bukkit.getServicesManager().load(DecorFeature.class)==null)new DecorFeature(plugin);}
    public static void stop(){var owner=Bukkit.getServicesManager().load(DecorFeature.class);if(owner!=null)owner.close();}
    @Override public void close(){startup.cancel();if(massiffs!=null){Bukkit.getServicesManager().unregister(AmbientMassiffs.class,massiffs);massiffs.close();massiffs=null;}if(guides!=null){Bukkit.getServicesManager().unregister(TravelGuides.class,guides);guides.close();guides=null;}if(service!=null){Bukkit.getServicesManager().unregister(DecorService.class,service);service.close();service=null;}Bukkit.getServicesManager().unregister(DecorFeature.class,this);}
}
