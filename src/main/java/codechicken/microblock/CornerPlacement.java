package codechicken.microblock;

public final class CornerPlacement extends PlacementProperties {

    public static final CornerPlacement INSTANCE = new CornerPlacement();

    private CornerPlacement() {}

    @Override
    public MicroblockClass microClass() {
        return CornerMicroClass.INSTANCE;
    }

    @Override
    public PlacementGrid placementGrid() {
        return CornerPlacementGrid.INSTANCE;
    }

    @Override
    public int opposite(int slot, int side) {
        return ((slot - 7) ^ (1 << (side >> 1))) + 7;
    }
}
