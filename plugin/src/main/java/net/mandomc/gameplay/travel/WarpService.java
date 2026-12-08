package net.mandomc.gameplay.travel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.format.TextDecoration;
import net.mandomc.gameplay.arrival.ArrivalDestinations;
import net.mandomc.gameplay.ui.MenuItems;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Read-only planetary chart used by the practice lesson. */
public final class WarpService {
    private final JavaPlugin plugin;
    private final ArrivalDestinations arrivals;
    private final ConfigurationSection config;
    private final int size;
    private final Map<Integer,String> slots=new HashMap<>();
    public WarpService(JavaPlugin plugin,ArrivalDestinations arrivals,ConfigurationSection config) {
        this.plugin=plugin;this.arrivals=arrivals;this.config=config;
        if(config.getInt("schema-version")!=1) throw new IllegalArgumentException("travel/warps.yml: expected schema-version 1");
        size=config.getInt("gui-size",54);
        if(size<9 || size>54 || size%9!=0) throw new IllegalArgumentException("travel/warps.yml: gui-size must be 9..54 in rows of nine");
        var section=config.getConfigurationSection("warps");
        if(section==null || !section.getKeys(false).containsAll(ids()))
            throw new IllegalArgumentException("travel/warps.yml: require Tatooine and Mandalore");
        for(String id:ids()) {
            int slot=config.getInt("warps."+id+".slot",-1);
            Material material=Material.matchMaterial(config.getString("warps."+id+".material",""));
            if(slot<0 || slot>=size || slots.put(slot,id)!=null || material==null || !material.isItem() || material.isAir())
                throw new IllegalArgumentException("travel/warps.yml: invalid/duplicate slot or material for "+id);
            String model=config.getString("warps."+id+".item-model","");
            if(!model.isEmpty() && org.bukkit.NamespacedKey.fromString(model)==null) throw new IllegalArgumentException("travel/warps.yml: missing/invalid item-model for "+id);
            for(String key:List.of("name","description")) require("warps."+id+"."+key);
        }

        require("gui-title");
        for(String key:List.of("players-only","unknown","unavailable","click")) require("messages."+key);
    }
    private void require(String path) {
        if(!config.isString(path) || config.getString(path).isBlank()) throw new IllegalArgumentException("travel/warps.yml: missing "+path);
    }
    public static List<String> ids() { return List.of("tatooine","mandalore"); }

    public boolean isDestinationSlot(int slot) { return slots.containsKey(slot); }

    /** Internal recovery destination for existing activities. Public travel is owned by ships. */
    public Location destination(String id) {
        if (id.equals("spawn")) return arrivals.spawn();
        throw new IllegalArgumentException("Unknown recovery destination: " + id);
    }

    private Component text(String path) {
        return MiniMessage.miniMessage().deserialize(config.getString(path)).decoration(TextDecoration.ITALIC,false);
    }
    public Component badges(String id) {
        String fallback = id.equals("hoth") ? "<white>ĕġ" : "<white>đġ";
        return MiniMessage.miniMessage().deserialize(config.getString("warps." + id + ".badges", fallback))
                .decoration(TextDecoration.ITALIC, false);
    }
    /** Same configured Galaxy Map, with input ownership supplied by the caller. */
    public Inventory createMenu(org.bukkit.inventory.InventoryHolder holder) {
        Inventory inventory=plugin.getServer().createInventory(holder,size,text("gui-title"));
        slots.forEach((slot,id)-> {
            String path="warps."+id+".";
            var item=new ItemStack(Material.matchMaterial(config.getString(path+"material")));
            var meta=item.getItemMeta();meta.displayName(text(path+"name"));
            String model=config.getString(path+"item-model", "");
            if(!model.isEmpty()) meta.setItemModel(org.bukkit.NamespacedKey.fromString(model));
            var lore = new java.util.ArrayList<Component>(); lore.add(badges(id)); lore.add(Component.empty());
            for (String line : config.getString(path+"description", "").split("\\R")) lore.add(MiniMessage.miniMessage().deserialize(line));
            if (plugin instanceof net.mandomc.bootstrap.MandoPlugin mando) {
                var biomes = mando.guideBiomes(id);
                if (!biomes.isEmpty()) {
                    lore.add(Component.empty());
                    biomes.forEach(biome -> lore.add(Component.text(biome, net.kyori.adventure.text.format.NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)));
                }
            }
            lore.add(Component.empty()); lore.add(Component.text("Choose a destination from your ship.")); meta.lore(lore); item.setItemMeta(meta);
            inventory.setItem(slot,item);
        });
        MenuItems.fill(inventory);
        return inventory;
    }
}
