package net.mandomc.verification;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.clans.ClanState;
import net.mandomc.gameplay.territory.ChunkAtlas;
import net.mandomc.gameplay.trophies.RancorTrophies;
import net.mandomc.gameplay.trophies.TrophyJournal;
import net.mandomc.integrations.regions.NativeTerritoryAccess;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

/** Exercise the native E-Web preview and placement at the probe's four-chunk junction. */
public final class EWebTerritoryChecks {
    private int checks;

    public static int run(Plugin probe, MandoPlugin mando, RancorTrophies placements,
                          NativeProbePlayers actors, Player player, Block floor) throws Exception {
        return new EWebTerritoryChecks().scenarios(probe, mando, placements, actors, player, floor);
    }

    private int scenarios(Plugin probe, MandoPlugin mando, RancorTrophies placements,
                          NativeProbePlayers actors, Player player, Block floor) throws Exception {
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        var state = clans.state();
        var corners = new ArrayList<ClanState.Chunk>();
        for (int x = -1; x <= 0; x++) for (int z = -1; z <= 0; z++) {
            var tile = floor.getRelative(x, 0, z);
            corners.add(new ClanState.Chunk(tile.getWorld().getKey().toString(), tile.getX() >> 4, tile.getZ() >> 4));
        }
        check(corners.stream().distinct().count() == 4 && corners.stream().noneMatch(state.claims::containsKey),
                "four independent Wilderness chunks under the floor");
        check(state.member(player.getUniqueId()) == null, "gunner begins without a clan");
        var original = player.getGameMode();
        var permission = player.addAttachment(probe, "mandomc.territory.edit", true);
        var own = state.create("EW" + suffix(), player.getUniqueId(), 1);
        var other = state.create("EW" + suffix(), UUID.randomUUID(), 1);
        try {
            preview(placements, player, floor, true);
            for (var corner : corners) state.claim(own, corner, 4, clans::wilderness);
            preview(placements, player, floor, true);
            for (var corner : corners) state.claims.remove(corner);
            for (var corner : corners) {
                state.claim(other, corner, 4, clans::wilderness);
                preview(placements, player, floor, false);
                rejected(placements, actors, player, floor);
                state.unclaim(other, corner);
            }
            state.join(own, UUID.randomUUID(), 4, 1);
            state.join(other, UUID.randomUUID(), 4, 1);
            state.formAlliance(own, other);
            state.claim(other, corners.getFirst(), 4, clans::wilderness);
            preview(placements, player, floor, false);
            rejected(placements, actors, player, floor);
            player.setGameMode(GameMode.CREATIVE);
            check(player.hasPermission("mandomc.territory.edit"), "creative fixture has general build override");
            preview(placements, player, floor, false);
            rejected(placements, actors, player, floor);
            zones(mando, player);
        } finally {
            player.setGameMode(original);
            player.removeAttachment(permission);
            state.remove(other);
            state.remove(own);
        }
        preview(placements, player, floor, true);
        return checks;
    }

    private static String suffix() { return UUID.randomUUID().toString().substring(0, 8); }

    private void preview(RancorTrophies placements, Player player, Block floor, boolean allowed) throws Exception {
        var field = RancorTrophies.class.getDeclaredField("previews");
        field.setAccessible(true);
        var previews = field.get(placements);
        // Refresh in the current tick so temporary test claims never reach the background save timer.
        var refresh = previews.getClass().getDeclaredMethod("refresh", Player.class);
        refresh.setAccessible(true);
        refresh.invoke(previews, player);
        String model = "mandomc:placement/" + (allowed ? "blue" : "red") + "/cannon/e_web";
        var anchors = floor.getWorld().getNearbyEntities(floor.getLocation().add(.5, 1.5, .5), 2, 2, 2).stream()
                .filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast)
                .filter(player::canSee)
                .map(display -> String.valueOf(display.getItemStack().getItemMeta().getItemModel()))
                .filter(key -> key.startsWith("mandomc:placement/")).toList();
        check(anchors.equals(List.of(model)), "territory hologram expected " + model + ", got " + anchors);
    }

    private void rejected(RancorTrophies placements, NativeProbePlayers actors, Player player, Block floor) throws Exception {
        var anchor = floor.getRelative(BlockFace.UP);
        var kit = player.getInventory().getItemInMainHand().clone();
        actors.drainActionBars(player);
        placements.place(player, anchor, EquipmentSlot.HAND);
        var responses = actors.drainActionBars(player).stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
        check(responses.stream().anyMatch(message -> message.contains("your clan")), "claim denial was sent: " + responses);
        check(kit.equals(player.getInventory().getItemInMainHand()) && anchor.isEmpty()
                && placements.journal().at(new TrophyJournal.Cell(anchor.getWorld().getKey().toString(),
                        anchor.getX(), anchor.getY(), anchor.getZ())) == null, "denial retains kit and leaves footprint empty");
    }

    private void zones(MandoPlugin mando, Player player) {
        var map = YamlConfiguration.loadConfiguration(new File(mando.getDataFolder(), "territory/maps.yml"));
        var atlas = ChunkAtlas.read(map);
        var world = Bukkit.getWorld(NamespacedKey.fromString(atlas.world()));
        for (char zone : new char[] {'S', 'W'}) {
            var row = atlas.rows().stream().filter(cells -> cells.indexOf(zone) >= 0).findFirst().orElseThrow();
            int x = (atlas.minX() + row.indexOf(zone)) * 16;
            int z = (atlas.minZ() + atlas.rows().indexOf(row)) * 16;
            var site = new Location(world, x, 100, z);
            check(!NativeTerritoryAccess.mayPlace(player, site, false), "protected map zone denies E-Web: " + zone);
        }
        var hub = Bukkit.getWorld(NamespacedKey.minecraft("spawnworld"));
        check(hub != null && !NativeTerritoryAccess.mayPlace(player, new Location(hub, 0, 100, 0), false),
                "whole-world hub denies E-Web even with general creative build override");
    }

    private void check(boolean ok, String fact) {
        if (!ok) throw new AssertionError(fact);
        checks++;
    }
}
