package io.github.prioritize.oredeposits.deposit;

import io.github.prioritize.oredeposits.Config;


/** Central place for cycle durations and starting amounts so the drill and deposits agree. */
public final class DepositRules {
    private DepositRules() {}

    public static int cycleTicks(boolean bottomless) {
        return Config.get(bottomless ? Config.BOTTOMLESS_CYCLE_TICKS : Config.FINITE_CYCLE_TICKS);
    }

}
