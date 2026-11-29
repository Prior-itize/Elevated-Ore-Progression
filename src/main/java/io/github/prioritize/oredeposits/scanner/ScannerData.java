package io.github.prioritize.oredeposits.scanner;

/** The latest scan the client received. Plain data, no client classes, so the payload handler can live in common code. */
public final class ScannerData {
    private ScannerData() {}

    public static volatile ScanResultPayload latest;
    public static volatile long receivedAtMillis;

    public static void accept(ScanResultPayload payload) {
        latest = payload;
        receivedAtMillis = System.currentTimeMillis();
    }
}
