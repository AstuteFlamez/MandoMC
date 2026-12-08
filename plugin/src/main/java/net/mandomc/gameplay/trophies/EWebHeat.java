package net.mandomc.gameplay.trophies;

import org.bukkit.configuration.ConfigurationSection;

/** Heat stored at the last successful shot. A fully heated emplacement starts cooling immediately. */
record EWebHeat(int stored, long lastShot) {
    static final EWebHeat COLD = new EWebHeat(0, 0);

    record Rules(int shots, int passiveDelay, int lockout) {
        Rules(ConfigurationSection config) {
            this(config.getInt("shots-to-overheat", 8), config.getInt("passive-cooling-delay-ticks", 30),
                    config.getInt("overheat-lockout-ticks", 40));
        }

        Rules {
            if (shots < 1 || shots > 100 || passiveDelay < 0 || passiveDelay > 1200 || lockout < 1 || lockout > 1200)
                throw new IllegalArgumentException("combat/e-web.yml: invalid shots-to-overheat, cooling delay or lockout");
        }

        int capacity() { return shots * lockout; }
    }

    int remaining(Rules rules, long now) {
        long delay = stored == rules.capacity() ? 0 : rules.passiveDelay();
        long elapsed = Math.clamp(now - lastShot - delay, 0, rules.lockout());
        return Math.max(0, stored - (int) elapsed * rules.shots());
    }

    int lockedTicks(Rules rules, long now) {
        if (stored != rules.capacity()) return 0;
        return (int) Math.clamp(rules.lockout() - (now - lastShot), 0, rules.lockout());
    }

    EWebHeat fired(Rules rules, long now) {
        if (lockedTicks(rules, now) > 0) return this;
        // One shot contributes exactly 1/shots of the gauge, including after partial cooling.
        return new EWebHeat(Math.min(rules.capacity(), remaining(rules, now) + rules.lockout()), now);
    }
}
