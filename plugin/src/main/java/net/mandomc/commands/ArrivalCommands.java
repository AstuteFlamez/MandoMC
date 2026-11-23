package net.mandomc.commands;

import java.util.Objects;
import java.util.function.Function;
import net.mandomc.gameplay.arrival.ArrivalListener;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** Feature registration lives here; handlers choose destinations, never implement their own timers. */
public final class ArrivalCommands {
    private ArrivalCommands() { }

    public static void register(JavaPlugin plugin, ArrivalListener tutorial) {
        bind(plugin, "tutorial", tutorial::tutorial);
    }

    public static void bind(JavaPlugin plugin, String name, Function<CommandSender, Boolean> handler) {
        var command = Objects.requireNonNull(plugin.getCommand(name), "Missing plugin.yml command: " + name);
        command.setExecutor((sender, ignored, alias, arguments) -> {
            if (arguments.length != 0) return false;
            return handler.apply(sender);
        });
        command.setTabCompleter((sender, ignored, alias, arguments) -> java.util.List.of());
    }
}
