package net.mandomc.verification;

import org.bukkit.entity.Player;

/** Fire eight native punch packets at the ordinary cadence and swap operators during lockout. */
final class EWebHeatChecks {
    static void run(EWebProbe probe, Player gunner, Player relief, EWebProbe.Step handoff, EWebProbe.Step done)
            throws Exception {
        fire(probe, gunner, relief, handoff, done, 1);
    }

    private static void fire(EWebProbe probe, Player gunner, Player relief, EWebProbe.Step handoff,
            EWebProbe.Step done, int shot) throws Exception {
        EWebProbe.punch(gunner);
        probe.check(probe.bolts().size() == 1, "sustained E-Web shot " + shot + " fires");
        if (shot < 8) {
            probe.later(20, () -> fire(probe, gunner, relief, handoff, done, shot + 1));
            return;
        }
        handoff.run();
        probe.later(20, () -> {
            EWebProbe.punch(relief);
            probe.check(probe.bolts().isEmpty(), "overheated turret rejects new operator after ordinary recharge");
            probe.later(19, () -> {
                EWebProbe.punch(relief);
                probe.check(probe.bolts().isEmpty(), "repeated attack cannot shorten the two-second lockout");
                probe.later(1, () -> {
                    EWebProbe.punch(relief);
                    probe.check(probe.bolts().size() == 1, "new operator fires at two seconds without manual vent");
                    done.run();
                });
            });
        });
    }
}
