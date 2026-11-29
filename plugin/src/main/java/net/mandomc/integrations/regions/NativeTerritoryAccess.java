package net.mandomc.integrations.regions;

import net.mandomc.gameplay.clans.ClanProtection;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.territory.TerritoryService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Stateless compatibility boundary for existing gameplay adapters. Missing authority fails closed. */
public final class NativeTerritoryAccess {
    private NativeTerritoryAccess() {}
    public static TerritoryService current() {
        return Bukkit.getServicesManager().load(TerritoryService.class);
    }

    public static boolean mayPlace(Player player, Location location, boolean allowStaffOverride) {
        var territory = current();
        if (territory == null) return false;
        if (allowStaffOverride && player.getGameMode() == GameMode.CREATIVE && player.hasPermission("mandomc.territory.edit")) return true;
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        return territory.edits(location) && ClanProtection.mayPlace(clans, player, location);
    }
}
