package codechicken.multipart.test;

import codechicken.multipart.TileMultipartClient;

/** A trait with a field whose parent is a class below TileMultipart. */
public abstract class ClientFieldTileTrait extends TileMultipartClient {

    private int extra;

    public void storeExtra(int extra) {
        this.extra = extra;
    }

    public int extra() {
        return extra;
    }
}
