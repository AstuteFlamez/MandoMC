package net.mandomc.verification;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import me.deecaad.weaponmechanics.WeaponMechanics;
import me.deecaad.weaponmechanics.WeaponMechanicsAPI;
import me.deecaad.weaponmechanics.utils.CustomTag;
import net.mandomc.bootstrap.MandoPlugin;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Interaction;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** One-shot loopback check with a private world entity, no account login and an isolated inventory. */
public final class DevBlasterGalleryProbe extends JavaPlugin {
    private ServerPlayer actor;
    private List<Interaction> targets;
    private final Set<String> expected = new HashSet<>();
    private final Set<String> families = new HashSet<>();
    private int next;

    @Override public void onEnable() {
        if (!Bukkit.getIp().equals("127.0.0.1")) throw new IllegalStateException("Local dev check only");
        later(80, this::start);
    }

    private void start() {
        var world = (CraftWorld) Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        var origin = world.getSpawnLocation().add(0.5, 1, -9.5);
        targets = world.getNearbyEntitiesByType(Interaction.class, origin, 18, 3, 1).stream()
                .sorted(Comparator.comparingDouble(e -> e.getX())).toList();
        var catalog = JavaPlugin.getPlugin(MandoPlugin.class).items();
        checkRarityChanges(catalog);
        for (var id : catalog.ids("weapons")) {
            String title = WeaponMechanicsAPI.getWeaponTitle(catalog.create(id));
            if (title != null) expected.add(title);
        }
        require(targets.size() == expected.size() && expected.size() == 11, "distinct interaction count");
        var level = world.getHandle();
        var profile = new GameProfile(UUID.randomUUID(), "GalleryProbe");
        actor = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        actor.connection = new ServerGamePacketListenerImpl(level.getServer(), new Sink(), actor,
                CommonListenerCookie.createInitial(profile, false));
        actor.setPos(origin.getX(), origin.getY(), origin.getZ() + 2);
        actor.getBukkitEntity().setVisibleByDefault(false);
        actor.setSilent(true);
        actor.getBukkitEntity().setCanPickupItems(false);
        actor.getBukkitEntity().setCollidable(false);
        actor.setInvulnerable(true);
        level.addNewPlayer(actor);
        actor.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        actor.getBukkitEntity().addAttachment(this, "weaponmechanics.use.*", true);
        var inventory = actor.getBukkitEntity().getInventory();
        for (int i = 0; i < inventory.getStorageContents().length - 1; i++)
            inventory.setItem(i, new ItemStack(Material.STONE, 64));
        click(targets.getFirst());
        require(inventory.firstEmpty() == 35 && inventory.all(Material.STONE).size() == 35, "full inventory atomicity");
        later(2, this::claim);
    }

    private void checkRarityChanges(net.mandomc.gameplay.items.ItemCatalog catalog) {
        var previous = Map.of("a280", "epic", "cycler_rifle", "rare", "relby_v10", "rare");
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        for (var entry : Map.of("a280", "rare", "cycler_rifle", "uncommon", "relby_v10", "epic").entrySet()) {
            var id = entry.getKey();
            var stack = catalog.create(id);
            var meta = stack.getItemMeta();
            var expected = plain.serialize(catalog.badges(entry.getValue(), "weapons"));
            require(expected.equals(plain.serialize(meta.lore().getFirst()))
                    && expected.equals(plain.serialize(catalog.catalogBadges().get(id))), "new rarity " + id);
            var original = new ArrayList<>(meta.lore());
            var legacy = new ArrayList<>(original);
            legacy.set(0, catalog.badges(previous.get(id), "weapons"));
            if (id.equals("a280")) {
                legacy.replaceAll(line -> line.replaceText(r -> r.matchLiteral("Fires a three-shot burst.")
                        .replacement("Capable of semi and fully-automatic fire.")));
            }
            var name = net.kyori.adventure.text.Component.text("Gallery rehearsal");
            meta.displayName(name);
            meta.lore(legacy);
            stack.setItemMeta(meta);
            CustomTag.AMMO_LEFT.setInteger(stack, 1);
            require(net.mandomc.gameplay.items.ItemPresentationRefresh.refresh(catalog, stack), "refresh " + id);
            var updated = stack.getItemMeta();
            require(plain.serialize(updated.displayName()).equals(plain.serialize(name))
                    && updated.lore().stream().map(plain::serialize).toList()
                        .equals(original.stream().map(plain::serialize).toList())
                    && CustomTag.AMMO_LEFT.getInteger(stack) == 1, "preserved renamed loaded weapon " + id);
            require(!net.mandomc.gameplay.items.ItemPresentationRefresh.refresh(catalog, stack), "repeat refresh " + id);
            getLogger().info("RARITY " + id + " " + entry.getValue() + " (new and existing)");
        }
    }

    private void click(Interaction target) {
        actor.setPos(target.getX(), target.getY(), target.getZ() + 2);
        for (var hand : InteractionHand.values()) {
            actor.connection.handleInteract(new ServerboundInteractPacket(target.getEntityId(), hand, new Vec3(0, 1, 0), false));
        }
    }

    private void claim() {
        var player = actor.getBukkitEntity();
        var inventory = player.getInventory();
        inventory.clear();
        click(targets.get(next++));
        var gun = inventory.getItemInMainHand();
        var title = WeaponMechanicsAPI.getWeaponTitle(gun);
        require(title != null && expected.remove(title), "unique catalog weapon at stand " + next);
        var ammoTitle = WeaponMechanicsAPI.getCurrentAmmo(gun).getAmmoTitle();
        var ammo = inventory.getItem(1);
        require(ammo != null && ammo.getAmount() == ammo.getMaxStackSize()
                && ammoTitle.equals(CustomTag.AMMO_TITLE.getString(ammo)) && gun.getAmount() == 1
                && inventory.firstEmpty() == 2, "one gun and one compatible stack: " + title);
        getLogger().info("CLICK " + title + " + " + ammo.getAmount() + " " + ammoTitle);
        if (families.add(ammoTitle)) {
            int full = CustomTag.AMMO_LEFT.getInteger(gun);
            require(full > 0, "fresh magazine");
            CustomTag.AMMO_LEFT.setInteger(gun, full - 1);
            inventory.setItemInMainHand(gun);
            require(WeaponMechanicsAPI.tryReload(player), "start reload " + title);
            later(110, () -> {
                require(CustomTag.AMMO_LEFT.getInteger(inventory.getItemInMainHand()) == full
                        && inventory.getItem(1).getAmount() == ammo.getMaxStackSize() - 1, "reload completion " + title);
                getLogger().info("RELOAD " + ammoTitle + " consumed one cell and refilled " + title);
                advance();
            });
        } else advance();
    }

    private void advance() {
        if (next < targets.size()) later(2, this::claim);
        else {
            require(expected.isEmpty() && families.size() == 3, "catalog and ammo family coverage");
            getLogger().info("GALLERY CHECK PASSED: 11 stands, three completed reloads, both hand packets and full inventory");
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    private void later(long ticks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { task.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "GALLERY CHECK FAILED", error);
                Bukkit.getPluginManager().disablePlugin(this);
            }
        }, ticks);
    }

    private static void require(boolean ok, String label) { if (!ok) throw new IllegalStateException(label); }

    @Override public void onDisable() {
        if (actor != null) {
            WeaponMechanics.getInstance().removeEntityWrapper(actor.getBukkitEntity());
            actor.getInventory().clearContent();
            actor.discard();
        }
    }

    private static final class Sink extends Connection {
        Sink() { super(PacketFlow.SERVERBOUND); }
        @Override public boolean isConnected() { return true; }
        @Override public void send(Packet<?> packet) { }
        @Override public void send(Packet<?> packet, ChannelFutureListener listener) { }
        @Override public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) { }
    }
}
