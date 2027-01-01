package io.github.prioritize.oredeposits.control;

import java.util.Set;

/** Client copy of the items to hide. No client or JEI classes, so the payload handler can live in common code. */
public final class HiddenItems {
    private static Set<net.minecraft.resources.ResourceLocation> hidden = Set.of();
    private static Runnable listener = () -> {};

    private HiddenItems() {}

    public static void accept(DisabledItemsPayload payload) {
        set(Set.copyOf(payload.hidden()));
    }

    public static void set(Set<net.minecraft.resources.ResourceLocation> ids) {
        hidden = ids;
        listener.run();
    }

    public static Set<net.minecraft.resources.ResourceLocation> get() {
        return hidden;
    }

    /** Runs whenever the list changes. Set by the JEI plugin if JEI is installed. */
    public static void onChange(Runnable run) {
        listener = run;
    }
}
