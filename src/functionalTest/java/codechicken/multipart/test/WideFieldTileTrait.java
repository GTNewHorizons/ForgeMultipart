package codechicken.multipart.test;

import codechicken.multipart.TileMultipart;

/** Registered by name; the compiler generates its copyFrom. */
public abstract class WideFieldTileTrait extends TileMultipart {

    private int count;
    private long ticks;
    private double level;

    public void store(int count, long ticks, double level) {
        this.count = count;
        this.ticks = ticks;
        this.level = level;
    }

    public int count() {
        return count;
    }

    public long ticks() {
        return ticks;
    }

    public double level() {
        return level;
    }
}
