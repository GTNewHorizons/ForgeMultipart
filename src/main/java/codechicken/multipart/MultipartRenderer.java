package codechicken.multipart;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.MinecraftForgeClient;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.Vector3;
import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Multipart block and tile renderer. Forge registers {@link #instance()}. Other mods link the static
 * {@link #renderWorldBlock}, so these statics keep their exact signatures.
 */
@SideOnly(Side.CLIENT)
public final class MultipartRenderer {

    private static Handler instance;

    private MultipartRenderer() {}

    /** The renderer registered with Forge. First access claims the multipart render id. */
    public static synchronized Handler instance() {
        if (instance == null) instance = new Handler();
        return instance;
    }

    public static void renderTileEntityAt(TileEntity t, double x, double y, double z, float f) {
        instance().renderTileEntityAt(t, x, y, z, f);
    }

    public static int getRenderId() {
        return instance().getRenderId();
    }

    public static boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
            RenderBlocks renderer) {
        return instance().renderWorldBlock(world, x, y, z, block, modelId, renderer);
    }

    public static void renderInventoryBlock(Block block, int meta, int modelId, RenderBlocks renderer) {
        instance().renderInventoryBlock(block, meta, modelId, renderer);
    }

    public static boolean shouldRender3DInInventory(int modelId) {
        return instance().shouldRender3DInInventory(modelId);
    }

    /**
     * The Forge render handler behind the statics. It is only created on first use, because that claims a render ID.
     */
    @SideOnly(Side.CLIENT)
    public static final class Handler extends TileEntitySpecialRenderer implements ISimpleBlockRenderingHandler {

        private Handler() {
            TileMultipart.setRenderID(RenderingRegistry.getNextAvailableRenderId());
        }

        @Override
        public void renderTileEntityAt(TileEntity t, double x, double y, double z, float f) {
            TileMultipart tile = TileMultipart.class.cast((TileMultipartClient) t);
            if (tile.jPartList().isEmpty() || !tile.hasDynamicParts()) {
                return;
            }

            CCRenderState state = CCRenderState.instance();
            state.resetInstance();
            state.pullLightmapInstance();
            state.useNormals = true;

            tile.renderDynamic(new Vector3(x, y, z), f, MinecraftForgeClient.getRenderPass());
        }

        @Override
        public int getRenderId() {
            return TileMultipart.getRenderID();
        }

        @Override
        public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
                RenderBlocks renderer) {
            TileEntity t = world.getTileEntity(x, y, z);
            if (!(t instanceof TileMultipartClient)) {
                return false;
            }

            TileMultipartClient client = (TileMultipartClient) t;
            TileMultipart tile = (TileMultipart) t;
            if (tile.jPartList().isEmpty()) {
                return false;
            }

            if (renderer.hasOverrideBlockTexture()) {
                drawBreakingPart(world, x, y, z, renderer);
                return false;
            }

            CCRenderState state = CCRenderState.instance();
            state.resetInstance();
            state.lightMatrix.locate(world, x, y, z);
            boolean b = tile.renderStatic(world, new Vector3(x, y, z), renderer);
            state.lightMatrix.access = null;
            return b;
        }

        private static void drawBreakingPart(IBlockAccess world, int x, int y, int z, RenderBlocks renderer) {
            TMultiPart part = RenderPartResolver.resolve(world, x, y, z);
            if (part instanceof ISBRHPart) {
                ((ISBRHPart) part).renderWorldBlock(world, x, y, z, renderer);
            } else if (part != null) {
                part.drawBreaking(renderer);
            }
        }

        @Override
        public void renderInventoryBlock(Block block, int meta, int modelId, RenderBlocks renderer) {}

        @Override
        public boolean shouldRender3DInInventory(int modelId) {
            return false;
        }
    }
}
