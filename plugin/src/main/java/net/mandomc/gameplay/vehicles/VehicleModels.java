package net.mandomc.gameplay.vehicles;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

public interface VehicleModels extends AutoCloseable {
    /** Native onGround can lag after a zero-velocity hover; require actual nearby support. */
    static boolean grounded(LivingEntity entity) {
        return supportedWithin(entity, .08);
    }

    static boolean supportedWithin(LivingEntity entity, double depth) {
        var box = entity.getBoundingBox();
        var support = new org.bukkit.util.BoundingBox(
                box.getMinX() + .01, box.getMinY() - depth, box.getMinZ() + .01,
                box.getMaxX() - .01, box.getMinY() + .001, box.getMaxZ() - .01);
        return entity.getWorld().hasCollisionsIn(support);
    }

    enum Seat {
        PILOT,
        GUNNER,
        PASSENGER
    }

    record SeatStatus(String id, Seat role, Player occupant) {}

    enum Pose { LANDED, FLYING }

    interface Handle {
        boolean mount(Player player, Seat seat);

        boolean mount(Player player, Seat seat, String seatId);

        default boolean restoreSeat(Player player, Seat seat, String id) { return mount(player, seat, id); }

        List<SeatStatus> seats();

        void cinematicPose(Pose pose, boolean immediate);

        /** Suspend the empty mount helpers while the crew uses spectator cameras. */
        void setSeatHelpersEnabled(boolean enabled);

        boolean mayShoot(Player player);

        Location muzzle(String bone);

        org.bukkit.util.Vector aim();

        List<Player> riders();

        Player driver();

        void eject(Player player);

        void remove();
    }

    interface Access {
        boolean mayPilot(Player player);

        default boolean powered() { return true; }

        boolean mayMove(Location from, Location to);

        void interact(Player player);
    }

    Handle attach(LivingEntity entity, VehicleDefinition definition, Access access);

    @Override
    void close();
}
