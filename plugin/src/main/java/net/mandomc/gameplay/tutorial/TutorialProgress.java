package net.mandomc.gameplay.tutorial;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** One selected lesson per private session. Only observed objectives advance its route. */
public final class TutorialProgress {
    public enum Step { WARP, MINING, SMELTING, CRAFTING, MAP, WILDERNESS, CREATE, CLAIM, DISBAND,
        COMBAT, RECIPES, SABER, BUY, SELL, FUEL, PLACE, BOARD, FLIGHT, RIGHT, LEFT, STOP, TARGET, LAND, EVENTS, COMPLETE }

    public enum Section {
        SURVIVAL(0, Step.MINING, Step.SMELTING, Step.CRAFTING),
        CLANS(1, Step.MAP, Step.WILDERNESS, Step.CREATE, Step.CLAIM, Step.DISBAND),
        BLASTER(2, Step.COMBAT),
        SHOPS(3, Step.BUY, Step.SELL),
        VEHICLES(4, Step.FUEL, Step.PLACE, Step.BOARD, Step.FLIGHT, Step.RIGHT, Step.LEFT, Step.STOP, Step.TARGET, Step.LAND, Step.WARP),
        SABER(5, Step.SABER, Step.RECIPES);

        private final int bit;
        private final List<Step> steps;
        Section(int bit, Step... steps) {
            this.bit = 1 << bit;
            this.steps = List.of(steps);
        }
        public int bit() { return bit; }
        // Blaster inherits the completion bit and ledger receipt from the original combat lesson.
        public String receipt() { return this == BLASTER ? "COMBAT" : name(); }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public static Section parse(String id) {
            return Arrays.stream(values()).filter(section -> section.id().equalsIgnoreCase(id)).findFirst().orElse(null);
        }
    }

    private final Section section;
    private int index;
    private int kills;
    private long flightMillis;

    public TutorialProgress(Section section) { this.section = section; }
    public Step step() { return index == section.steps.size() ? Step.COMPLETE : section.steps.get(index); }
    public Section section() { return section; }
    public float fraction() { return (float) index / section.steps.size(); }
    public int kills() { return kills; }
    public long flightMillis() { return flightMillis; }

    public boolean advance(Step expected) {
        if (step() != expected || expected == Step.COMPLETE) return false;
        index++;
        return true;
    }
    public boolean kill(int required) { return step() == Step.COMBAT && ++kills >= required && advance(Step.COMBAT); }
    public boolean fly(boolean piloting, boolean airborne, long elapsed, long required) {
        if (step() != Step.FLIGHT || !piloting || !airborne) return false;
        flightMillis += Math.max(0, Math.min(250, elapsed));
        return flightMillis >= required && advance(Step.FLIGHT);
    }
    public static boolean clanName(String name) { return name.matches("[A-Za-z0-9_]{3,16}"); }
}
