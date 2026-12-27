package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import codechicken.lib.raytracer.ExtendedMOP;
import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.raytracer.RayTracer;
import codechicken.lib.vec.BlockCoord;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.INeighborTileChange;
import codechicken.multipart.TFacePart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.handler.MultipartProxy;
import codechicken.multipart.handler.MultipartSPH;
import codechicken.multipart.minecraft.LeverPart;

/** What vanilla and other mods see of a multipart through its block: every call has to reach the right parts. */
class BlockMultipartFunctionalTest {

    private static final BlockCoord POS = new BlockCoord(-150, 200, -150);
    private static final Cuboid6 SLAB = new Cuboid6(0, 0, 0, 1, 0.25, 1);
    private static final Cuboid6 PEG = new Cuboid6(0.25, 0.5, 0.25, 0.75, 0.75, 0.75);

    private WorldServer world;
    private EntityPlayerMP player;
    private BlockMultipart block;
    private BoxPart slab;
    private BoxPart peg;
    private ItemStack previousHeld;
    private double[] previousPosition;
    private float previousYaw;
    private float previousPitch;

    @BeforeEach
    void setUp() {
        world = MinecraftServer.getServer().worldServers[0];
        player = FakePlayerFactory.getMinecraft(world);
        previousHeld = player.inventory.mainInventory[player.inventory.currentItem];
        previousPosition = new double[] { player.posX, player.posY, player.posZ };
        previousYaw = player.rotationYaw;
        previousPitch = player.rotationPitch;
        block = MultipartProxy.block();
        slab = new BoxPart("slab", SLAB, Items.brick);
        peg = new BoxPart("peg", PEG, Items.stick);
        // Dropped items only spawn in loaded chunks.
        world.getChunkFromBlockCoords(POS.x, POS.z);
        clear();
    }

    /** The fake player is shared with other tests. */
    @AfterEach
    void tearDown() {
        clear();
        // Drops the updates that the changes above queued for watching players.
        MultipartSPH.onTickEnd(Collections.<EntityPlayerMP>emptyList());
        player.inventory.mainInventory[player.inventory.currentItem] = previousHeld;
        player.setPositionAndRotation(
                previousPosition[0],
                previousPosition[1],
                previousPosition[2],
                previousYaw,
                previousPitch);
    }

    private void clear() {
        for (int y = POS.y + 1; y >= POS.y - 1; y--) {
            world.setBlockToAir(POS.x + 1, y, POS.z);
            world.setBlockToAir(POS.x, y, POS.z);
        }
        takeDrops();
        player.inventory.mainInventory[player.inventory.currentItem] = null;
    }

    @Test
    void activationAndClicksReachOnlyThePartUnderTheCrosshair() {
        place(slab, peg);
        ItemStack held = new ItemStack(Items.apple);
        player.inventory.mainInventory[player.inventory.currentItem] = held;

        aimDown(0.5, 0.5);
        assertTrue(activate());
        block.onBlockClicked(world, POS.x, POS.y, POS.z, player);
        assertEquals(Arrays.asList("activate", "click"), peg.events);
        assertEquals(Collections.emptyList(), slab.events);
        assertEquals("peg", peg.hit.data, "The part gets back its own hit data, not the block's part index");
        assertEquals(1, peg.hit.sideHit);
        assertSame(held, peg.held);

        aimDown(0.1, 0.1);
        slab.activates = false;
        assertFalse(activate());
        assertEquals(Collections.singletonList("activate"), slab.events);
        assertEquals("slab", slab.hit.data);
        assertEquals(2, peg.events.size());

        aimAway();
        assertFalse(activate());
        block.onBlockClicked(world, POS.x, POS.y, POS.z, player);
        assertEquals(1, slab.events.size());
        assertEquals(2, peg.events.size());
    }

    @Test
    void rayTracesReportTheNearestPartFirst() {
        place(slab, peg);
        Vec3 above = Vec3.createVectorHelper(POS.x + 0.5, POS.y + 2, POS.z + 0.5);
        Vec3 below = Vec3.createVectorHelper(POS.x + 0.5, POS.y - 1, POS.z + 0.5);

        assertEquals(1, BlockMultipart.hitPartIndex(world.rayTraceBlocks(above, below)));
        assertEquals(0, BlockMultipart.hitPartIndex(world.rayTraceBlocks(below, above)));
        List<Integer> order = new ArrayList<>();
        for (ExtendedMOP hit : block.rayTraceAll(world, POS.x, POS.y, POS.z, above, below)) {
            order.add(BlockMultipart.hitPartIndex(hit));
        }
        assertEquals(Arrays.asList(1, 0), order);
        assertEquals(-1, BlockMultipart.hitPartIndex(null));
        assertEquals(-1, BlockMultipart.hitPartIndex(new MovingObjectPosition(0, 0, 0, 0, above)));
    }

    @Test
    void breakingRemovesAndDropsOnePartAtATime() {
        place(slab, peg);

        aimDown(0.5, 0.5);
        assertFalse(player.theItemInWorldManager.tryHarvestBlock(POS.x, POS.y, POS.z), "The slab is still there");
        assertEquals(Collections.singletonList(Items.stick), takeDrops());
        assertEquals(Collections.singletonList(slab), tile().jPartList());
        assertNull(peg.tile());

        // The same aim now goes through to the slab.
        assertTrue(player.theItemInWorldManager.tryHarvestBlock(POS.x, POS.y, POS.z));
        assertEquals(Collections.singletonList(Items.brick), takeDrops(), "The block adds no drops of its own");
        assertTrue(world.isAirBlock(POS.x, POS.y, POS.z));
        assertNull(world.getTileEntity(POS.x, POS.y, POS.z));
    }

    @Test
    void creativeBreakingDropsNothing() {
        place(slab, peg);
        aimDown(0.5, 0.5);
        boolean previousMode = player.capabilities.isCreativeMode;
        player.capabilities.isCreativeMode = true;
        try {
            assertFalse(block.removedByPlayer(world, player, POS.x, POS.y, POS.z));
        } finally {
            player.capabilities.isCreativeMode = previousMode;
        }
        assertEquals(Collections.emptyList(), takeDrops());
        assertEquals(Collections.singletonList(slab), tile().jPartList());
    }

    /** A quarry-style removal has no ray trace to pick a part with, so the whole block goes. */
    @Test
    void breakingWithoutAHitDropsEveryPart() {
        place(slab, peg);
        aimAway();

        assertTrue(block.removedByPlayer(world, player, POS.x, POS.y, POS.z));

        assertEquals(Arrays.asList(Items.brick, Items.stick), takeDrops());
        assertTrue(world.isAirBlock(POS.x, POS.y, POS.z));
        assertNull(world.getTileEntity(POS.x, POS.y, POS.z));
    }

    @Test
    void dropsArePartDropsInOrderAndOnlyOnTheServer() {
        place(slab, peg);

        List<Item> items = new ArrayList<>();
        for (ItemStack stack : block.getDrops(world, POS.x, POS.y, POS.z, 0, 3)) items.add(stack.getItem());
        assertEquals(Arrays.asList(Items.brick, Items.stick), items);
        assertEquals(0, block.quantityDropped(0, 3, world.rand));

        world.isRemote = true;
        try {
            assertTrue(block.getDrops(world, POS.x, POS.y, POS.z, 0, 0).isEmpty());
        } finally {
            world.isRemote = false;
        }
    }

    @Test
    void hardnessAndPickingFollowTheStruckPart() {
        place(slab, peg);
        slab.strength = 3;
        peg.strength = 15;

        aimDown(0.5, 0.5);
        assertEquals(0.5f, block.getPlayerRelativeBlockHardness(player, world, POS.x, POS.y, POS.z));
        assertSame(Items.stick, pick().getItem());
        aimDown(0.1, 0.1);
        assertEquals(0.1f, block.getPlayerRelativeBlockHardness(player, world, POS.x, POS.y, POS.z));
        assertSame(Items.brick, pick().getItem());

        aimAway();
        assertEquals(0.01f, block.getPlayerRelativeBlockHardness(player, world, POS.x, POS.y, POS.z));
        MovingObjectPosition foreign = new MovingObjectPosition(POS.x, POS.y, POS.z, 1, player.getLook(1));
        assertNull(block.getPickBlock(foreign, world, POS.x, POS.y, POS.z));
    }

    @Test
    void entitiesCollideWithEachPartBox() {
        place(slab, peg);

        assertEquals(Arrays.asList(SLAB, PEG), collisions(0, 1));
        assertEquals(Collections.singletonList(SLAB), collisions(0, 0.4));
        assertEquals(Collections.singletonList(PEG), collisions(0.6, 0.7));
        assertEquals(Collections.emptyList(), collisions(0.8, 1));

        block.onEntityCollidedWithBlock(world, POS.x, POS.y, POS.z, player);
        assertSame(player, slab.collided);
        assertSame(player, peg.collided);
    }

    @Test
    void lightAndBlastResistanceAreTheStrongestPart() {
        slab.light = 4;
        slab.resistance = 30;
        peg.light = 11;
        peg.resistance = 2;
        place(slab, peg);

        assertEquals(11, world.getBlock(POS.x, POS.y, POS.z).getLightValue(world, POS.x, POS.y, POS.z));
        assertEquals(30f, block.getExplosionResistance(player, world, POS.x, POS.y, POS.z, 0, 0, 0));
    }

    /** Vanilla asks from the neighbor's side, so the block has to flip it before asking the parts. */
    @Test
    void redstoneOutputUsesTheFaceTowardsTheNeighbor() {
        world.setBlock(POS.x, POS.y - 1, POS.z, Blocks.stone, 0, 0);
        LeverPart lever = new LeverPart(5);
        place(slab, lever);
        assertTrue(block.canProvidePower());
        assertEquals(0, world.isBlockProvidingPowerTo(POS.x, POS.y, POS.z, 0));
        assertFalse(world.isBlockIndirectlyGettingPowered(POS.x, POS.y - 1, POS.z));

        lever.activate(player, null, null);

        for (int side = 0; side < 6; side++) {
            // Side 1 is what the stone below asks with: power leaving through the lever's bottom face.
            assertEquals(side == 1 ? 15 : 0, world.isBlockProvidingPowerTo(POS.x, POS.y, POS.z, side), "side " + side);
            assertEquals(15, block.isProvidingWeakPower(world, POS.x, POS.y, POS.z, side), "side " + side);
        }
        assertTrue(world.isBlockIndirectlyGettingPowered(POS.x, POS.y - 1, POS.z));
    }

    @Test
    void redstoneWireConnectsToAndIsPoweredByAPart() {
        world.setBlock(POS.x, POS.y - 1, POS.z, Blocks.stone, 0, 0);
        LeverPart lever = new LeverPart(5);
        place(slab, lever);
        int east = 1; // In vanilla's canConnectRedstone numbering, which has its own order.
        assertFalse(block.canConnectRedstone(world, POS.x, POS.y, POS.z, east), "Nothing there connects back");

        world.setBlock(POS.x + 1, POS.y - 1, POS.z, Blocks.stone, 0, 0);
        world.setBlock(POS.x + 1, POS.y, POS.z, Blocks.redstone_wire, 0, 3);
        assertTrue(block.canConnectRedstone(world, POS.x, POS.y, POS.z, east));
        assertEquals(0, world.getBlockMetadata(POS.x + 1, POS.y, POS.z));

        lever.activate(player, null, null);
        assertEquals(15, world.getBlockMetadata(POS.x + 1, POS.y, POS.z));
        lever.activate(player, null, null);
        assertEquals(0, world.getBlockMetadata(POS.x + 1, POS.y, POS.z));
    }

    @Test
    void onlySolidFacePartsMakeASideSolid() {
        place(slab);
        assertFalse(world.isSideSolid(POS.x, POS.y, POS.z, ForgeDirection.UP));
        assertFalse(Blocks.torch.canPlaceBlockAt(world, POS.x, POS.y + 1, POS.z));

        place(new CoverPart(1));
        assertTrue(world.isSideSolid(POS.x, POS.y, POS.z, ForgeDirection.UP));
        assertFalse(world.isSideSolid(POS.x, POS.y, POS.z, ForgeDirection.DOWN));
        assertTrue(block.isBlockSolid(world, POS.x, POS.y, POS.z, 1));
        assertTrue(Blocks.torch.canPlaceBlockAt(world, POS.x, POS.y + 1, POS.z));
    }

    @Test
    void aPartCanAllowTorchesWithoutBeingSolid() {
        peg.torchOnTop = true;
        place(slab, peg);

        assertFalse(world.isSideSolid(POS.x, POS.y, POS.z, ForgeDirection.UP));
        assertTrue(Blocks.torch.canPlaceBlockAt(world, POS.x, POS.y + 1, POS.z));
    }

    @Test
    void neighborChangesReachTheParts() {
        TileWatcherPart watcher = new TileWatcherPart();
        place(slab, watcher);
        slab.events.clear();

        world.setBlock(POS.x + 1, POS.y, POS.z, Blocks.stone, 0, 3);
        assertEquals(Collections.singletonList("neighbor"), slab.events);

        assertTrue(block.getWeakChanges(world, POS.x, POS.y, POS.z));
        watcher.sides.clear();
        block.onNeighborChange(world, POS.x, POS.y, POS.z, POS.x + 1, POS.y, POS.z);
        assertEquals(Collections.singletonList(5), watcher.sides);
    }

    /** Between a block change and its tile, or after a failed load, the block exists without parts. */
    @Test
    void aBlockWithoutPartsActsLikeAir() {
        world.setBlock(POS.x, POS.y, POS.z, block, 0, 0);
        assertNull(BlockMultipart.getTile(world, POS.x, POS.y, POS.z));
        aimDown(0.5, 0.5);

        assertTrue(world.isAirBlock(POS.x, POS.y, POS.z));
        assertTrue(block.isReplaceable(world, POS.x, POS.y, POS.z));
        assertFalse(activate());
        block.onBlockClicked(world, POS.x, POS.y, POS.z, player);
        block.onNeighborBlockChange(world, POS.x, POS.y, POS.z, Blocks.stone);
        block.onNeighborChange(world, POS.x, POS.y, POS.z, POS.x + 1, POS.y, POS.z);
        block.onEntityCollidedWithBlock(world, POS.x, POS.y, POS.z, player);
        assertNull(pick());
        assertEquals(Collections.emptyList(), collisions(0, 1));
        assertTrue(block.getDrops(world, POS.x, POS.y, POS.z, 0, 0).isEmpty());
        assertFalse(world.isSideSolid(POS.x, POS.y, POS.z, ForgeDirection.UP));
        assertFalse(block.canPlaceTorchOnTop(world, POS.x, POS.y, POS.z));
        assertEquals(0, block.getLightValue(world, POS.x, POS.y, POS.z));
        assertEquals(0f, block.getExplosionResistance(player, world, POS.x, POS.y, POS.z, 0, 0, 0));
        assertEquals(0, block.isProvidingStrongPower(world, POS.x, POS.y, POS.z, 1));
        assertEquals(0, block.isProvidingWeakPower(world, POS.x, POS.y, POS.z, 1));
        assertFalse(block.canConnectRedstone(world, POS.x, POS.y, POS.z, 1));
        assertFalse(block.getWeakChanges(world, POS.x, POS.y, POS.z));

        assertTrue(block.removedByPlayer(world, player, POS.x, POS.y, POS.z));
        assertSame(Blocks.air, world.getBlock(POS.x, POS.y, POS.z));
    }

    private void place(TMultiPart... parts) {
        for (TMultiPart part : parts) TileMultipart.addPart(world, POS, part);
        for (TMultiPart part : parts) if (part instanceof BoxPart) ((BoxPart) part).events.clear();
        assertSame(block, world.getBlock(POS.x, POS.y, POS.z));
    }

    private TileMultipart tile() {
        TileMultipart tile = BlockMultipart.getTile(world, POS.x, POS.y, POS.z);
        assertNotNull(tile);
        return tile;
    }

    private void aimDown(double x, double z) {
        aim(x, z, 90);
    }

    private void aimAway() {
        aim(0.5, 0.5, -90);
    }

    private void aim(double x, double z, float pitch) {
        // Puts the eyes two blocks above the bottom of the block, well within reach.
        player.setPositionAndRotation(POS.x + x, POS.y + 2 - player.getEyeHeight(), POS.z + z, 0, pitch);
    }

    private boolean activate() {
        return block.onBlockActivated(world, POS.x, POS.y, POS.z, player, 0, 0, 0, 0);
    }

    private ItemStack pick() {
        MovingObjectPosition hit = RayTracer.retraceBlock(world, player, POS.x, POS.y, POS.z);
        return block.getPickBlock(hit, world, POS.x, POS.y, POS.z);
    }

    /** The boxes, relative to the block, that stop an entity spanning these heights within it. */
    private List<Cuboid6> collisions(double minY, double maxY) {
        List<AxisAlignedBB> found = new ArrayList<>();
        AxisAlignedBB entity = AxisAlignedBB
                .getBoundingBox(POS.x, POS.y + minY, POS.z, POS.x + 1, POS.y + maxY, POS.z + 1);
        block.addCollisionBoxesToList(world, POS.x, POS.y, POS.z, entity, found, player);
        List<Cuboid6> boxes = new ArrayList<>();
        for (AxisAlignedBB box : found) {
            Cuboid6 local = new Cuboid6(box.offset(-POS.x, -POS.y, -POS.z));
            boxes.add(matching(local));
        }
        return boxes;
    }

    /** Cuboid6 has no equals, so known boxes are mapped back to their constants. */
    private static Cuboid6 matching(Cuboid6 box) {
        for (Cuboid6 known : new Cuboid6[] { SLAB, PEG }) {
            if (known.min.equalsT(box.min) && known.max.equalsT(box.max)) return known;
        }
        return box;
    }

    /** Removes the item entities around the block, returning their items in spawn order. */
    @SuppressWarnings("unchecked")
    private List<Item> takeDrops() {
        AxisAlignedBB area = AxisAlignedBB
                .getBoundingBox(POS.x - 1, POS.y - 1, POS.z - 1, POS.x + 2, POS.y + 2, POS.z + 2);
        List<EntityItem> entities = new ArrayList<>(world.getEntitiesWithinAABB(EntityItem.class, area));
        entities.sort((a, b) -> Integer.compare(a.getEntityId(), b.getEntityId()));
        List<Item> items = new ArrayList<>();
        for (EntityItem entity : entities) {
            items.add(entity.getEntityItem().getItem());
            world.removeEntity(entity);
            world.getChunkFromChunkCoords(entity.chunkCoordX, entity.chunkCoordZ).removeEntity(entity);
        }
        return items;
    }

    private static class PlainPart extends TMultiPart {

        @Override
        public String getType() {
            return "mc_torch"; // Adding a part writes its network ID, so the type has to be a registered one.
        }

        @Override
        public boolean doesTick() {
            return false;
        }
    }

    private static final class BoxPart extends PlainPart {

        private final String name;
        private final Cuboid6 bounds;
        private final Item drop;
        private final List<String> events = new ArrayList<>();
        private ExtendedMOP hit;
        private ItemStack held;
        private Entity collided;
        private boolean activates = true;
        private boolean torchOnTop;
        private float strength;
        private int light;
        private float resistance;

        private BoxPart(String name, Cuboid6 bounds, Item drop) {
            this.name = name;
            this.bounds = bounds;
            this.drop = drop;
        }

        @Override
        public Iterable<IndexedCuboid6> getSubParts() {
            return Collections.singletonList(new IndexedCuboid6(name, bounds));
        }

        @Override
        public Iterable<Cuboid6> getCollisionBoxes() {
            return Collections.singletonList(bounds);
        }

        @Override
        public Iterable<ItemStack> getDrops() {
            return Collections.singletonList(new ItemStack(drop));
        }

        @Override
        public ItemStack pickItem(MovingObjectPosition hit) {
            assertEquals(name, ((ExtendedMOP) hit).data);
            return new ItemStack(drop);
        }

        @Override
        public float getStrength(MovingObjectPosition hit, EntityPlayer player) {
            assertEquals(name, ((ExtendedMOP) hit).data);
            return strength;
        }

        @Override
        public boolean activate(EntityPlayer player, MovingObjectPosition hit, ItemStack item) {
            record("activate", hit, item);
            return activates;
        }

        @Override
        public void click(EntityPlayer player, MovingObjectPosition hit, ItemStack item) {
            record("click", hit, item);
        }

        private void record(String event, MovingObjectPosition hit, ItemStack item) {
            events.add(event);
            this.hit = (ExtendedMOP) hit;
            held = item;
        }

        @Override
        public void onNeighborChanged() {
            events.add("neighbor");
        }

        @Override
        public void onEntityCollision(Entity entity) {
            collided = entity;
        }

        @Override
        public boolean canPlaceTorchOnTop() {
            return torchOnTop;
        }

        @Override
        public int getLightValue() {
            return light;
        }

        @Override
        public float explosionResistance(Entity entity) {
            return resistance;
        }
    }

    private static final class CoverPart extends PlainPart implements TFacePart {

        private final int face;

        private CoverPart(int face) {
            this.face = face;
        }

        @Override
        public int getSlotMask() {
            return 1 << face;
        }

        @Override
        public boolean solid(int side) {
            return true;
        }

        @Override
        public int redstoneConductionMap() {
            return 0;
        }
    }

    private static final class TileWatcherPart extends PlainPart implements INeighborTileChange {

        private final List<Integer> sides = new ArrayList<>();

        @Override
        public void onNeighborTileChanged(int side, boolean weak) {
            sides.add(side);
        }

        @Override
        public boolean weakTileChanges() {
            return true;
        }
    }
}
