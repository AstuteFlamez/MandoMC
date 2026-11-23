package net.mandomc.gameplay.vehicles;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;

/** Weapon messages get the rider's action bar for two seconds after their latest update. */
public final class VehicleHud {
    public static final String STATS = "mandomc:vehicle-stats";
    private static final long HOLD = TimeUnit.SECONDS.toNanos(2);
    private final Map<UUID, Long> latestNotice = new ConcurrentHashMap<>();

    public void notice(UUID rider, long now) { latestNotice.put(rider, now); }

    public boolean statsVisible(UUID rider, long now) {
        Long last = latestNotice.get(rider);
        if (last == null) return true;
        if (now - last < HOLD) return false;
        return latestNotice.remove(rider, last);
    }

    public boolean allow(UUID rider, Component message, long now) {
        if (STATS.equals(message.insertion())) return statsVisible(rider, now);
        if (!message.equals(Component.empty())) notice(rider, now);
        return true;
    }

    public void forget(UUID rider) { latestNotice.remove(rider); }
}
