package codechicken.multipart;

/** Ray-trace hit payload: the struck part's index wrapped around the part's own hit data. */
final class PartHitData {

    final int index;
    final Object data;

    PartHitData(int index, Object data) {
        this.index = index;
        this.data = data;
    }
}
