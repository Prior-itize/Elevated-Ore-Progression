package com.example.oredeposits.deposit;

import com.example.oredeposits.Config;


/** Central place for cycle durations and starting amounts so the drill and deposits agree. */
public final class DepositRules {
    private DepositRules() {}

    public static int cycleTicks(boolean bottomless) {
        return bottomless ? Config.BOTTOMLESS_CYCLE_TICKS.get() : Config.FINITE_CYCLE_TICKS.get();
    }

}
