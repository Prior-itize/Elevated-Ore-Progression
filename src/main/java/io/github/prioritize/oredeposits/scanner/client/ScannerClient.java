package io.github.prioritize.oredeposits.scanner.client;

import net.minecraft.client.Minecraft;

/** Client entry points for the scanner. Only called on the client. */
public final class ScannerClient {
    private ScannerClient() {}

    public static void openScreen() {
        Minecraft.getInstance().setScreen(new DepositScannerScreen());
    }
}
