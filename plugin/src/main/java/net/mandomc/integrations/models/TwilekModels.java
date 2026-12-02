package net.mandomc.integrations.models;

import com.ticxo.modelengine.api.events.ModelSetupEvent;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import java.util.List;
import java.util.function.Function;
import net.mandomc.gameplay.mobs.TwilekPalette;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Applies a saved guard palette to each new instance of the existing ModelEngine rig. */
public final class TwilekModels implements Listener {
    private static final List<String> SKINNED_PARTS = List.of("head", "torso", "left_arm", "right_arm");

    private final JavaPlugin plugin;
    private final Function<Entity, String> mobType;
    private final NamespacedKey paletteKey;

    public TwilekModels(JavaPlugin plugin, Function<Entity, String> mobType) {
        this.plugin = plugin;
        this.mobType = mobType;
        paletteKey = new NamespacedKey(plugin, "twilek_palette");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void modelSetup(ModelSetupEvent event) {
        var model = event.getActiveModel();
        if (!TwilekPalette.MODEL.equals(model.getBlueprint().getName())
                || !(event.getModeledEntity().getBase().getOriginal() instanceof LivingEntity entity)) return;
        // Model setup can occur before MythicMobs has registered or restored the underlying mob.
        plugin.getServer().getScheduler().runTask(plugin, () -> apply(entity, model));
    }

    private void apply(LivingEntity entity, ActiveModel model) {
        if (!entity.isValid() || entity.isDead() || model.isRemoved() || model.isDestroyed()
                || !TwilekPalette.MOB.equals(mobType.apply(entity))) return;
        var data = entity.getPersistentDataContainer();
        String savedId = data.get(paletteKey, PersistentDataType.STRING);
        var palette = TwilekPalette.restoreOrRoll(savedId);
        if (!palette.id().equals(savedId)) data.set(paletteKey, PersistentDataType.STRING, palette.id());

        // ModelEngine consumes and clears item changes on the model worker.
        model.getModeledEntity().registerTickTask(ModeledEntity.Phase.PRE_MODEL_TICK, current -> {
            if (!plugin.isEnabled() || current.getModel(TwilekPalette.MODEL).orElse(null) != model) return true;
            applyItems(model, palette);
            if (!current.getBase().getData().hasTracking()) model.getModelRenderer().readModelData();
            return true;
        });
    }

    private static void applyItems(ActiveModel model, TwilekPalette palette) {
        for (String part : SKINNED_PARTS) {
            var replacement = new NamespacedKey("mandomc", "mob_variants/" + TwilekPalette.MODEL
                    + "/" + palette.id() + "/" + part);
            model.getBone(part).ifPresent(bone -> bone.getModels().forEachMutating(item -> {
                var meta = item.getItemMeta();
                if (replacement.equals(meta.getItemModel())) return false;
                meta.setItemModel(replacement);
                return item.setItemMeta(meta);
            }));
        }
    }
}
