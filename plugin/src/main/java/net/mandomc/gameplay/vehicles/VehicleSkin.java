package net.mandomc.gameplay.vehicles;

import java.util.List;

public enum VehicleSkin {
    FACTORY("factory"),
    SCOUT_WHITE("scout_white"),
    BLUE_SQUADRON("blue_squadron"),
    PARTISAN_XWING("partisan_xwing"),
    PARTISAN_UWING("partisan_uwing"),
    CARSON_TEVA("carson_teva"),
    SABINE_WREN("sabine_wren");

    private final String id;

    VehicleSkin(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    static List<VehicleSkin> alternates(String type) {
        return switch (type) {
            case "speederbike" -> List.of(SCOUT_WHITE);
            case "xwing" -> List.of(BLUE_SQUADRON, PARTISAN_XWING, CARSON_TEVA);
            case "uwing" -> List.of(PARTISAN_UWING);
            case "tiefighter" -> List.of(SABINE_WREN);
            default -> List.of();
        };
    }

    static VehicleSkin restore(String type, String id) {
        for (var skin : alternates(type)) {
            if (skin.id.equals(id)) return skin;
        }
        return FACTORY;
    }
}
