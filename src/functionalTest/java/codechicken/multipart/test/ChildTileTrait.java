package codechicken.multipart.test;

/** A trait whose generated copyFrom must call the one of its parent trait. */
public abstract class ChildTileTrait extends WideFieldTileTrait {

    private int extra;

    public void storeExtra(int extra) {
        this.extra = extra;
    }

    public int extra() {
        return extra;
    }
}
