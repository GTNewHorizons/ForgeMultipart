package codechicken.microblock;

public final class FacePlacement extends PlacementProperties {

    public static final FacePlacement INSTANCE = new FacePlacement();

    private FacePlacement() {}

    @Override
    public MicroblockClass microClass() {
        return FaceMicroClass.INSTANCE;
    }

    @Override
    public PlacementGrid placementGrid() {
        return FacePlacementGrid.INSTANCE;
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
