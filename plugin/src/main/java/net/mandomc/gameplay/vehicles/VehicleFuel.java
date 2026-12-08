package net.mandomc.gameplay.vehicles;

/** Whole displayed units plus the travelled portion of the next unit, both journalled with the vehicle. */
final class VehicleFuel {
    private int units;
    private double distance;

    VehicleFuel(int units, double distance) {
        if (units < 0 || !Double.isFinite(distance) || distance < 0) throw new IllegalArgumentException("Invalid fuel");
        this.units = units;
        this.distance = distance;
    }

    int units() { return units; }
    double distance() { return distance; }

    void set(int value) {
        if (value < 0) throw new IllegalArgumentException("Negative fuel");
        units = value;
        if (value == 0) distance = 0;
    }

    void move(double blocks, double blocksPerUnit) {
        if (blocks <= 0 || units == 0) return;
        distance += blocks;
        int spent = (int) (distance / blocksPerUnit);
        distance -= spent * blocksPerUnit;
        set(Math.max(0, units - spent));
    }
}
