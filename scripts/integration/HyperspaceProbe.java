package net.mandomc.verification;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.event.player.PlayerClientLoadedWorldEvent;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.vehicles.*;

public final class HyperspaceProbe extends JavaPlugin {
    private NativeProbePlayers actors;
    private MandoPlugin game;
    private final List<Player> crew = new ArrayList<>();
    private UUID id;
    private Map<String,UUID> assignments;
    private java.nio.file.Path restartFile() { return getDataFolder().toPath().resolve("restart.properties"); }
    private VehicleModels.Handle model() throws Exception {
        var field=VehicleService.class.getDeclaredField("active"); field.setAccessible(true);
        var live=((Map<?,?>)field.get(game.vehicles())).get(id);
        var getModel=live.getClass().getDeclaredMethod("model");getModel.setAccessible(true);
        return (VehicleModels.Handle)getModel.invoke(live);
    }
    private Map<String,UUID> seats() throws Exception {
        Map<String,UUID> result=new TreeMap<>();
        for(var seat:model().seats()) if(seat.occupant()!=null)result.put(seat.id(),seat.occupant().getUniqueId());
        return result;
    }
    private int storedFuel() {
        var cfg=YamlConfiguration.loadConfiguration(new java.io.File(game.getDataFolder(),"data/vehicles.yml"));
        return cfg.getInt("vehicles."+id+".fuel",-1);
    }
    private Location origin,pad;
    private Player newcomer;
    private int checks;
    interface Action { void run() throws Exception; }
    void later(int ticks,Action action) {
        Bukkit.getScheduler().runTaskLater(this,()->{
            try {action.run();} catch(Throwable t) {getLogger().log(java.util.logging.Level.SEVERE,"FLIGHT PROBE FAILED",t);Bukkit.shutdown();}
        },ticks);
    }
    void check(boolean ok,String message) {if (!ok) throw new IllegalStateException(message); ++checks;}
    @Override public void onEnable() { later(70,this::begin); }
    void begin() throws Exception {
        game=(MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        var t=Bukkit.getWorld(NamespacedKey.fromString("minecraft:tatooine_review"));
        var m=Bukkit.getWorld(NamespacedKey.fromString("minecraft:mandalore_review"));
        origin=new Location(t,-155.5,71,32.5,180,0);
        pad=new Location(m,73.5,80,-173.5,0,0);
        check(Hyperspace.clear(origin),"Surveyed Tatooine landing");
        check(Hyperspace.clear(pad),"Surveyed Mandalore landing");
        var cantina=game.vehicles().navigation().cantina();
        check(!cantina.clone().subtract(0,.1,0).getBlock().isPassable() && cantina.getBlock().isPassable()
                && cantina.clone().add(0,1,0).getBlock().isPassable(),"Indoor cantina stance");
        actors=new NativeProbePlayers("JumpTest");
        if(java.nio.file.Files.exists(restartFile())) {
            var state=new Properties();
            try(var in=java.nio.file.Files.newInputStream(restartFile())) { state.load(in); }
            checks=Integer.parseInt(state.getProperty("checks"));
            id=UUID.fromString(state.getProperty("id"));
            var owner=actors.create(pad.clone().add(0,0,6),UUID.fromString(state.getProperty("owner")));
            check(game.vehicles().entity(id)!=null && storedFuel()==110,"JVM restart retains ship and fuel");
            check(game.vehicles().recall(owner),"Recall after restart");
            var packed=Arrays.stream(owner.getInventory().getContents()).filter(Objects::nonNull)
                    .filter(it->"uwing".equals(game.items().identify(it))).findFirst().orElseThrow();
            var stale=packed.clone();
            check(packed.getItemMeta().lore().stream().anyMatch(line->net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line).contains("110/1000")),"Packed fuel readout");
            check(id.equals(game.vehicles().deploy(owner,packed,pad)) && storedFuel()==110,"Redeployed identity retains exact fuel");
            check(game.vehicles().deploy(owner,stale,pad)==null,"No stale copy deployment");
            java.nio.file.Files.delete(restartFile());
            getLogger().info("FLIGHT PROBE PASSED "+checks+" checks");
            actors.close();Bukkit.shutdown();
            return;
        }
        newcomer = actors.createTracked(cantina);
        net.mandomc.gameplay.tutorial.TutorialInventory.flag(newcomer, NamespacedKey.fromString("mandomc:interactive_tutorial_eligible"));
        var packs = YamlConfiguration.loadConfiguration(new java.io.File(game.getDataFolder(), "combat/sabers.yml"));
        for (String key : List.of("main-pack-id", "id", "base-pack.id")) {
            var pack = UUID.fromString(packs.getString("upstream-pack." + key));
            game.tutorial().pack(new org.bukkit.event.player.PlayerResourcePackStatusEvent(newcomer, pack,
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED));
        }
        check(net.mandomc.gameplay.tutorial.TutorialInventory.has(newcomer,
                net.mandomc.gameplay.tutorial.TutorialInventory.OFFERED), "New player receives optional tutorial invitation");
        for (int i=0;i<8;i++) crew.add(actors.createTracked(origin.clone().add(0,0,5)));
        Player pilot=crew.getFirst();
        for (String name : List.of("warp", "spawn", "home", "tpa", "back")) {
            check(game.getCommand(name) == null, "Removed public command " + name);
            var attempt = new org.bukkit.event.player.PlayerCommandPreprocessEvent(pilot, "/essentials:" + name);
            attempt.callEvent();
            check(attempt.isCancelled(), "Retired vendor route " + name);
        }
        var bike = game.vehicles().deploy(pilot, game.items().create("speederbike"), origin);
        check(bike != null && game.vehicles().mount(pilot, bike, true), "Mounted 74-Z");
        id = bike;
        command("set 0"); command("add 300");
        check(storedFuel() == 250, "74-Z tank capacity");
        Bukkit.getPluginCommand("vehicle").execute(pilot, "vehicle", new String[]{"menu"});
        var controls = pilot.getOpenInventory().getTopInventory();
        check(controls.getItem(21).getType() == Material.ECHO_SHARD
                && controls.getItem(23).getType() != Material.COMPASS, "Speeder shows fuel and has no jump");
        pilot.closeInventory();
        model().eject(pilot);
        // Recall checks native onGround, which only updates once the new entity has ticked.
        later(10, () -> {
            check(game.vehicles().recall(pilot), "Can recall the stationary speeder");
            starship(pilot);
        });
    }
    void starship(Player pilot) throws Exception {
        id=game.vehicles().deploy(pilot,game.items().create("uwing"),origin);
        check(id!=null,"Placed U-wing in wilderness");
        check(game.vehicles().mount(pilot,id,true),"Seated pilot");
        check(game.vehicles().mount(crew.get(1),id,VehicleModels.Seat.GUNNER),"Seated gunner");
        for (int i=2;i<8;i++) check(game.vehicles().mount(crew.get(i),id,VehicleModels.Seat.PASSENGER),"Passenger "+i);
        assignments=seats();
        check(assignments.size()==8,"All eight unique seats mapped");
        Bukkit.getPluginCommand("vehiclefuel").execute(crew.get(1),"vehiclefuel",new String[]{pilot.getName(),"set","0"});
        check(storedFuel()==1000,"Normal passenger cannot change fuel");
        command("set 0"); jump();
        check(pilot.getGameMode()==GameMode.ADVENTURE,"Cannot jump empty");
        command("add 210"); jump();
        check(pilot.getGameMode()==GameMode.SPECTATOR,"Departure camera engaged");
        later(68,this::arrivedWorld);
    }
    void command(String args){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"vehiclefuel "+crew.getFirst().getName()+" "+args);}
    void click(int slot) {
        Player p=crew.getFirst();
        var e=new InventoryClickEvent(p.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(e);
    }
    void jump() {
        Bukkit.getPluginCommand("vehicle").execute(crew.getFirst(),"vehicle",new String[]{"menu"});
        click(23);click(13);
    }
    void arrivedWorld() {
        for (Player p:crew) check(p.getWorld()==pad.getWorld()&&p.getGameMode()==GameMode.SPECTATOR,"World bridge "+p.getName());
        for(int i=0;i<7;i++) new PlayerClientLoadedWorldEvent(crew.get(i),false).callEvent();
        var held=game.vehicles().entity(id).getLocation();
        later(18,()->{
            check(game.vehicles().entity(id).getLocation().distanceSquared(held)<.01,"Late rider holds arrival");
            new PlayerClientLoadedWorldEvent(crew.getLast(),false).callEvent();
            later(95,this::finished);
        });
    }
    void finished() throws Exception {
        var v=game.vehicles();var entity=v.entity(id);
        check(newcomer.getWorld() == origin.getWorld()
                && newcomer.getLocation().distanceSquared(v.navigation().cantina()) < 2
                && !net.mandomc.gameplay.tutorial.TutorialInventory.active(newcomer),
                "First-join pack completion leaves player inside cantina");
        check(entity.getWorld()==pad.getWorld() && entity.getLocation().distanceSquared(pad)<2,"Touchdown");
        for(Player p:crew) check(p.getGameMode()==GameMode.ADVENTURE && v.occupant(id,p.getUniqueId()),"Restored rider "+p.getName());
        check(storedFuel()==110,"Single per-ship charge");
        check(assignments.equals(seats()),"Exact gunner, pilot and passenger seats restored");
        Bukkit.getPluginCommand("vehicle").execute(crew.getFirst(),"vehicle",new String[]{"menu"});
        click(23);click(10);
        later(65,()->{
            check(crew.getFirst().getWorld()==origin.getWorld(),"Return departs Mandalore");
            new PlayerClientLoadedWorldEvent(crew.getLast(),true).callEvent();
            check(storedFuel()==110 && v.entity(id).getWorld()==pad.getWorld(),"Interrupted return refunds and restores origin");
            check(assignments.equals(seats()),"Interrupted return restores exact seats");
            for(Player p:crew) check(p.getGameMode()==GameMode.ADVENTURE,"No stranded spectator");
            var mark=new Properties();
            mark.setProperty("owner",crew.getFirst().getUniqueId().toString());mark.setProperty("id",id.toString());
            mark.setProperty("checks",""+checks);
            java.nio.file.Files.createDirectories(getDataFolder().toPath());
            try(var out=java.nio.file.Files.newOutputStream(restartFile())) {mark.store(out,"Flight restart fixture");}
            getLogger().info("FLIGHT PROBE RESTART READY "+checks+" checks");
            actors.close();Bukkit.shutdown();
        });
    }
}
