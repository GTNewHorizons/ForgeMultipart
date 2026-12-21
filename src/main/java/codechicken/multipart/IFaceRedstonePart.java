package codechicken.multipart;

/** A face-attached redstone part whose connections reduce to the edge between two faces. */
public interface IFaceRedstonePart extends IRedstonePart {

    /** The side of the block this part is attached to. */
    int getFace();
}
