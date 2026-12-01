package net.mandomc.verification;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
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
    @Override public void onEnable() {
        if (Boolean.getBoolean("mandomc.test.flight-client")) later(40, this::awaitVanillaPilot);
        else later(70,this::begin);
    }

    private String clientShip() { return Boolean.getBoolean("mandomc.test.flight-uwing") ? "uwing" : "xwing"; }

    // Optional client rehearsal on a disposable, offline, loopback fixture.
    void awaitVanillaPilot() throws Exception {
        var pilot = Bukkit.getPlayerExact("FlightViewer");
        if (pilot == null) { later(10, this::awaitVanillaPilot); return; }
        game = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        origin = new Location(Bukkit.getWorld(NamespacedKey.fromString("minecraft:tatooine_review")), -155.5,71,32.5,180,0);
        pad = new Location(Bukkit.getWorld(NamespacedKey.fromString("minecraft:mandalore_review")), 73.5,80,-173.5,0,0);
        if (Boolean.getBoolean("mandomc.test.flight-return")) {
            var departure = pad; pad = origin; origin = departure;
        }
        pilot.setGameMode(GameMode.ADVENTURE);
        pilot.setPlayerTime(1800, false);
        pilot.setPlayerWeather(WeatherType.CLEAR);
        check(pilot.teleport(origin.clone().add(0,1,5)), "Live client at departure");
        crew.add(pilot);
        later(80, () -> {
            id = game.vehicles().deploy(pilot, game.items().create(clientShip()), origin);
            check(id != null && game.vehicles().mount(pilot,id,true), "Live pilot seated");
            command("set 225");
            game.combat().tag(pilot);
            jump();
            check(pilot.getGameMode() == GameMode.ADVENTURE && game.vehicles().occupant(id, pilot.getUniqueId()),
                    "Combat lock keeps the pilot in their seat");
            check(storedFuel() == 225, "Combat lock retains fuel");
            game.combat().clear(pilot);
            later(65, () -> {
                checkParked(clientShip(), pilot, origin);
                getLogger().info("Departure seat entities " + renderedSeats(clientShip()));
                jump();
                check(pilot.getGameMode() == GameMode.SPECTATOR, "Vanilla departure");
                observePlanetPass(pilot);
                pollTouchdown(pilot, 0);
            });
        });
    }

    private boolean sawCover, sawTerrainCut, sawUncover, sawTerrainReveal;
    private float previousWipeLeft = Float.NEGATIVE_INFINITY;
    void observePlanetPass(Player pilot) {
        if (pilot.getGameMode() != GameMode.SPECTATOR) return;
        if (pilot.getWorld() == pad.getWorld()) {
            var ship = game.vehicles().entity(id).getLocation();
            var panels = spacePanels(ship);
            int firstGlyph = pad.getWorld().getKey().getKey().equals("tatooine_review") ? 0xe030 : 0xe033;
            var planet = panels.stream().filter(e -> {
                int glyph = flightGlyph(e);
                return glyph >= firstGlyph && glyph < firstGlyph + 3;
            }).toList();
            var darkDisplays = pilot.getWorld().getEntitiesByClass(org.bukkit.entity.BlockDisplay.class).stream()
                    .filter(e -> e.getLocation().distanceSquared(ship) < 6400
                            && e.getBlock().getMaterial() == Material.BLACK_CONCRETE).toList();
            var wipes = darkDisplays.stream().filter(e -> e.getTransformation().getScale().z() < .02f).toList();
            check(wipes.size() <= 1, "The crew shares one screen wipe");
            if (!wipes.isEmpty()) {
                var wipe = wipes.getFirst();
                var transform = wipe.getTransformation();
                float left = transform.getTranslation().x(), halfWidth = transform.getScale().x() / 2;
                check(!wipe.isVisibleByDefault() && pilot.canSee(wipe) && !wipe.isPersistent(),
                        "The moving wipe is private and temporary");
                check(left >= previousWipeLeft, "The wipe travels from left to right throughout the cut");
                previousWipeLeft = left;
                boolean covered = Math.abs(left + halfWidth) < .001;
                if (!planet.isEmpty()) {
                    sawCover |= covered;
                    check(!sawTerrainCut && darkDisplays.size() == 7, "The space scenery stays up as the wipe closes");
                    check(planet.stream().allMatch(e -> Byte.toUnsignedInt(e.getTextOpacity()) == 255),
                            "All planet faces stay opaque during the wipe");
                } else {
                    if (!sawTerrainCut) {
                        check(sawCover && covered, "Terrain switches in under complete coverage");
                        check(pilot.getPlayerTimeOffset() == 1800 && !pilot.isPlayerTimeRelative(),
                                "Destination light returns under the wipe");
                        sawTerrainCut = true;
                    }
                    check(darkDisplays.size() == 1 && panels.isEmpty(), "The wipe opens onto terrain and daylight");
                    sawUncover |= left >= halfWidth - .001;
                }
            } else if (sawTerrainCut) {
                check(sawUncover && panels.isEmpty() && darkDisplays.isEmpty(), "Both scenes and the wipe clean up");
                sawTerrainReveal = true;
                return;
            }
            if (!planet.isEmpty()) {
                check(planet.size() == 6, "The destination cuboid has six textured faces");
                var panel = planet.getFirst();
                var sky = panels.stream().filter(e -> flightGlyph(e) >= 0xe020 && flightGlyph(e) <= 0xe025).toList();
                check(sky.size() == 6 && sky.stream().allMatch(e -> Byte.toUnsignedInt(e.getTextOpacity()) == 255),
                        "All six starfield faces stay opaque until the cut");
                int blendTicks = panel.getInterpolationDuration();
                check(planet.stream().allMatch(e -> e.getTextOpacity() == panel.getTextOpacity()
                        && e.getInterpolationDuration() == blendTicks), "The six faces animate together");
            }
        }
        later(1, () -> observePlanetPass(pilot));
    }

    void pollTouchdown(Player pilot, int elapsed) throws Exception {
        if (pilot.getWorld() == pad.getWorld() && pilot.getGameMode() == GameMode.ADVENTURE) {
            check(game.vehicles().occupant(id,pilot.getUniqueId()) && storedFuel() == 125, "Live seat and single fare");
            check(game.vehicles().entity(id).getLocation().distanceSquared(pad)<1, "Live touchdown");
            later(24, () -> {
                checkParked(clientShip(), pilot, pad);
                check(renderedSeats(clientShip()).size()==(clientShip().equals("uwing") ? 8 : 1), "Live model mounts restored");
                check(pilot.getPlayerTimeOffset() == 1800 && !pilot.isPlayerTimeRelative(), "Restored pilot clock");
                check(sawTerrainReveal, "Recorded a covered cut followed by the terrain wipe");
                getLogger().info("VANILLA FLIGHT LANDED " + checks + " checks");
                if (clientShip().equals("xwing")) weaponHud(pilot);
                else Bukkit.shutdown();
            });
        } else {
            if (pilot.getWorld() == pad.getWorld() && pilot.getSpectatorTarget() != null) {
                var active = com.ticxo.modelengine.api.ModelEngineAPI.getModeledEntity(game.vehicles().entity(id))
                        .getModel(clientShip()).orElseThrow();
                check(Math.abs(Location.normalizeYaw(active.getYBodyRot()-pad.getYaw())) < .1, "Arrival hull follows the cockpit heading");
            }
            check(elapsed < 1100 && pilot.isOnline(), "Vanilla arrival timed out");
            later(10, () -> pollTouchdown(pilot, elapsed+10));
        }
    }
    void weaponHud(Player pilot) throws Exception {
        var inventory = pilot.getInventory();
        inventory.clear();
        check(!game.vehicleCannons().fire(pilot), "Empty X-wing reports missing torpedoes");
        later(55, () -> {
            var torpedoes = game.items().create("proton_torpedo");
            torpedoes.setAmount(8);
            inventory.setItem(8, torpedoes);
            check(game.vehicleCannons().fire(pilot), "Loaded X-wing fires a volley");
            check(!game.vehicleCannons().fire(pilot), "Second trigger reports cannon recharge");
        });
        later(110, () -> {
            var loader = Bukkit.getPluginManager().getPlugin("WeaponMechanics").getClass().getClassLoader();
            var api = Class.forName("me.deecaad.weaponmechanics.WeaponMechanicsAPI", true, loader);
            var tags = Class.forName("me.deecaad.weaponmechanics.utils.CustomTag", true, loader);
            var blaster = game.items().create("e11");
            tags.getMethod("setInteger", org.bukkit.inventory.ItemStack.class, int.class)
                    .invoke(tags.getField("AMMO_LEFT").get(null), blaster, 0);
            inventory.setItemInMainHand(blaster);
            var cells = game.items().create("standard_plasma_cells");
            cells.setAmount(64);
            inventory.setItem(7, cells);
            check((boolean)api.getMethod("tryReload", org.bukkit.entity.LivingEntity.class).invoke(null, pilot),
                    "Mounted E-11 starts a WeaponMechanics reload");
            later(120, () -> {
                check(!(boolean)api.getMethod("isReloading", org.bukkit.entity.LivingEntity.class).invoke(null, pilot),
                        "Mounted E-11 finishes reloading");
                inventory.setItemInMainHand(null);
                getLogger().info("VANILLA FLIGHT HUD PASSED " + checks + " checks");
                later(60, Bukkit::shutdown);
            });
        });
    }

    void checkParked(String type, Player pilot, Location floor) {
        var base = game.vehicles().entity(id);
        var active = com.ticxo.modelengine.api.ModelEngineAPI.getModeledEntity(base).getModel(type).orElseThrow();
        var body = active.getBone("body").orElseThrow();
        var expected = body.getBlueprintBone().getLocalPosition();
        var actual = body.getLocalTransform().getSafePosition();
        getLogger().info("Parked " + type + " surface=" + floor.getY() + " base=" + base.getY()
                + " rider=" + pilot.getY() + " body=" + actual + " bind=" + expected);
        check(actual.distance(expected) < .05, "Piloted body retains blueprint pivot");
        check(Math.abs(base.getY() - floor.getY()) < .08, "Stationary ship rests on the pad");
        check(pilot.getY() >= floor.getY() && pilot.getEyeLocation().getBlock().isPassable(), "Cockpit above ground");
    }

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
        check(controls.getItem(35).getItemMeta().getItemModel().equals(NamespacedKey.fromString("mandomc:vehicles/speederbike"))
                && controls.getItem(27).getType() == Material.GRAY_STAINED_GLASS_PANE, "Speeder shows its vehicle item and has no jump");
        borders(controls, 35);
        pilot.closeInventory();
        model().eject(pilot);
        // Recall checks native onGround, which only updates once the new entity has ticked.
        later(10, () -> {
            check(game.vehicles().recall(pilot), "Can recall the stationary speeder");
            var tie = game.items().create("tiefighter");
            var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
            var lore = tie.getItemMeta().lore().stream().map(plain::serialize).toList();
            check(lore.containsAll(List.of("Hyperdrive: No", "Max Health: 150", "Max Fuel: 1000"))
                    && lore.stream().anyMatch(line -> line.startsWith("Max BPS: ")), "TIE fighter item statistics");
            var oldLore = new ArrayList<>(tie.getItemMeta().lore());
            int description = lore.indexOf("A fast Imperial fighter with twin cannons for local patrols.");
            check(description >= 0, "TIE fighter describes its role");
            oldLore.set(description, net.kyori.adventure.text.Component.text("Aerial transport."));
            oldLore.set(lore.indexOf("Hyperdrive: No"), net.kyori.adventure.text.Component.text("Hyperspace: No"));
            tie.editMeta(meta -> meta.lore(oldLore));
            pilot.getInventory().setItem(8, tie);
            pilot.openInventory(Bukkit.createInventory(null, 9));
            tie = pilot.getInventory().getItem(8);
            check(tie.getItemMeta().lore().stream().map(plain::serialize).toList().equals(lore),
                    "Old TIE updates its description and hyperdrive stat exactly once");
            pilot.closeInventory();
            pilot.getInventory().clear(8);
            id = game.vehicles().deploy(pilot, tie, origin);
            check(game.vehicles().mount(pilot, id, true), "Boarded TIE");
            Bukkit.getPluginCommand("vehicle").execute(pilot,"vehicle",new String[]{"menu"});
            check(pilot.getOpenInventory().getTopInventory().getItem(27).getType() == Material.GRAY_STAINED_GLASS_PANE,
                    "TIE has no hyperdrive control");
            pilot.closeInventory();
            later(12, () -> {
                checkParked("tiefighter", pilot, origin);
                model().eject(pilot);
                later(10, () -> {
                    check(game.vehicles().recall(pilot), "Recalled local TIE");
                    starship(pilot);
                });
            });
        });
    }
    void starship(Player pilot) throws Exception {
        id=game.vehicles().deploy(pilot,game.items().create("uwing"),origin);
        check(id!=null,"Placed U-wing in wilderness");
        check(game.vehicles().mount(pilot,id,true),"Seated pilot");
        int[] cabin = {14, 19, 20, 21, 23, 24, 25};
        for (int i = 1; i < crew.size(); i++) {
            Player rider = crew.get(i);
            game.vehicles().interactWith(rider, game.vehicles().entity(id));
            check(rider.getOpenInventory().getTopInventory().getSize() == 45, "U-wing has five rows");
            click(rider, cabin[i - 1]);
            String seat = i == 1 ? "seatone" : "passenger_" + (i - 1);
            check(rider.getUniqueId().equals(seats().get(seat)), "U-wing click boards " + seat);
        }
        for (Player rider : crew) check(!handheldAllowed(rider), "Mounted blaster blocked for " + rider.getName());
        check(handheldAllowed(newcomer), "Dismounted blaster retains normal access");
        assignments=seats();
        check(assignments.size()==8,"All eight unique seats mapped");
        Bukkit.getPluginCommand("vehiclefuel").execute(crew.get(1),"vehiclefuel",new String[]{pilot.getName(),"set","0"});
        check(storedFuel()==1000,"Normal passenger cannot change fuel");
        command("set 0"); jump();
        check(pilot.getGameMode()==GameMode.ADVENTURE,"Cannot jump empty");
        command("add 210");
        later(20, () -> {
            checkParked("uwing", pilot, origin);
            flyCrew(pilot);
        });
    }
    private boolean handheldAllowed(Player rider) throws Exception {
        var loader = Bukkit.getPluginManager().getPlugin("WeaponMechanics").getClass().getClassLoader();
        var type = Class.forName("me.deecaad.weaponmechanics.weapon.weaponevents.WeaponPreShootEvent", true, loader);
        var event = (org.bukkit.event.Event) type.getConstructors()[0].newInstance("E11",
                game.items().create("e11"), rider, org.bukkit.inventory.EquipmentSlot.HAND);
        for (var listener : event.getHandlers().getRegisteredListeners()) {
            if (listener.getListener() instanceof net.mandomc.integrations.weapons.VehicleWeapons) listener.callEvent(event);
        }
        return !((org.bukkit.event.Cancellable)event).isCancelled();
    }

    Set<Integer> renderedSeats(String type) {
        var active = com.ticxo.modelengine.api.ModelEngineAPI.getModeledEntity(game.vehicles().entity(id)).getModel(type).orElseThrow();
        var renderer = (com.ticxo.modelengine.api.model.bone.render.renderer.MountRenderer)
                active.getBehaviorRenderer(com.ticxo.modelengine.api.model.bone.BoneBehaviorTypes.MOUNT).orElseThrow();
        return renderer.getRendered().values().stream().map(seat -> seat.getMountId()).collect(java.util.stream.Collectors.toSet());
    }

    void flyCrew(Player pilot) throws Exception {
        check(renderedSeats("uwing").size()==8, "Eight working seat helpers before takeoff");
        jump();
        check(pilot.getGameMode()==GameMode.SPECTATOR,"Departure camera engaged");
        later(21, () -> {
            check(renderedSeats("uwing").isEmpty(), "Takeoff hides the ship seat stands");
            var lifted = game.vehicles().entity(id).getLocation();
            check(lifted.getY() > origin.getY() + 3 && Math.abs(lifted.getZ() - origin.getZ()) < .05,
                    "Takeoff clears the ground vertically");
        });
        later(54, () -> {
            var arc = game.vehicles().entity(id).getLocation();
            check(arc.getY() > origin.getY() + 8 && Math.abs(arc.getZ() - origin.getZ()) > 5,
                    "Ship curves forward after clearance");
        });
        later(112, () -> {
            var cameras = new HashSet<UUID>();
            for (Player p : crew) {
                var target = p.getSpectatorTarget();
                check(target != null && cameras.add(target.getUniqueId()), "Each rider has a seat camera");
                p.setSpectatorTarget(null);
                check(p.getSpectatorTarget() == target, "Sneak cannot detach the cockpit camera");
                p.setSpectatorTarget(newcomer);
                check(p.getSpectatorTarget() == target, "A rider cannot select another spectator target");
                p.setGameMode(GameMode.ADVENTURE);
                check(p.getGameMode() == GameMode.SPECTATOR, "Controls remain locked");
            }
            var eyes = crew.stream().map(p -> p.getSpectatorTarget().getLocation().toVector()).distinct().count();
            check(eyes == 8, "All eight assigned viewpoints are spatially distinct");
        });
        later(201,this::arrivedWorld);
    }
    private final Map<UUID,Object> requests = new HashMap<>();
    private void readSceneRequest(Player player) throws Exception {
        for (var packet : actors.drainPackets(player)) {
            if (!packet.getClass().getSimpleName().equals("ClientboundCookieRequestPacket")) continue;
            var key = packet.getClass().getMethod("key").invoke(packet);
            if (key.toString().startsWith("mandomc:flight_scene/")) requests.put(player.getUniqueId(), key);
        }
    }
    private void acknowledge(Player player) throws Exception {
        readSceneRequest(player);
        var key = requests.remove(player.getUniqueId());
        check(key != null, "Client received a destination scene request for " + player.getName());
        var type = Class.forName("net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket");
        var response = type.getConstructor(key.getClass(), byte[].class).newInstance(key, null);
        var handle = player.getClass().getMethod("getHandle").invoke(player);
        var connection = handle.getClass().getField("connection").get(handle);
        connection.getClass().getMethod("handleCookieResponse", type).invoke(connection, response);
    }
    private void borders(org.bukkit.inventory.Inventory inv, int... bottomControls) {
        for (int column = 0; column < 9; column++) {
            int bottom = inv.getSize() - 9 + column;
            check(inv.getItem(column).getType() == Material.GRAY_STAINED_GLASS_PANE
                    && (Arrays.stream(bottomControls).anyMatch(slot -> slot == bottom)
                    || inv.getItem(bottom).getType() == Material.GRAY_STAINED_GLASS_PANE),
                    "Empty border panes at column " + column);
        }
    }
    void command(String args){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"vehiclefuel "+crew.getFirst().getName()+" "+args);}
    void click(int slot) { click(crew.getFirst(), slot); }
    void click(Player p, int slot) {
        var e=new InventoryClickEvent(p.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(e);
    }
    private void verifyMenuTooltip(org.bukkit.inventory.ItemStack control) throws ReflectiveOperationException {
        var field = MandoPlugin.class.getDeclaredField("inventoryBadges");
        field.setAccessible(true);
        var badges = field.get(game);
        var tooltip = badges.getClass().getDeclaredMethod("tooltip",
                com.github.retrooper.packetevents.protocol.item.ItemStack.class, boolean.class);
        tooltip.setAccessible(true);
        var lore = com.github.retrooper.packetevents.protocol.component.ComponentTypes.LORE;
        var controlPacket = io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(control);
        var view = (com.github.retrooper.packetevents.protocol.item.ItemStack) tooltip.invoke(badges, controlPacket, true);
        check(view.getComponent(lore).equals(controlPacket.getComponent(lore)),
                "Vehicle menu control keeps its own lore without a sale price");
        var canister = io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(
                game.items().create("rhydonium_canister"));
        var itemView = (com.github.retrooper.packetevents.protocol.item.ItemStack) tooltip.invoke(badges, canister, false);
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        check(itemView.getComponent(lore).orElseThrow().getLines().stream().map(plain::serialize)
                .anyMatch(line -> line.startsWith("[Price]")), "A real canister still shows its Jawa sell price");
    }

    void jump() throws ReflectiveOperationException {
        Bukkit.getPluginCommand("vehicle").execute(crew.getFirst(),"vehicle",new String[]{"menu"});
        var seats = crew.getFirst().getOpenInventory().getTopInventory();
        int navigationSlot = seats.getSize() - 9;
        int vehicleSlot = seats.getSize() - 1;
        borders(seats, navigationSlot, vehicleSlot);
        if (seats.getSize() == 45) {
            var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
            int[] slots = {12, 14, 19, 20, 21, 23, 24, 25};
            for (int i = 0; i < slots.length; i++) {
                var head = seats.getItem(slots[i]);
                check(head.getType() == Material.PLAYER_HEAD, "U-wing seat at " + slots[i]);
                var label = plain.serialize(head.getItemMeta().displayName());
                if (i < crew.size()) check(label.contains(crew.get(i).getName()), "U-wing seat occupant at " + slots[i]);
                if (i >= 2) check(label.contains("Passenger seat " + (i - 1)), "Numbered cabin seat");
            }
            check(seats.getItem(22).getType() == Material.GRAY_STAINED_GLASS_PANE
                    && seats.getItem(30).getType() == Material.GRAY_STAINED_GLASS_PANE
                    && seats.getItem(32).getType() == Material.GRAY_STAINED_GLASS_PANE
                    && seats.getItem(vehicleSlot).getItemMeta().getItemModel()
                    .equals(NamespacedKey.fromString("mandomc:vehicles/uwing")), "U-wing aisle and lower controls");
        }
        verifyMenuTooltip(seats.getItem(vehicleSlot));
        verifyMenuTooltip(seats.getItem(navigationSlot));
        var text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        check(text.serialize(seats.getItem(navigationSlot).getItemMeta().displayName()).equals("Hyperdrive"),
                "Pilots choose Hyperdrive");
        click(navigationSlot);
        check(text.serialize(crew.getFirst().getOpenInventory().title()).equals("Hyperdrive"), "Hyperdrive chart title");
        var map = crew.getFirst().getOpenInventory().getTopInventory();
        borders(map);
        check(map.getSize() == 54 && map.getItem(22).getType() == Material.ECHO_SHARD
                && map.getItem(32).getType() == Material.STICK && map.getItem(43).getType() == Material.STICK,
                "Galaxy chart layout and central tank");
        verifyMenuTooltip(map.getItem(22));
        click(crew.getFirst().getWorld().getKey().getKey().equals("mandalore_review") ? 43 : 32);
    }
    void arrivedWorld() throws Exception {
        for (Player p:crew) check(p.getWorld()==pad.getWorld()&&p.getGameMode()==GameMode.SPECTATOR,"World bridge "+p.getName());
        for(int i=0;i<7;i++) acknowledge(crew.get(i));
        var held=game.vehicles().entity(id).getLocation();
        later(18,()->{
            check(game.vehicles().entity(id).getLocation().distanceSquared(held)<.01,"Late rider holds arrival");
            check(crew.getLast().getSpectatorTarget() == null, "Camera waits for the last client");
            var last = crew.getLast();
            last.setSpectatorTarget(crew.getFirst());
            check(last.getSpectatorTarget() == null, "World handoff rejects spectator target changes");
            check(!last.teleport(pad), "World handoff rejects manual teleports");
            acknowledge(last);
            later(15, () -> {
                check(crew.getFirst().getSpectatorTarget() instanceof org.bukkit.entity.ItemDisplay,
                        "Destination camera attached after delivery");
                check(renderedSeats("uwing").isEmpty(), "Arrival model also hides the ship seat stands");
                var scenery = spacePanels(held);
                check(scenery.size() == 15 && scenery.stream().allMatch(e -> !e.isVisibleByDefault()
                        && !newcomer.canSee(e)), "The orbital sky and planet are private to the flight");
            });
            later(73, () -> {
                check(game.vehicles().entity(id).getLocation().distanceSquared(held) > 4, "Ship flies into the planet");
                check(spacePanels(held).stream().filter(e -> flightGlyph(e) >= 0xe033 && flightGlyph(e) <= 0xe035
                        && Byte.toUnsignedInt(e.getTextOpacity()) > 128).count() == 6, "Mandalore's six faces are visible");
            });
            later(175, () -> check(spacePanels(held).isEmpty(), "Orbital scenery removed before touchdown"));
            later(279,this::finished);
        });
    }
    private static char flightGlyph(org.bukkit.entity.TextDisplay panel) {
        return ((net.kyori.adventure.text.TextComponent) panel.text()).content().charAt(0);
    }

    List<org.bukkit.entity.TextDisplay> spacePanels(Location at) {
        return at.getWorld().getEntitiesByClass(org.bukkit.entity.TextDisplay.class).stream()
                .filter(e -> e.getLocation().distanceSquared(at) < 6400 && e.text() != null
                        && net.kyori.adventure.key.Key.key("mandomc:flight").equals(e.text().font())).toList();
    }
    void finished() throws Exception {
        var v=game.vehicles();var entity=v.entity(id);
        check(newcomer.getWorld() == origin.getWorld()
                && newcomer.getLocation().distanceSquared(v.navigation().cantina()) < 2
                && !net.mandomc.gameplay.tutorial.TutorialInventory.active(newcomer),
                "First-join pack completion leaves player inside cantina");
        check(entity.getWorld()==pad.getWorld() && entity.getLocation().distanceSquared(pad)<2,"Touchdown");
        for(Player p:crew) check(p.getGameMode()==GameMode.ADVENTURE && v.occupant(id,p.getUniqueId()),"Restored rider "+p.getName());
        checkParked("uwing", crew.getFirst(), pad);
        check(storedFuel()==110,"Single per-ship charge");
        check(renderedSeats("uwing").size()==8, "Touchdown restores the eight seat helpers");
        check(assignments.equals(seats()),"Exact gunner, pilot and passenger seats restored");
        Bukkit.getPluginCommand("vehicle").execute(crew.getFirst(),"vehicle",new String[]{"menu"});
        click(32);click(43);
        later(201,()->{
            check(crew.getFirst().getWorld()==origin.getWorld(),"Return departs Mandalore");
            var obstacle = origin.clone().add(0, 4, 0).getBlock();
            var original = obstacle.getBlockData();
            obstacle.setType(Material.GLASS, false);
            for (Player rider : crew) acknowledge(rider);
            later(10, () -> {
                obstacle.setBlockData(original, false);
                check(storedFuel()==110 && v.entity(id).getWorld()==pad.getWorld(),"Interrupted return refunds and restores origin");
                check(assignments.equals(seats()),"Interrupted return restores exact seats");
                for(Player p:crew) check(p.getGameMode()==GameMode.ADVENTURE,"No stranded spectator");
                jump();
                later(8, () -> {
                    var rider = crew.getLast();
                    new org.bukkit.event.player.PlayerQuitEvent(rider, (net.kyori.adventure.text.Component)null).callEvent();
                    check(storedFuel()==110 && v.entity(id).getWorld()==pad.getWorld(), "Disconnect retains fuel and ship");
                    for (var remaining : crew.subList(0,crew.size()-1))
                        check(remaining.getGameMode()==GameMode.ADVENTURE && v.occupant(id,remaining.getUniqueId()),
                                "Other riders regain their seats on interruption");
                    new org.bukkit.event.player.PlayerJoinEvent(rider, (net.kyori.adventure.text.Component)null).callEvent();
                    later(30, () -> {
                        check(rider.getGameMode()==GameMode.ADVENTURE && assignments.equals(seats()), "Reconnect restores the assigned seat");
                        check(renderedSeats("uwing").size()==8, "An interrupted flight restores all eight mount helpers");
                        saveRestart();
                    });
                });
            });
        });
    }
    void saveRestart() throws Exception {
            var mark=new Properties();
            mark.setProperty("owner",crew.getFirst().getUniqueId().toString());mark.setProperty("id",id.toString());
            mark.setProperty("checks",""+checks);
            java.nio.file.Files.createDirectories(getDataFolder().toPath());
            try(var out=java.nio.file.Files.newOutputStream(restartFile())) {mark.store(out,"Flight restart fixture");}
            getLogger().info("FLIGHT PROBE RESTART READY "+checks+" checks");
            actors.close();Bukkit.shutdown();
    }
}
