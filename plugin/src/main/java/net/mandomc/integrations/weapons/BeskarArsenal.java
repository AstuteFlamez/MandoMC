package net.mandomc.integrations.weapons;

import com.ticxo.modelengine.api.ModelEngineAPI;
import java.lang.reflect.Method;
import net.mandomc.integrations.models.ModelFacing;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

/** Animates the supplied rig and fires the same WeaponMechanics definition carried by players. */
public final class BeskarArsenal {
    private final ModelFacing facing = new ModelFacing();
    private final Method shoot;

    public BeskarArsenal() throws ReflectiveOperationException {
        var vendor = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        shoot = Class.forName("me.deecaad.weaponmechanics.WeaponMechanicsAPI", true, vendor.getClass().getClassLoader())
                .getMethod("shoot", LivingEntity.class, String.class, Location.class);
    }

    public void aim(LivingEntity actor, Location aim) { facing.face(actor, aim, 360); }

    public void animate(LivingEntity actor, String rig, String clip) {
        var model = ModelEngineAPI.getModeledEntity(actor);
        if (model != null) model.getModel(rig).ifPresent(active ->
                active.getAnimationHandler().playAnimation(clip, 0.05, 0.15, 1, true));
    }

    public boolean playing(LivingEntity actor, String rig, String clip) {
        var model = ModelEngineAPI.getModeledEntity(actor);
        return model != null && model.getModel(rig)
                .map(active -> active.getAnimationHandler().isPlayingAnimation(clip)).orElse(false);
    }

    public void stop(LivingEntity actor, String rig, String clip) {
        var model = ModelEngineAPI.getModeledEntity(actor);
        if (model != null) model.getModel(rig).ifPresent(active -> active.getAnimationHandler().stopAnimation(clip));
    }

    public Location gauntlet(LivingEntity actor) {
        var model = ModelEngineAPI.getModeledEntity(actor);
        if (model != null) {
            var socket = model.getModel("din_djarin").flatMap(active -> active.getBone("grapple_socket"));
            if (socket.isPresent()) return socket.get().getLocation().clone();
        }
        return actor.getLocation().add(0, actor.getHeight() * 0.74, 0);
    }

    public Location flameWrist(LivingEntity actor) {
        var model = ModelEngineAPI.getModeledEntity(actor);
        if (model != null) {
            var arm = model.getModel("mandalorian_j").flatMap(active -> active.getBone("left_arm"));
            if (arm.isPresent()) return arm.get().getLocation(com.ticxo.modelengine.api.utils.OffsetMode.LOCAL,
                    new org.joml.Vector3f(0, -0.48f, 0), true);
        }
        return actor.getEyeLocation().subtract(0, 0.25, 0);
    }

    public void fire(LivingEntity actor, String weapon, Location aim) {
        aim(actor, aim);
        try { shoot.invoke(null, actor, weapon, aim); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot fire " + weapon, error); }
    }
}
