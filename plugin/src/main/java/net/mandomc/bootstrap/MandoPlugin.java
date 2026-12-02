package net.mandomc.bootstrap;

import java.io.File;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.mandomc.gameplay.arrival.ArrivalDestinations;
import net.mandomc.gameplay.arrival.ArrivalListener;
import net.mandomc.gameplay.arrival.ArrivalSettings;
import net.mandomc.gameplay.blasters.DevBlasterGallery;
import net.mandomc.integrations.regions.NativeArrivalProtection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class MandoPlugin extends JavaPlugin implements Listener {
    private net.mandomc.integrations.discord.DiscordBridge discord;
    private net.mandomc.integrations.discord.DiscordLinkDroid discordDroid;
    public net.mandomc.integrations.discord.DiscordLinkDroid discordDroid() { return discordDroid; }
    private net.mandomc.gameplay.ranks.RankService ranks;
    private net.mandomc.gameplay.admin.StaffMode staff;
    private net.mandomc.integrations.paper.InventoryBadges inventoryBadges;
    private net.mandomc.integrations.paper.BlasterPackets blasterPackets;
    private net.mandomc.integrations.permissions.WorldEditRanks worldEditRanks;
    private net.mandomc.gameplay.mobs.MobExperience mobExperience;
    private net.mandomc.gameplay.tactical.TacticalGuide tacticalGuide;
    private net.mandomc.gameplay.worlds.MandaloreBiomes mandaloreBiomes;

    public java.util.List<String> guideBiomes(String planet) {
        return tacticalGuide == null ? java.util.List.of() : tacticalGuide.biomeNames(planet);
    }
    private net.mandomc.gameplay.spawners.MobSpawners spawners;
    private net.mandomc.gameplay.jawa.JawaTraders jawas;
    public net.mandomc.gameplay.jawa.JawaTraders jawas() { return jawas; }
    private net.mandomc.gameplay.credits.CreditService credits;
    private net.mandomc.gameplay.hud.PlayerHud hud;
    public net.mandomc.gameplay.ranks.RankService ranks() { return ranks; }
    public net.mandomc.gameplay.credits.CreditService credits() { return credits; }
    public net.mandomc.gameplay.hud.PlayerHud hud() { return hud; }
    private net.mandomc.gameplay.combat.CombatService combat;
    private net.mandomc.gameplay.combat.CombatBarrier barrier;
    public net.mandomc.gameplay.combat.CombatBarrier barrier() { return barrier; }
    private net.mandomc.gameplay.arrival.StarterKit starterKit;
    private net.mandomc.gameplay.rules.SurvivalRules rules;
    public net.mandomc.gameplay.combat.CombatService combat() { return combat; }
    public net.mandomc.gameplay.arrival.StarterKit starterKit() { return starterKit; }
    public net.mandomc.gameplay.rules.SurvivalRules rules() { return rules; }
    private net.mandomc.gameplay.mobs.SandySpawns mobs;
    public net.mandomc.gameplay.mobs.SandySpawns mobs() { return mobs; }
    private net.mandomc.gameplay.events.EventManager events;
    private net.mandomc.gameplay.travel.WarpService warps;
    public net.mandomc.gameplay.events.EventManager events() { return events; }
    public net.mandomc.gameplay.travel.WarpService warps() { return warps; }
    public net.mandomc.gameplay.travel.TeleportService travel() { return travel; }
    public net.mandomc.gameplay.territory.TerritoryService territories() { return territories; }
    private net.mandomc.gameplay.territory.TerritoryService territories;
    private net.mandomc.gameplay.worlds.WorldService worlds;
    private net.mandomc.commands.CommandBindings commandBindings;
    private net.mandomc.gameplay.admin.AdminService admin;
    private net.mandomc.gameplay.travel.TeleportRequests requests;
    private net.mandomc.gameplay.travel.PersonalTravel personal;
    public net.mandomc.gameplay.worlds.WorldService worlds() { return worlds; }
    public net.mandomc.gameplay.admin.AdminService admin() { return admin; }
    public net.mandomc.gameplay.travel.TeleportRequests requests() { return requests; }
    public net.mandomc.gameplay.travel.PersonalTravel personal() { return personal; }
    private net.mandomc.gameplay.vehicles.VehicleService vehicles;
    private net.mandomc.gameplay.explosions.TemporaryExplosions explosions;
    private net.mandomc.gameplay.vehicles.VehicleCannons vehicleCannons;
    private net.mandomc.gameplay.vehicles.VehicleRepairs vehicleRepairs;
    public net.mandomc.gameplay.vehicles.VehicleCannons vehicleCannons() { return vehicleCannons; }
    public net.mandomc.gameplay.vehicles.VehicleRepairs vehicleRepairs() { return vehicleRepairs; }
    private net.mandomc.gameplay.trophies.EWebCannons eWebCannons;
    private net.mandomc.gameplay.trophies.FuelStations fuelStations;
    public net.mandomc.gameplay.vehicles.VehicleService vehicles() { return vehicles; }
    public net.mandomc.gameplay.explosions.TemporaryExplosions explosions() { return explosions; }
    private net.mandomc.gameplay.tutorial.InteractiveTutorial tutorial;
    public net.mandomc.gameplay.tutorial.InteractiveTutorial tutorial() { return tutorial; }
    private ArrivalListener arrival;
    private ArrivalDestinations destinations;
    private boolean failed;
    private net.mandomc.gameplay.boba.BobaEquipment bobaEquipment;
    private net.mandomc.gameplay.boba.JetpackEquipmentMenu bobaEquipmentMenu;
    public net.mandomc.gameplay.boba.BobaEquipment bobaEquipment() { return bobaEquipment; }
    private net.mandomc.gameplay.mobs.RancorSlam rancorSlam;
    private net.mandomc.gameplay.mobs.BosskDioxis bosskDioxis;
    private net.mandomc.integrations.weapons.BosskAim bosskAim;
    public net.mandomc.gameplay.mobs.BosskDioxis bosskDioxis(){return bosskDioxis;}
    private net.mandomc.gameplay.saber.SaberWorkbench forge;
    public net.mandomc.gameplay.saber.SaberWorkbench forge(){return forge;}
    private net.mandomc.gameplay.enchantments.EnchantmentService enchantments;
    public net.mandomc.gameplay.enchantments.EnchantmentService enchantments(){return enchantments;}
    private net.mandomc.gameplay.guide.ProtocolDroid droid;
    public net.mandomc.gameplay.guide.ProtocolDroid droid(){return droid;}
    private net.mandomc.gameplay.saber.SaberService sabers;
    private net.mandomc.integrations.weapons.SaberProjectiles saberProjectiles;
    public net.mandomc.integrations.weapons.SaberProjectiles saberProjectiles() { return saberProjectiles; }
    public net.mandomc.gameplay.saber.SaberService sabers() { return sabers; }
    private net.mandomc.gameplay.items.ItemCatalog items;
    private DevBlasterGallery blasterGallery;
    private net.mandomc.commands.ItemCommand itemCommands;
    private net.mandomc.gameplay.items.CraftingRecipes craftingRecipes;
    private net.mandomc.gameplay.items.RecipeGuide recipeGuide;

    public net.mandomc.gameplay.items.ItemCatalog items() {
        return items;
    }
    private net.mandomc.gameplay.travel.TeleportService travel;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        for (var name : new String[] {"tutorial"}) {
            Objects.requireNonNull(getCommand(name)).setExecutor((sender, command, label, arguments) -> {
                sender.sendMessage(Component.text("Travel is unavailable. Please contact a server administrator."));
                return true;
            });
        }
        try {
            net.mandomc.config.ConfigFiles.migrate(this);
            if (getConfig().getInt("schema-version", -1) != 1) {
                throw new IllegalArgumentException("config.yml: unsupported schema-version; expected 1");
            }
            if (!new File(getDataFolder(), "language/messages.yml").isFile()) {
                saveResource("language/messages.yml", false);
            }
            var language = new YamlConfiguration();
            language.load(new File(getDataFolder(), "language/messages.yml"));
            // New message keys fall back to bundled defaults without overwriting operator translations.
            try (var reader = new java.io.InputStreamReader(Objects.requireNonNull(getResource("language/messages.yml")),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                language.setDefaults(YamlConfiguration.loadConfiguration(reader));
            }
            territories = new net.mandomc.gameplay.territory.TerritoryService(this,
                    loadFeature("territory/maps.yml"), loadFeature("language/territory.yml"));
            new net.mandomc.integrations.weapons.TerritoryWeapons(this, territories);
            worlds = new net.mandomc.gameplay.worlds.WorldService(this, loadFeature("worlds/worlds.yml"));
            mandaloreBiomes = new net.mandomc.gameplay.worlds.MandaloreBiomes(this);
            var root = new net.mandomc.commands.RootCommand(this, sender -> {
                try {
                    if (failed) {
                        throw new IllegalStateException("Arrival setup failed; see the server log and restart after repair.");
                    }
                    if (destinations != null) {
                        destinations.validate();
                        sender.sendMessage(Component.text("MandoMC arrival ready: " + destinations.spawn()
                                + (destinations.hasSurvival() ? " -> " + destinations.survival() : "")));
                    } else {
                        sender.sendMessage(Component.text("MandoMC foundation enabled; arrival is disabled."));
                    }
                } catch (IllegalStateException error) {
                    sender.sendMessage(Component.text(error.getMessage()));
                }
            }, sender -> sender.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                    .deserialize(Objects.requireNonNull(language.getString("items.denied")))));
            ranks = new net.mandomc.gameplay.ranks.RankService(this, loadFeature("ranks/ranks.yml"));
            if (getServer().getPluginManager().isPluginEnabled("WorldEdit"))
                worldEditRanks = new net.mandomc.integrations.permissions.WorldEditRanks(this, ranks);
            new net.mandomc.commands.RankCommands(root, ranks, language.getConfigurationSection("ranks"));
            credits = new net.mandomc.gameplay.credits.CreditService(this, loadFeature("economy/credits.yml"));
            var discordDefaults = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                    Objects.requireNonNull(getResource("language/discord.yml")), java.nio.charset.StandardCharsets.UTF_8));
            Objects.requireNonNull(getCommand("discord")).setExecutor((sender, command, label, args) -> {
                sender.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                        .deserialize(discordDefaults.getString("unavailable")));
                return true;
            });
            try {
                var discordMessages = loadFeature("language/discord.yml");
                discordMessages.setDefaults(discordDefaults);
                var discordConfig = loadFeature("integrations/discord.yml");
                if (discordConfig.getBoolean("enabled", false)) {
                    discord = new net.mandomc.integrations.discord.DiscordBridge(this, ranks, credits, discordConfig, discordMessages);
                    getLogger().info("Discord bridge ready: outbound account linking, status and explicit two-way rank synchronization.");
                }
            } catch (Exception error) {
                getLogger().warning("Discord bridge could not start. Check its endpoint, role mapping and private secret; gameplay remains available.");
            }
            for (var resource : new String[] {"items/catalog.yml", "items/definitions/e-web.yml", "items/definitions/fueling.yml", "items/definitions/spawners.yml", "items/definitions/koth.yml", "items/definitions/vehicles.yml", "items/definitions/crates-sign.yml", "items/definitions/building-signs.yml", "items/definitions/vehicle-ammo.yml", "items/definitions/legacy.yml", "items/definitions/robes.yml", "items/definitions/materials.yml", "items/definitions/sabers.yml", "items/definitions/saber-parts.yml", "items/definitions/tusken.yml", "items/definitions/jabba.yml", "items/definitions/jabba-loot.yml", "items/definitions/dioxis.yml", "items/definitions/thermal-detonator.yml", "items/definitions/boba-equipment.yml", "items/definitions/beskar.yml", "items/definitions/massiff.yml", "mobs/drops/massiff.yml", "items/definitions/dewback.yml", "mobs/drops/dewback.yml", "combat/sabers.yml"}) {
                if (!new File(getDataFolder(), resource).isFile()) saveResource(resource, false);
            }
            // Add only missing badges and vendor registrations; preserve local overrides.
            var presentation = new YamlConfiguration();
            var presentationFile = new File(getDataFolder(), "items/catalog.yml");
            presentation.load(presentationFile);
            try (var reader = new java.io.InputStreamReader(Objects.requireNonNull(getResource("items/catalog.yml")), java.nio.charset.StandardCharsets.UTF_8)) {
                var defaults = YamlConfiguration.loadConfiguration(reader);
                for (String group : new String[] {"rarities", "categories", "external-items"}) {
                    for (String key : Objects.requireNonNull(defaults.getConfigurationSection(group)).getKeys(false)) {
                        String path = group + "." + key;
                        if (!presentation.contains(path)) presentation.set(path, defaults.get(path));
                    }
                }
                if ("<gold>VEHICLE".equals(presentation.getString("categories.vehicles"))) {
                    presentation.set("categories.vehicles", defaults.get("categories.vehicles"));
                }
            }
            presentation.save(presentationFile);
            var blasterHands = new net.mandomc.integrations.weapons.BlasterHands(this,
                    Objects.requireNonNull(presentation.getConfigurationSection("external-items")));
            var playerBlasterDamage = new net.mandomc.integrations.weapons.PlayerBlasterDamage(this,
                    Objects.requireNonNull(loadFeature("combat/player-blasters.yml").getConfigurationSection("base-damage")));
            new net.mandomc.integrations.weapons.RelbySplash(this);
            var heatGauge = new net.mandomc.gameplay.blasters.HeatGauge(
                    Objects.requireNonNull(language.getConfigurationSection("blaster-heat")));
            var cooling = new net.mandomc.integrations.weapons.BlasterCooling(this, heatGauge,
                    Objects.requireNonNull(loadFeature("combat/blaster-heat.yml").getConfigurationSection("shots-to-overheat")),
                    (player, mainHand, stack) -> { if (inventoryBadges != null) inventoryBadges.fired(player, mainHand, stack); });
            if (getServer().getPluginManager().isPluginEnabled("packetevents")) {
                blasterPackets = new net.mandomc.integrations.paper.BlasterPackets(this, cooling);
            }
            getLogger().info("Blaster controls ready: per-weapon heat and active cooling.");
            items = new net.mandomc.gameplay.items.ItemCatalog(getDataFolder().toPath(),
                    new net.mandomc.integrations.weapons.WeaponMechanicsItems()::generate);
            var eWeb = new net.mandomc.gameplay.trophies.EWebWeapon(territories,
                    () -> getServer().getServicesManager().load(net.mandomc.gameplay.clans.ClanService.class),
                    loadFeature("combat/e-web.yml"));
            items.categoryPresentation("weapons", (id, stack) -> {
                if ("e_web_cannon".equals(id)) eWeb.describe(stack);
                else blasterHands.suppressAttackSwing(stack);
            });
            itemCommands = new net.mandomc.commands.ItemCommand(this, items, language, root);
            try {
                items.reload();
                new net.mandomc.gameplay.items.ItemPresentationRefresh(this, items);
                getLogger().info("Loaded " + items.ids().size() + " custom items.");
            } catch (Exception error) {
                getLogger().severe("Custom items unavailable; repair config and /mandomc items reload: " + error.getMessage());
            }
            var hideConfig = loadFeature("mobs/drops/bantha.yml");
            var recipeConfig = loadFeature("items/recipes.yml");
            try (var reader = new java.io.InputStreamReader(java.util.Objects.requireNonNull(getResource("items/recipes.yml")),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                var defaults = YamlConfiguration.loadConfiguration(reader);
                // Recipe registration enumerates explicit children, including on an existing server.
                if (!recipeConfig.contains("recipes.e_web_cannon")) {
                    recipeConfig.set("recipes.e_web_cannon", defaults.get("recipes.e_web_cannon"));
                }
                for (String hilt : net.mandomc.gameplay.saber.SaberDesigns.HILTS) {
                    String path = "recipes." + hilt;
                    if (!recipeConfig.contains(path)) recipeConfig.set(path, defaults.get(path));
                }
                recipeConfig.setDefaults(defaults);
            }
            var saberConfig = loadFeature("combat/sabers.yml");
            try (var reader = new java.io.InputStreamReader(Objects.requireNonNull(getResource("combat/sabers.yml")),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                var defaults = YamlConfiguration.loadConfiguration(reader).getConfigurationSection("variants");
                for (String id : defaults.getKeys(false)) {
                    String path = "variants." + id;
                    if (!saberConfig.contains(path)) saberConfig.set(path, defaults.get(id));
                }
            }
            var saberSettings = net.mandomc.gameplay.saber.SaberSettings.read(saberConfig);
            var saberDesigns = new net.mandomc.gameplay.saber.SaberDesigns(
                    loadFeature("equipment/saber-designs.yml"));
            saberDesigns.validate(items, saberSettings);
            craftingRecipes = new net.mandomc.gameplay.items.CraftingRecipes(this, items, recipeConfig, saberDesigns);
            sabers = new net.mandomc.gameplay.saber.SaberService(this, items,
                    saberSettings, language.getConfigurationSection("sabers"));
            saberProjectiles = new net.mandomc.integrations.weapons.SaberProjectiles(this, sabers);
            enchantments = new net.mandomc.gameplay.enchantments.EnchantmentService(
                    this, items, loadFeature("equipment/enchantments.yml"), saberDesigns);
            getLogger().info("Enchantments ready: approved table pool, Endurance, Recovery and book descriptions.");
            new net.mandomc.integrations.packs.SaberPack(this, saberConfig.getConfigurationSection("upstream-pack"));
            getLogger().info("Vader saber enabled: native melee, guard, reflection and bounded throws.");
            var combatConfig = loadFeature("combat/combat.yml");
            combat = new net.mandomc.gameplay.combat.CombatService(this, combatConfig,
                    language.getConfigurationSection("combat"), sabers::finish);
            hud = new net.mandomc.gameplay.hud.PlayerHud(this, loadFeature("interface/hud.yml"), combat, ranks, credits);
            var boundaryProtection = new net.mandomc.integrations.regions.SaberProtection();
            barrier = new net.mandomc.gameplay.combat.CombatBarrier(this, combat,
                    location -> !boundaryProtection.allowed(location), combatConfig.getConfigurationSection("barrier"),
                    language.getString("combat.barrier-denied"));
            rules = new net.mandomc.gameplay.rules.SurvivalRules(this, loadFeature("rules/survival.yml"),
                    language.getConfigurationSection("rules"), sabers::isSaber, items);
            starterKit = new net.mandomc.gameplay.arrival.StarterKit(this, items, loadFeature("arrival/starter-kit.yml"),
                    language.getString("starter-kit.received"));
            getLogger().info("Combat basics ready: shared combat tag, logout death, survival rules and first-join kit.");
            if(getServer().getPluginManager().isPluginEnabled("ModelEngine") && getServer().getPluginManager().isPluginEnabled("MythicMobs"))
                new net.mandomc.integrations.mobs.HostileFacing(this,root);
            var rancorConfig=loadFeature("mobs/rancor.yml");
            if(rancorConfig.getBoolean("enabled",false)) {
                var rancorMobs=new net.mandomc.integrations.mobs.MythicMobAccess();
                rancorSlam=new net.mandomc.gameplay.mobs.RancorSlam(this,
                        net.mandomc.gameplay.mobs.RancorSlamSettings.read(rancorConfig.getConfigurationSection("slam")),
                        rancorMobs::type,boundaryProtection::allowed,root);
            }
            var vehicleProtection = new net.mandomc.integrations.regions.VehicleProtection();
            explosions = new net.mandomc.gameplay.explosions.TemporaryExplosions(this,
                    net.mandomc.gameplay.explosions.BlastSettings.read(loadFeature("worlds/explosions.yml")), vehicleProtection::blocks);
            var thermal = new net.mandomc.gameplay.explosions.ThermalDetonations(this, explosions, vehicleProtection::blocks);
            var bosskConfig=loadFeature("mobs/bossk.yml");
            var grenadeSettings = bosskConfig.getConfigurationSection("dioxis");
            if (grenadeSettings == null && !bosskConfig.getBoolean("enabled")) {
                try (var defaults = new java.io.InputStreamReader(Objects.requireNonNull(getResource("mobs/bossk.yml")), java.nio.charset.StandardCharsets.UTF_8)) {
                    grenadeSettings = YamlConfiguration.loadConfiguration(defaults).getConfigurationSection("dioxis");
                }
            }
            bosskDioxis = new net.mandomc.gameplay.mobs.BosskDioxis(this,
                    net.mandomc.gameplay.mobs.DioxisSettings.read(grenadeSettings),
                    boundaryProtection::allowed, combat::tag, items, thermal);
            if(bosskConfig.getBoolean("enabled",false)) {
                var bosskMobs=new net.mandomc.integrations.mobs.MythicMobAccess();
                new net.mandomc.integrations.weapons.BosskShotDamage(this,bosskMobs::type,boundaryProtection::allowed,
                        net.mandomc.gameplay.mobs.BosskShotSettings.read(bosskConfig.getConfigurationSection("shooting")));
                var bosskPose=new net.mandomc.integrations.models.BosskMuzzle();
                bosskAim=new net.mandomc.integrations.weapons.BosskAim(this,root,bosskMobs::type,boundaryProtection::allowed,bosskPose);
                bosskDioxis.enableBossk(root, bosskMobs::type, bosskPose::position);
                new net.mandomc.integrations.mobs.BosskCombat(this,items,bosskMobs::type,boundaryProtection::allowed);
            }
            bobaEquipment = new net.mandomc.gameplay.boba.BobaEquipment(this, items,
                    net.mandomc.gameplay.boba.BobaEquipmentSettings.read(loadFeature("equipment/boba.yml")),
                    language.getConfigurationSection("boba-equipment"), boundaryProtection::allowed);
            bobaEquipmentMenu = new net.mandomc.gameplay.boba.JetpackEquipmentMenu(this, items, bobaEquipment,
                    language.getConfigurationSection("boba-equipment"));
            bobaEquipmentMenu.register(root);
            getLogger().info("Boba equipment ready: Jetpack enchantment and flamethrower.");
            var jabbaConfig = loadFeature("mobs/drops/jabba.yml");
            var jabbaDrops = jabbaConfig.getBoolean("enabled", false)
                    ? net.mandomc.gameplay.mobs.JabbaDropsSettings.read(jabbaConfig) : null;
            if (jabbaDrops != null) {
                new net.mandomc.integrations.mobs.JabbaDrops(this, items, jabbaDrops);
                getLogger().info("Jabba generic guard drops ready; dungeon spawning is not enabled.");
            }
            var guideMobs = new net.mandomc.integrations.mobs.MythicMobAccess();
            new net.mandomc.integrations.models.TwilekModels(this, guideMobs::type);
            var mobConfig = loadFeature("mobs/spawning.yml");
            var spawnerConfig = loadFeature("mobs/spawners.yml");
            var guideDrops = new net.mandomc.gameplay.tactical.TacticalDrops(mobConfig,
                    hideConfig.getConfigurationSection("drops"), loadFeature("mobs/drops/dewback.yml"),
                    loadFeature("mobs/drops/massiff.yml"), spawnerConfig, jabbaDrops,
                    guideMobs.dropDefinitions("Bossk"), bosskConfig.getBoolean("enabled", false));
            var tacticalLanguage = loadFeature("language/tactical-guide.yml");
            try (var defaults = new java.io.InputStreamReader(Objects.requireNonNull(getResource("language/tactical-guide.yml")),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                tacticalLanguage.setDefaults(YamlConfiguration.loadConfiguration(defaults));
            }
            tacticalGuide = new net.mandomc.gameplay.tactical.TacticalGuide(this, loadFeature("mobs/tactical-guide.yml"),
                    tacticalLanguage, guideMobs::type, items, guideDrops);
            new net.mandomc.integrations.models.TacticalModelClicks(this, tacticalGuide::encounter);
            mobExperience = new net.mandomc.gameplay.mobs.MobExperience(this, loadFeature("mobs/experience.yml"),
                    tacticalGuide::combat);
            spawners = new net.mandomc.gameplay.spawners.MobSpawners(this, spawnerConfig);
            var jawaConfig = loadFeature("mobs/jawas.yml");
            var purchases = jawaConfig.getConfigurationSection("shop.purchases");
            if (purchases != null) {
                if (!purchases.contains("single_hilt") && purchases.contains("straight_hilt")) {
                    purchases.set("single_hilt", purchases.get("straight_hilt"));
                }
                for (String legacy : net.mandomc.gameplay.saber.SaberDesigns.LEGACY_HILTS) purchases.set(legacy, null);
            }
            jawas = new net.mandomc.gameplay.jawa.JawaTraders(this, jawaConfig, root);
            recipeGuide = new net.mandomc.gameplay.items.RecipeGuide(this, craftingRecipes, items, recipeConfig);
            if (mobConfig.getBoolean("enabled", false)) {
                var settings = net.mandomc.gameplay.mobs.SandySettings.read(mobConfig);
                var mythic = new net.mandomc.integrations.mobs.MythicMobAccess();
                new net.mandomc.integrations.mobs.MassiffDrops(this, items);
                new net.mandomc.integrations.mobs.DewbackDrops(this, items);
                HerdBootstrap.enable(this);
                new net.mandomc.integrations.weapons.MobWeaponDamage(this, mythic, settings);
                new net.mandomc.integrations.mobs.TuskenDrops(this, items,
                        mobConfig.getDouble("weapon-drops.chance", 0.10));
                new net.mandomc.integrations.mobs.BanthaDrops(this, items, hideConfig.getConfigurationSection("drops"));
                mobs = new net.mandomc.gameplay.mobs.SandySpawns(this, settings, mythic, jawas,
                        loadFeature("mobs/biome-encounters.yml"));
                getLogger().info("Sandy mobs ready: wildlife and Jawa traders use shared population limits.");
            }
            vehicles = new net.mandomc.gameplay.vehicles.VehicleService(this, items, combat,
                    new net.mandomc.integrations.models.ModelEngineVehicles(this), vehicleProtection, explosions,
                    language.getConfigurationSection("vehicles"));
            if (getServer().getPluginManager().isPluginEnabled("packetevents")) {
                inventoryBadges = new net.mandomc.integrations.paper.InventoryBadges(this, items,
                        new net.mandomc.gameplay.items.ItemTooltip(loadFeature("language/item-tooltips.yml"), jawas.sellPrices()),
                        sabers.settings(), explosions.settings(), vehicles.seatCounts());
            }
            var trophies = new net.mandomc.gameplay.trophies.RancorTrophies(this, items, (player, location) ->
                    net.mandomc.integrations.regions.NativeTerritoryAccess.mayPlace(player, location, true));
            eWebCannons = new net.mandomc.gameplay.trophies.EWebCannons(this, trophies, eWeb,
                    Objects.requireNonNull(language.getConfigurationSection("e-web")), heatGauge, explosions);
            new net.mandomc.integrations.weapons.EWebBlasterHits(this, eWebCannons.integrity(), playerBlasterDamage);
            fuelStations = new net.mandomc.gameplay.trophies.FuelStations(this, loadFeature("vehicles/fueling.yml"));
            getLogger().info("Rhydonium stations ready: claimed drills, live barrels and two spaceport pumps.");
            new net.mandomc.integrations.weapons.VehicleWeapons(this, vehicles, explosions);
            vehicleCannons = new net.mandomc.gameplay.vehicles.VehicleCannons(this, vehicles, items,
                    vehicleProtection, explosions, loadFeature("vehicles/weapons.yml"), language.getConfigurationSection("vehicles"), heatGauge);
            vehicleRepairs = new net.mandomc.gameplay.vehicles.VehicleRepairs(this, vehicles, items,
                    loadFeature("vehicles/repairs.yml"), language.getConfigurationSection("vehicles"));
            getLogger().info("Vehicles ready: speederbike, X-Wing, TIE Fighter and U-Wing; temporary explosions enabled.");
            var utilityConfig = loadFeature("admin/utilities.yml");
            if (utilityConfig.getInt("schema-version", -1) != 1) throw new IllegalArgumentException("admin/utilities.yml: expected schema-version 1");
            var utilityMessages = new net.mandomc.commands.CommandMessages(language);
            travel = new net.mandomc.gameplay.travel.TeleportService(this, loadFeature("travel/teleport.yml"), language, combat);
            getServer().getPluginManager().registerEvents(travel, this);
            personal = new net.mandomc.gameplay.travel.PersonalTravel(this, utilityConfig.getInt("homes-limit"), combat::tagged);
            requests = new net.mandomc.gameplay.travel.TeleportRequests(this, travel, combat, utilityMessages, utilityConfig);
            admin = new net.mandomc.gameplay.admin.AdminService(this, combat, utilityMessages);
            getServer().getPluginManager().registerEvents(new net.mandomc.commands.RetiredTravel(), this);
            new net.mandomc.commands.AdminCommands(this, admin, worlds, utilityMessages);
            commandBindings = new net.mandomc.commands.CommandBindings(this);
            blasterGallery = DevBlasterGallery.start(this, items);
            if (!getConfig().getBoolean("arrival.enabled", false)) {
                getLogger().info("Foundation enabled; arrival is disabled.");
                return;
            }
            var settings = new ArrivalSettings(getConfig().getString("arrival.spawn-world"),
                    getConfig().getString("arrival.survival-world"));
            destinations = new ArrivalDestinations(settings, new NativeArrivalProtection(), worlds::spawn, vehicles.navigation()::cantina);
            destinations.validate();
            arrival = new ArrivalListener(this, settings, destinations, language);
            getServer().getPluginManager().registerEvents(arrival, this);
            net.mandomc.commands.ArrivalCommands.register(this, arrival);
            warps = new net.mandomc.gameplay.travel.WarpService(this, destinations, loadFeature("travel/warps.yml"));
            events = new net.mandomc.gameplay.events.EventManager(this, warps);
            getLogger().info("Native events and hyperspace navigation ready.");
            tutorial = new net.mandomc.gameplay.tutorial.InteractiveTutorial(this, loadFeature("tutorial/tutorial.yml"));
            staff = new net.mandomc.gameplay.admin.StaffMode(this, loadFeature("admin/staff.yml"));
            starterKit.tutorialRequired(false);
            var workbench = loadFeature("equipment/saber-workbench.yml");
            try (var reader = new java.io.InputStreamReader(Objects.requireNonNull(getResource("equipment/saber-workbench.yml")),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                workbench.setDefaults(YamlConfiguration.loadConfiguration(reader));
            }
            forge = new net.mandomc.gameplay.saber.SaberWorkbench(this, workbench, saberDesigns);
            droid=new net.mandomc.gameplay.guide.ProtocolDroid(this,loadFeature("guide/protocol-droid.yml"));
            if (discord != null) discordDroid = new net.mandomc.integrations.discord.DiscordLinkDroid(this, discord, loadFeature("decor/discord-droid.yml"));
            getLogger().info("Gameplay upgrades ready: recipe search, encounter components, KOTH equipment, Saber Workbench and M4-ND.");
            getLogger().info("Interactive tutorial ready: private worlds, isolated inventory and once-only completion rewards.");
            getLogger().info("Arrival enabled: Tatooine cantina and vehicle hyperspace.");
        } catch (Exception | LinkageError error) {
            failed = true;
            getLogger().severe("Arrival unavailable; player logins blocked until repaired: " + error.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void blockUnconfiguredArrival(PlayerLoginEvent event) {
        if (failed) {
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER,
                    Component.text("Arrival is unavailable. Please contact a server administrator."));
        }
    }

    private YamlConfiguration loadFeature(String name) throws Exception {
        if (!new File(getDataFolder(), name).isFile()) saveResource(name, false);
        var config = new YamlConfiguration();
        config.load(new File(getDataFolder(), name));
        return config;
    }

    @Override
    public void onDisable() {
        if (blasterGallery != null) blasterGallery.close();
        if (eWebCannons != null) eWebCannons.close();
        if (fuelStations != null) fuelStations.close();
        if (blasterPackets != null) blasterPackets.close();
        if (inventoryBadges != null) inventoryBadges.close();
        if (discordDroid != null) discordDroid.close();
        if (discord != null) discord.close();
        if (droid != null) droid.close();
        if (forge != null) forge.close();
        if (enchantments != null) enchantments.close();
        if (staff != null) staff.close();
        if (tutorial != null) tutorial.close();
        if (hud != null) hud.close();
        if (mobExperience != null) mobExperience.close();
        if (tacticalGuide != null) tacticalGuide.close();
        if (spawners != null) spawners.close();
        if (mobs != null) mobs.close();
        if (mandaloreBiomes != null) mandaloreBiomes.close();
        if (jawas != null) jawas.close();
        if (credits != null) credits.close();
        if (worldEditRanks != null) worldEditRanks.close();
        if (ranks != null) ranks.close();
        if (vehicleRepairs != null) vehicleRepairs.close();
        if (vehicleCannons != null) vehicleCannons.close();
        if (vehicles != null) vehicles.close();
        if (explosions != null) explosions.close();
        if (bobaEquipmentMenu != null) bobaEquipmentMenu.close();
        if (bobaEquipment != null) bobaEquipment.close();
        if (commandBindings != null) commandBindings.close();
        if (territories != null) territories.close();
        if (requests != null) requests.close();
        if (admin != null) admin.close();
        if(rancorSlam!=null)rancorSlam.close();
        if(bosskDioxis!=null)bosskDioxis.close();
        if(bosskAim!=null)bosskAim.close();
        if (events != null) events.close();
        if (recipeGuide != null) recipeGuide.close();
        if (craftingRecipes != null) craftingRecipes.close();
        if (barrier != null) barrier.close();
        if (combat != null) combat.close();
        if (sabers != null) sabers.close();
        if (travel != null) travel.close();
        if (itemCommands != null) itemCommands.close();
    }
}
