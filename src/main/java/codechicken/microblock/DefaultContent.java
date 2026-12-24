package codechicken.microblock;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

public final class DefaultContent {

    private DefaultContent() {}

    public static void load() {
        FaceMicroClass.INSTANCE.register(0);
        HollowMicroClass.INSTANCE.register(1);
        CornerMicroClass.INSTANCE.register(2);
        EdgeMicroClass.INSTANCE.register(3);
        PostMicroClass.INSTANCE.register();

        BlockMicroMaterial.createAndRegister(Blocks.stone, 0);
        registerVariants(Blocks.dirt, 3);
        BlockMicroMaterial.createAndRegister(Blocks.cobblestone, 0);
        registerVariants(Blocks.planks, 6);
        registerVariants(Blocks.log, 4);
        registerVariants(Blocks.log2, 2, "tile.log2");
        registerVariants(Blocks.leaves, 4);
        registerVariants(Blocks.leaves2, 2, "tile.leaves2");
        BlockMicroMaterial.createAndRegister(Blocks.sponge, 0);
        BlockMicroMaterial.createAndRegister(Blocks.glass, 0);
        BlockMicroMaterial.createAndRegister(Blocks.lapis_block, 0);
        registerVariants(Blocks.sandstone, 3);
        registerVariants(Blocks.wool, 16);
        BlockMicroMaterial.createAndRegister(Blocks.gold_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.iron_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.brick_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.bookshelf, 0);
        BlockMicroMaterial.createAndRegister(Blocks.mossy_cobblestone, 0);
        BlockMicroMaterial.createAndRegister(Blocks.obsidian, 0);
        BlockMicroMaterial.createAndRegister(Blocks.diamond_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.ice, 0);
        BlockMicroMaterial.createAndRegister(Blocks.snow, 0);
        BlockMicroMaterial.createAndRegister(Blocks.clay, 0);
        BlockMicroMaterial.createAndRegister(Blocks.netherrack, 0);
        BlockMicroMaterial.createAndRegister(Blocks.soul_sand, 0);
        BlockMicroMaterial.createAndRegister(Blocks.glowstone, 0);
        registerVariants(Blocks.stonebrick, 4);
        BlockMicroMaterial.createAndRegister(Blocks.nether_brick, 0);
        BlockMicroMaterial.createAndRegister(Blocks.end_stone, 0);
        BlockMicroMaterial.createAndRegister(Blocks.emerald_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.redstone_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.quartz_block, 0);
        registerVariants(Blocks.stained_hardened_clay, 16);
        BlockMicroMaterial.createAndRegister(Blocks.hardened_clay, 0);
        BlockMicroMaterial.createAndRegister(Blocks.coal_block, 0);
        BlockMicroMaterial.createAndRegister(Blocks.packed_ice, 0);
        registerVariants(Blocks.stained_glass, 16);

        MicroMaterialRegistry
                .remapName(BlockMicroMaterial.oldKey(Blocks.grass), BlockMicroMaterial.materialKey(Blocks.grass));
        MicroMaterialRegistry.registerMaterial(new GrassMicroMaterial(), BlockMicroMaterial.materialKey(Blocks.grass));
        MicroMaterialRegistry
                .remapName(BlockMicroMaterial.oldKey(Blocks.mycelium), BlockMicroMaterial.materialKey(Blocks.mycelium));
        MicroMaterialRegistry.registerMaterial(
                new TopMicroMaterial(Blocks.mycelium, 0),
                BlockMicroMaterial.materialKey(Blocks.mycelium));

        MicroMaterialRegistry.registerMaterial(MissingMicroMaterial.INSTANCE, MissingMicroMaterial.key());
    }

    private static void registerVariants(Block block, int count) {
        registerVariants(block, count, BlockMicroMaterial.oldKey(block));
    }

    private static void registerVariants(Block block, int count, String oldName) {
        for (int meta = 0; meta < count; meta++) {
            BlockMicroMaterial.createAndRegister(block, meta, BlockMicroMaterial.materialKey(block), oldName);
        }
    }
}
