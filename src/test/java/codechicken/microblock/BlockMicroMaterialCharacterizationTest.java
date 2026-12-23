package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.RegistrySimple;
import net.minecraft.world.IBlockAccess;

import org.junit.jupiter.api.Test;

import codechicken.lib.render.BlockRenderer.BlockFace;
import codechicken.lib.render.CCRenderPipeline;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.ColourMultiplier;
import codechicken.lib.render.uv.MultiIconTransformation;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

class BlockMicroMaterialCharacterizationTest {

    @Test
    void publicMaterialAccessPreservesStoredBlockIdentityAndAllMetadataBits() {
        Block block = new Block(Material.rock) {};
        for (int meta : new int[] { Integer.MIN_VALUE, -1, 0, 15, 17, Integer.MAX_VALUE }) {
            BlockMicroMaterial material = new BlockMicroMaterial(block, meta);
            assertSame(block, material.block());
            assertEquals(meta, material.meta());
        }
    }

    @Test
    void keepsTheExactClientOnlyBoundary() throws Exception {
        for (Method method : BlockMicroMaterial.class.getDeclaredMethods()) {
            SideOnly annotation = method.getAnnotation(SideOnly.class);
            if (method.getName().equals("loadIcons") || method.getName().equals("getBreakingIcon")
                    || method.getName().equals("getBreakingColour")) {
                assertSideOnly(annotation);
            } else {
                assertNull(annotation, method.toString());
            }
        }
    }

    @Test
    void keepsMaterialKeysDefaultsAndCommonBlockBehavior() {
        Block block = new Block(Material.rock) {};
        BlockMicroMaterial stone = new BlockMicroMaterial(block, 17);
        assertSame(block, stone.block());
        assertEquals(17, stone.meta());
        assertNull(stone.blockKey());
        assertEquals(block.getUnlocalizedName(), BlockMicroMaterial.oldKey(block));
        assertNull(BlockMicroMaterial.materialKey(block));
        assertEquals("example", BlockMicroMaterial.materialKey("example", 0));
        assertEquals("example", BlockMicroMaterial.materialKey("example", -1));
        assertEquals("example_2", BlockMicroMaterial.materialKey("example", 2));

        assertEquals(!block.isOpaqueCube(), stone.isTransparent());
        assertEquals(block.getLightValue(), stone.getLightValue());
        assertEquals(block.getHarvestLevel(1), stone.getCutterStrength());
        assertSame(block.stepSound, stone.getSound());
        assertEquals(block.getExplosionResistance(null), stone.explosionResistance(null));
        assertEquals(block.canRenderInPass(1), stone.canRenderInPass(1));
        assertEquals((block.getBlockColor() << 8) | 0xFF, stone.getColour(-1));

        assertNull(stone.icont());
        MultiIconTransformation icons = new MultiIconTransformation((net.minecraft.util.IIcon) null);
        stone.icont_$eq(icons);
        assertSame(icons, stone.icont());
    }

    @Test
    void keepsRenderHelperStateThreadLocalAndFacadeBacked() throws Exception {
        ThreadState state = new ThreadState();
        assertEquals(0, state.pass());
        assertNull(state.builder());
        state.pass_$eq(4);
        assertEquals(4, state.pass());

        MaterialRenderHelper.pass_$eq(9);
        assertEquals(9, MaterialRenderHelper.pass());
        assertEquals(9, MaterialRenderHelper$.MODULE$.pass());
        AtomicInteger otherThreadPass = new AtomicInteger(-1);
        Thread thread = new Thread(() -> otherThreadPass.set(MaterialRenderHelper.pass()));
        thread.start();
        thread.join();
        assertEquals(0, otherThreadPass.get());

        MultiIconTransformation icons = new MultiIconTransformation((net.minecraft.util.IIcon) null);
        assertSame(MaterialRenderHelper$.MODULE$, MaterialRenderHelper.start(new Vector3(), -1, icons));
        assertNotNull(MaterialRenderHelper.builder());
        MaterialRenderHelper.pass_$eq(0);
        MaterialRenderHelper.builder_$eq(null);
    }

    @Test
    void baseMaterialBuildsTheInventoryRenderPipeline() throws Exception {
        BlockMicroMaterial material = new BlockMicroMaterial(Blocks.stone, 0) {

            @Override
            public int getColour(int pass) {
                return 0x89ABCDEF;
            }
        };
        MultiIconTransformation icons = new MultiIconTransformation((net.minecraft.util.IIcon) null);
        material.icont_$eq(icons);
        CCRenderState state = CCRenderState.instance();
        state.resetInstance();
        BlockFace face = new BlockFace();
        face.side = 1;
        state.model = face;
        state.firstVertexIndex = 0;
        state.lastVertexIndex = 0;

        material.renderMicroFace(new Vector3(), -1, Cuboid6.full);

        Field operationsField = CCRenderPipeline.class.getDeclaredField("ops");
        operationsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<CCRenderState.IVertexOperation> operations = new ArrayList<>(
                (List<CCRenderState.IVertexOperation>) operationsField.get(state.pipeline));
        assertTrue(operations.contains(icons));
        assertTrue(operations.stream().anyMatch(ColourMultiplier.class::isInstance));
    }

    @Test
    void colourFollowsMaterialMetadata() {
        Block block = new Block(Material.rock) {

            @Override
            public int getRenderColor(int metadata) {
                return 0x100000 | metadata;
            }

            @Override
            public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
                assertSame(this, world.getBlock(x, y, z));
                return 0x200000 | world.getBlockMetadata(x, y, z);
            }
        };
        BlockMicroMaterial material = new BlockMicroMaterial(block, 5);
        assertEquals(0x100005FF, material.getColour(-1));
        assertEquals(0x200005FF, material.getColour(0));
    }

    @Test
    void overriddenBlockAndMetadataDriveMaterialProperties() {
        Block block = new Block(Material.rock) {

            @Override
            public int getHarvestLevel(int metadata) {
                return metadata;
            }

            @Override
            public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
                return 0x123456;
            }
        };
        block.setLightLevel(0.8f);
        block.setResistance(12);
        List<String> reads = new ArrayList<>();
        BlockMicroMaterial material = new BlockMicroMaterial(null, 0) {

            @Override
            public Block block() {
                reads.add("block");
                return block;
            }

            @Override
            public int meta() {
                reads.add("meta");
                return 23;
            }
        };
        assertTrue(reads.isEmpty(), "Construction uses the argument before subclass state is initialized");
        assertEquals(block.getLightValue(), material.getLightValue());
        assertEquals(!block.isOpaqueCube(), material.isTransparent());
        assertEquals(7, material.getCutterStrength());
        assertSame(block.stepSound, material.getSound());
        assertEquals(block.getExplosionResistance(null), material.explosionResistance(null));
        assertEquals(block.canRenderInPass(1), material.canRenderInPass(1));
        assertEquals((block.getBlockColor() << 8) | 0xFF, material.getColour(-1));
        assertEquals(0x123456FF, material.getColour(0));
        reads.clear();
        assertNotNull(material.getItem());
        assertEquals(Arrays.asList("block", "meta"), reads);
        reads.clear();
        assertThrows(NullPointerException.class, () -> material.getStrength(null));
        assertEquals(Arrays.asList("block", "block", "meta"), reads);
    }

    @Test
    void overriddenMetadataReachesBreakingAndSafeIcons() {
        IIcon icon = (IIcon) Proxy.newProxyInstance(
                IIcon.class.getClassLoader(),
                new Class<?>[] { IIcon.class },
                (proxy, method, arguments) -> { throw new AssertionError(method); });
        List<Integer> reads = new ArrayList<>();
        Block block = new Block(Material.rock) {

            @Override
            public IIcon getIcon(int side, int metadata) {
                reads.add(side);
                reads.add(metadata);
                return icon;
            }
        };
        BlockMicroMaterial material = new BlockMicroMaterial(null, 0) {

            @Override
            public Block block() {
                return block;
            }

            @Override
            public int meta() {
                return 23;
            }
        };
        assertSame(icon, material.getBreakingIcon(2));
        assertSame(icon, material.getBreakingIcon(4));
        assertEquals(Arrays.asList(2, 23, 4, 23), reads);
    }

    @Test
    void firstIconReadAfterStitchPicksUpIconsFinishedByLaterPostHandlers() throws Exception {
        IIcon early = stubIcon();
        IIcon late = stubIcon();
        AtomicReference<IIcon> current = new AtomicReference<>(early);
        Block block = new Block(Material.rock) {

            @Override
            public IIcon getIcon(int side, int metadata) {
                return current.get();
            }
        };
        String key = "fmptest:late_icon_block";
        Field objects = RegistrySimple.class.getDeclaredField("registryObjects");
        objects.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Object, Object> registry = (Map<Object, Object>) objects.get(Block.blockRegistry);
        registry.put(key, block);
        try {
            BlockMicroMaterial material = new BlockMicroMaterial(block, 0) {

                @Override
                public String blockKey() {
                    return key;
                }
            };
            material.loadIcons();
            // Another mod's TextureStitchEvent.Post handler replaces the block's icon after FMP's ran.
            current.set(late);
            MultiIconTransformation resolved = material.icont();
            assertSame(late, resolved.icons[0]);
            assertSame(late, resolved.icons[5]);
            assertSame(resolved, material.icont(), "Icons are re-resolved once per stitch, not on every read");

            MultiIconTransformation assigned = new MultiIconTransformation(early);
            material.loadIcons();
            material.icont_$eq(assigned);
            assertSame(assigned, material.icont(), "Explicitly assigned icons are not overwritten");
        } finally {
            registry.remove(key);
        }
    }

    private static IIcon stubIcon() {
        return (IIcon) Proxy.newProxyInstance(
                IIcon.class.getClassLoader(),
                new Class<?>[] { IIcon.class },
                (proxy, method, arguments) -> method.getName().equals("toString") ? "stubIcon" : null);
    }

    @Test
    void overriddenBlockKeyIsReadBeforeLoadingIcons() {
        IllegalStateException failure = new IllegalStateException("block key unavailable");
        BlockMicroMaterial material = new BlockMicroMaterial(null, 0) {

            @Override
            public String blockKey() {
                throw failure;
            }
        };
        assertSame(failure, assertThrows(IllegalStateException.class, material::loadIcons));
    }

    @Test
    void overriddenIconsAndBlockPropertiesReachTheRenderPipeline() throws Exception {
        MultiIconTransformation icons = new MultiIconTransformation((IIcon) null);
        List<String> reads = new ArrayList<>();
        BlockMicroMaterial material = new BlockMicroMaterial(null, 0) {

            @Override
            public MultiIconTransformation icont() {
                reads.add("icons");
                return icons;
            }

            @Override
            public int getColour(int pass) {
                reads.add("colour");
                return 0x89ABCDEF;
            }

            @Override
            public Block block() {
                reads.add("block");
                return null;
            }

            @Override
            public int meta() {
                reads.add("meta");
                return 23;
            }
        };
        assertTrue(reads.isEmpty());
        CCRenderState state = CCRenderState.instance();
        state.resetInstance();
        BlockFace face = new BlockFace();
        face.side = 1;
        state.model = face;
        state.firstVertexIndex = 0;
        state.lastVertexIndex = 0;
        try {
            material.renderMicroFace(new Vector3(), -1, Cuboid6.full);
            assertEquals(Arrays.asList("icons", "colour", "block", "meta"), reads);
            Field operationsField = CCRenderPipeline.class.getDeclaredField("ops");
            operationsField.setAccessible(true);
            assertTrue(((List<?>) operationsField.get(state.pipeline)).contains(icons));
        } finally {
            state.resetInstance();
            MaterialRenderHelper.pass_$eq(0);
            MaterialRenderHelper.builder_$eq(null);
        }
    }

    private static void assertSideOnly(SideOnly annotation) {
        assertNotNull(annotation);
        assertSame(Side.CLIENT, annotation.value());
    }
}
