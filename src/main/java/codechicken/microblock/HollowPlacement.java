package codechicken.microblock;

public final class HollowPlacement extends PlacementProperties {

    public static final HollowPlacement INSTANCE = new HollowPlacement();

    private static final PlacementGrid GRID = new FaceEdgeGrid(3 / 8D);

    private HollowPlacement() {}

    @Override
    public MicroblockClass microClass() {
        return HollowMicroClass.INSTANCE;
    }

    @Override
    public PlacementGrid placementGrid() {
        return GRID;
    }

    @Override
    public int opposite(int slot, int side) {
        return slot ^ 1;
    }

    @Override
    public boolean expand(int slot, int side) {
        return sneakOpposite(slot, side);
    }

    @Override
    public boolean sneakOpposite(int slot, int side) {
        return slot == (side ^ 1);
    }
}
