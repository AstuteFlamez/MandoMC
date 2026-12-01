package net.mandomc.gameplay.vehicles;

public enum VehicleSkin {
    FACTORY("factory"),
    SCOUT_WHITE("scout_white"),
    BLUE_SQUADRON("blue_squadron");

    private final String id;

    VehicleSkin(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    static VehicleSkin alternate(String type) {
        return switch (type) {
            case "speederbike" -> SCOUT_WHITE;
            case "xwing" -> BLUE_SQUADRON;
            default -> null;
        };
    }

    static VehicleSkin restore(String type, String id) {
        var alternate = alternate(type);
        return alternate != null && alternate.id.equals(id) ? alternate : FACTORY;
    }
}
