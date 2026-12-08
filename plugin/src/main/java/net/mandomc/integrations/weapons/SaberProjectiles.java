package net.mandomc.integrations.weapons;

import java.lang.reflect.*;
import net.mandomc.gameplay.saber.SaberService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/** Pinned WeaponMechanics 4.3.1 public API boundary; no vendor class leaks into gameplay. */
public final class SaberProjectiles implements Listener {
    private final JavaPlugin plugin;
    private final SaberService sabers;
    private final Constructor<?> constructor;
    private final Constructor<?> definitionConstructor;
    private final Method shoot;
    private final Class<?> projectileDamageSource;
    static final String NPC_BOLT = "mandomc_reflected_npc_bolt";
    private static final String REFLECTIONS="mandomc_saber_reflections";

    @SuppressWarnings("unchecked")
    public SaberProjectiles(JavaPlugin plugin,SaberService sabers) throws ReflectiveOperationException {
        this.plugin=plugin;this.sabers=sabers;
        var vendor=Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        if(vendor==null||!vendor.isEnabled()) throw new IllegalStateException("Sabers require WeaponMechanics");
        var loader=vendor.getClass().getClassLoader();
        var projectile=Class.forName("me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.WeaponProjectile",true,loader);
        constructor=java.util.Arrays.stream(projectile.getConstructors()).filter(c->c.getParameterCount()==10).findFirst().orElseThrow();
        var definition=Class.forName("me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.Projectile",true,loader);
        definitionConstructor=java.util.Arrays.stream(definition.getConstructors())
                .filter(c->c.getParameterCount()==5).findFirst().orElseThrow();
        shoot=definition.getMethod("shoot",projectile,Location.class);
        projectileDamageSource=Class.forName("me.deecaad.weaponmechanics.weapon.damage.ProjectileDamageSource",true,loader);
        // HIGH listeners apply mob level scaling; the vendor then calculates hit-location/armor modifiers.
        var event=(Class<? extends Event>)Class.forName("me.deecaad.weaponmechanics.weapon.weaponevents.WeaponDamageEntityEvent",true,loader);
        Bukkit.getPluginManager().registerEvent(event,this,EventPriority.HIGHEST,(listener,e)->hit(e),plugin,true);
    }
    private static Object call(Object o,String method) throws ReflectiveOperationException {return o.getClass().getMethod(method).invoke(o);}
    private double unblockedDamage(Event event) throws ReflectiveOperationException {
        @SuppressWarnings("unchecked") var modifiers = (java.util.List<Object>)call(event, "getDamageModifiers");
        var originals = new java.util.ArrayList<>(modifiers);
        try {
            for (int i = 0; i < modifiers.size(); i++) {
                Object m = modifiers.get(i);
                var copy = java.util.Arrays.stream(m.getClass().getConstructors())
                        .filter(c -> c.getParameterCount() == 19).findFirst().orElseThrow();
                // Copy this hit's modifiers without Shielding (-500% in the installed config).
                // Keep armor, location, movement, dropoff, crit and NPC scaling in the vendor calculation.
                modifiers.set(i, copy.newInstance(call(m,"getMin"), call(m,"getMax"), call(m,"getPerArmorPoint"),
                        call(m,"getArmorModifiers"), call(m,"getEnchantmentModifiers"), call(m,"getHeadModifier"),
                        call(m,"getBodyModifier"), call(m,"getArmsModifier"), call(m,"getLegsModifier"),
                        call(m,"getFeetModifier"), call(m,"getBackModifier"), call(m,"getSneakingModifier"),
                        call(m,"getWalkingModifier"), call(m,"getSwimmingModifier"), call(m,"getSprintingModifier"),
                        call(m,"getInMidairModifier"), 0d, call(m,"getEntityTypeModifiers"), call(m,"getPotionEffectModifiers")));
            }
            return ((Number)call(event,"getFinalDamage")).doubleValue();
        } finally {
            modifiers.clear();modifiers.addAll(originals);
        }
    }
    /** Creates, but does not schedule, a new bolt with the defender as its immutable shooter. */
    public Object createReflection(Object bolt,Player player) throws ReflectiveOperationException {
        Vector direction=player.getEyeLocation().getDirection();
        // Location can return -0.0 at level/cardinal aim. The pinned vendor slab-ray code
        // compares that as nonnegative, then divides by it as negative infinity and misses hits.
        if(direction.getX()==0d)direction.setX(0d);
        if(direction.getY()==0d)direction.setY(0d);
        if(direction.getZ()==0d)direction.setZ(0d);
        Vector incoming=(Vector)call(bolt,"getMotion");
        Location origin=player.getEyeLocation().add(direction.clone().multiply(0.8));
        // MythicMobs fires through WeaponMechanics' NPC API, which supplies no inventory stack.
        ItemStack weapon = (ItemStack) call(bolt,"getWeaponStack");
        boolean npc = !(call(bolt,"getShooter") instanceof Player)
                || (int)bolt.getClass().getMethod("getIntTag",String.class).invoke(bolt,NPC_BOLT) != 0;
        if (weapon == null) weapon = new WeaponMechanicsItems().generate("weapon", (String) call(bolt,"getWeaponTitle"));
        Object reflected=constructor.newInstance(call(bolt,"getProjectileSettings"),player,origin,
                direction.clone().multiply(Math.max(0.1,incoming.length())), weapon.clone(),
                call(bolt,"getWeaponTitle"),EquipmentSlot.HAND,call(bolt,"getSticky"),call(bolt,"getThrough"),call(bolt,"getBouncy"));
        int count=(int)bolt.getClass().getMethod("getIntTag",String.class).invoke(bolt,REFLECTIONS);
        reflected.getClass().getMethod("setIntTag",String.class,int.class).invoke(reflected,REFLECTIONS,count+1);
        if (npc) reflected.getClass().getMethod("setIntTag",String.class,int.class).invoke(reflected,NPC_BOLT,1);
        return reflected;
    }
    /** Uses the vendor launch lifecycle so the moving damage ray also has its configured visible bolt. */
    public void shootReflection(Object reflected) throws ReflectiveOperationException {
        // Keep this bolt's settings, including NPC/custom variants, without replaying firing mechanics.
        Object definition=definitionConstructor.newInstance(call(reflected,"getProjectileSettings"),
                call(reflected,"getSticky"),call(reflected,"getThrough"),call(reflected,"getBouncy"),null);
        Location origin=(Location)call(reflected,"getBukkitLocation");
        origin.setDirection((Vector)call(reflected,"getMotion"));
        shoot.invoke(definition,reflected,origin);
    }
    public void hit(Event event) {
        try {
            if (((Cancellable)event).isCancelled()) return;
            Object source=call(event,"getSource");
            if (!projectileDamageSource.isInstance(source)) return;
            Object bolt=call(source,"getProjectile");
            // The vendor can keep iterating this tick's precomputed through-hit list after remove().
            if((boolean)call(bolt,"isDead")) {((Cancellable)event).setCancelled(true);return;}
            var victim=(LivingEntity)call(event,"getVictim");
            var shooter=(LivingEntity)call(bolt,"getShooter");
            int count=(int)bolt.getClass().getMethod("getIntTag",String.class).invoke(bolt,REFLECTIONS);
            if(count>0 && (!sabers.allowed(victim.getLocation()) || shooter==null || !sabers.allowed(shooter.getLocation()))) {
                ((Cancellable)event).setCancelled(true);call(bolt,"remove");return;
            }
            Vector incoming=(Vector)call(bolt,"getMotion");
            if(!(victim instanceof Player player)||!sabers.canReflect(player,incoming)) return;
            if(shooter!=null && !sabers.allowed(shooter.getLocation())) {((Cancellable)event).setCancelled(true);call(bolt,"remove");return;}
            double damage=unblockedDamage(event);
            ((Cancellable)event).setCancelled(true);
            Object reflected = count < sabers.settings().reflectionLimit() ? createReflection(bolt,player) : null;
            call(bolt,"remove");sabers.reflected(player,damage);
            if(reflected==null)return;
            Location location=player.getEyeLocation();
            Bukkit.getScheduler().runTask(plugin,()-> {
                if(!player.isOnline()||player.isDead()||!player.getWorld().equals(location.getWorld())||!sabers.allowed(player.getLocation())||!sabers.allowed(location))return;
                try {
                    // The vendor creates the disguise and schedules this same defender-owned bolt once.
                    shootReflection(reflected);
                } catch(ReflectiveOperationException error) {plugin.getLogger().log(java.util.logging.Level.SEVERE,"Cannot spawn reflected bolt",error);}
            });
        } catch(ReflectiveOperationException | RuntimeException error) {
            // A broken compatibility hook must not convert an attempted reflection into an unprotected hit.
            ((Cancellable)event).setCancelled(true);
            plugin.getLogger().log(java.util.logging.Level.SEVERE,"Saber projectile adapter failed",error);
        }
    }
}
