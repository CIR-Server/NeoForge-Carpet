package neoforge_carpet.metrics;

// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
public final class PacketCounter {
    public static long totalOut = 0L;
    public static long totalIn = 0L;

    private PacketCounter() {
    }

    public static void reset() {
        totalIn = 0L;
        totalOut = 0L;
    }
}
