package net.mandomc.gameplay.trophies;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.clans.ClanState;
import net.mandomc.gameplay.clans.LandRestoration;
import net.mandomc.gameplay.explosions.TemporaryExplosions;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.territory.TerritoryService;
import net.mandomc.gameplay.trophies.TrophyJournal.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Hull damage belongs to the placement until custody transfers it back to a packed item. */
public final class EWebIntegrity implements Listener, AutoCloseable {
    private static final NamespacedKey PACKED = new NamespacedKey("mandomc", "e_web_integrity");
    private static final String HULL_PREFIX = "e_web_hull_";
    private final RancorTrophies trophies;
    private final EWebWeapon weapon;
    private final TerritoryService territories;
    private final Supplier<ClanService> clans;
    private final TemporaryExplosions explosions;
    private final Settings settings;
    private final Map<UUID, Integer> lastStrike = new HashMap<>();

    public record Settings(double health, double radius, double damage) {
        Settings(ConfigurationSection config) {
            this(config.getDouble("hull-health", 100), config.getDouble("destruction-radius", 6),
                    config.getDouble("destruction-damage", 24));
        }
        public Settings {
            if (!(health > 0 && health <= 10000 && radius > 0 && radius <= 16 && damage > 0 && damage <= 100))
                throw new IllegalArgumentException("Invalid E-Web hull or destruction settings");
        }
        public int smokeCount(double remaining) {
            return (int) Math.ceil(Math.clamp(1 - remaining / health, 0, 1) * 12);
        }
    }

    EWebIntegrity(JavaPlugin plugin, RancorTrophies trophies, EWebWeapon weapon, TerritoryService territories,
                  Supplier<ClanService> clans, Settings settings, TemporaryExplosions explosions) {
        this.trophies = trophies;
        this.weapon = weapon;
        this.territories = territories;
        this.clans = clans;
        this.settings = settings;
        this.explosions = explosions;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getServicesManager().register(EWebIntegrity.class, this, plugin, ServicePriority.Normal);
    }

    public Settings settings() { return settings; }
    private static NamespacedKey key(Entry entry) { return new NamespacedKey("mandomc", HULL_PREFIX + entry.id()); }

    public UUID cannonAt(Block block) {
        var entry = trophies.journal().at(RancorTrophies.cell(block));
        return entry != null && entry.cannon() && trophies.cannonCarrier(entry, block) ? entry.id() : null;
    }

    static void clear(Entry entry, Chunk chunk) { chunk.getPersistentDataContainer().remove(key(entry)); }
    static void clean(Chunk chunk, TrophyJournal journal) {
        var data = chunk.getPersistentDataContainer();
        for (var key : data.getKeys()) {
            if (!key.getNamespace().equals("mandomc") || !key.getKey().startsWith(HULL_PREFIX)) continue;
            Entry entry;
            try { entry = journal.entries().get(UUID.fromString(key.getKey().substring(HULL_PREFIX.length()))); }
            catch (IllegalArgumentException malformed) { entry = null; }
            if (entry == null || !entry.cannon() || entry.phase() != TrophyJournal.Phase.PLACED) data.remove(key);
        }
    }

    static double packedHealth(ItemStack stack, double maximum) {
        var value = stack.getPersistentDataContainer().get(PACKED, PersistentDataType.DOUBLE);
        return value != null && Double.isFinite(value) && value > 0 ? Math.min(maximum, value) : maximum;
    }

    /** Inspect a loaded, placed cannon. An absent hull has no health to report. */
    public double health(Entry entry) {
        if (entry == null || !entry.cannon() || entry.phase() != TrophyJournal.Phase.PLACED) return 0;
        var anchor = trophies.loaded(entry.cell());
        if (anchor == null || !entry.equals(trophies.journal().at(entry.cell()))) return 0;
        var data = anchor.getChunk().getPersistentDataContainer();
        var key = key(entry);
        var value = data.get(key, PersistentDataType.DOUBLE);
        if (value != null && Double.isFinite(value) && value > 0) return Math.min(settings.health(), value);
        double initial = packedHealth(trophies.decode(entry), settings.health());
        data.set(key, PersistentDataType.DOUBLE, initial);
        return initial;
    }

    String packed(Entry entry) {
        var item = packedDamage(entry);
        return item == null ? null : Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    ItemStack packedDamage(Entry entry) {
        double hp = health(entry);
        if (hp <= 0 || hp >= settings.health()) return null;
        var item = trophies.decode(entry);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(PACKED, PersistentDataType.DOUBLE, hp));
        weapon.describe(item);
        return item;
    }

    void show(Entry entry, ItemDisplay head, boolean smoke) {
        double hp = health(entry);
        if (hp <= 0) return;
        double fraction = hp / settings.health();
        int filled = (int) Math.ceil(fraction * 10);
        var color = fraction > .5 ? NamedTextColor.GREEN : fraction > .25 ? NamedTextColor.GOLD : NamedTextColor.RED;
        var label = Component.text("E-Web ", NamedTextColor.GRAY)
                .append(Component.text("▰".repeat(filled), color))
                .append(Component.text("▱".repeat(10 - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text(" " + ItemTooltip.number(hp) + "/" + ItemTooltip.number(settings.health()), color));
        if (!label.equals(head.customName())) head.customName(label);
        if (!head.isCustomNameVisible()) head.setCustomNameVisible(true);
        int count = settings.smokeCount(hp);
        if (smoke && count > 0) {
            head.getWorld().spawnParticle(fraction <= .25 ? Particle.LARGE_SMOKE : Particle.SMOKE,
                    head.getLocation().add(0, .28, 0), count, .18, .12, .18, .025);
        }
    }

    public boolean hit(Block block, LivingEntity attacker, double amount) {
        if (block == null || attacker == null || !Double.isFinite(amount) || amount <= 0
                || attacker.getWorld() != block.getWorld() || !territories.combat(attacker.getLocation())
                || attacker instanceof Player p && p.getGameMode() == GameMode.SPECTATOR) return false;
        var entry = trophies.journal().at(RancorTrophies.cell(block));
        if (entry == null || !entry.cannon() || !trophies.ready(entry) || !trophies.cannonCarrier(entry, block)) return false;
        var clan = clans.get();
        if (clan == null || !clan.available()) return false;
        for (var cell : entry.cells()) {
            if (!entry.hasCarrier(cell)) continue;
            var part = trophies.loaded(cell);
            if (part == null) return false;
            var at = part.getLocation();
            if (!territories.edits(at) || !claimAllows(entry.owner(), attacker.getUniqueId(), clan.owner(at))
                    || clan.land().restoring(LandRestoration.chunk(at))) return false;
        }
        if (attacker instanceof Player player && !player.getUniqueId().equals(entry.owner())) {
            var teams = clan.chatSnapshot();
            var own = teams.member(entry.owner());
            var other = teams.member(player.getUniqueId());
            if (own != null && other != null && (own.equals(other) || teams.allied(own, other))) return false;
        }
        double hp = health(entry) - amount;
        if (hp <= 0) {
            var center = entry.plan().center(block.getWorld()).add(0, .18, 0);
            return trophies.destroyCannon(entry, () -> weapon.destruction(center, attacker, explosions));
        }
        trophies.loaded(entry.cell()).getChunk().getPersistentDataContainer().set(key(entry), PersistentDataType.DOUBLE, hp);
        var head = trophies.cannonHead(entry);
        if (head != null) show(entry, head, false);
        return true;
    }

    static boolean claimAllows(UUID placer, UUID attacker, ClanState.Clan claim) {
        return claim == null || placer.equals(attacker) && claim.members.contains(placer);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void melee(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.LEFT_CLICK_BLOCK
                || event.useInteractedBlock() == Event.Result.DENY || event.getItem() == null) return;
        var material = event.getItem().getType();
        if (!Tag.ITEMS_SWORDS.isTagged(material) && !Tag.ITEMS_AXES.isTagged(material)
                && material != Material.MACE && material != Material.TRIDENT) return;
        var player = event.getPlayer();
        int now = Bukkit.getCurrentTick();
        var last = lastStrike.get(player.getUniqueId());
        if (last != null && now - last < 10) return;
        var damage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (damage != null && hit(event.getClickedBlock(), player, damage.getValue())) lastStrike.put(player.getUniqueId(), now);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void projectile(ProjectileHitEvent event) {
        if (event.getHitBlock() != null && event.getEntity() instanceof AbstractArrow arrow
                && arrow.getShooter() instanceof LivingEntity shooter) {
            hit(event.getHitBlock(), shooter, Math.max(1, Math.ceil(arrow.getDamage() * arrow.getVelocity().length())));
        }
    }

    @EventHandler public void quit(PlayerQuitEvent event) { lastStrike.remove(event.getPlayer().getUniqueId()); }

    @Override public void close() {
        HandlerList.unregisterAll(this);
        Bukkit.getServicesManager().unregister(EWebIntegrity.class, this);
        lastStrike.clear();
    }
}
