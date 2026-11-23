package net.mandomc.commands;

import java.util.Locale;
import java.util.Set;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;

/** Some installed utility plugins also register these public routes, including namespaced aliases. */
public final class RetiredTravel implements Listener {
    private static final Set<String> ROUTES = Set.of("warp","warps","travel","spawn","home","homes","sethome",
            "delhome","remhome","back","return","tpa","call","tpask","tpahere","tpaccept","tpyes","tpdeny","tpno",
            "tpacancel","tpcancel","wild","rtp","tpr","randomtp","randomteleport");
    static boolean retired(String label) {
        String name = label.substring(label.lastIndexOf(':')+1).toLowerCase(Locale.ROOT);
        return ROUTES.contains(name) || name.startsWith("e") && ROUTES.contains(name.substring(1));
    }
    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void command(PlayerCommandPreprocessEvent event) {
        String command = event.getMessage().substring(1).split("\\s+",2)[0];
        if (retired(command)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("Planetary travel is available from your starship’s Hyperspace menu.");
        }
    }
    @EventHandler public void labels(PlayerCommandSendEvent event) { event.getCommands().removeIf(RetiredTravel::retired); }
}
