package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.BlockCoord;

class MicroblockPlacementCharacterizationTest {

    @Test
    void keepsDefaultPropertiesAndExecutableConsumption() {
        PlacementProperties properties = new PlacementProperties() {

            @Override
            public int opposite(int slot, int side) {
                return slot + side;
            }

            @Override
            public MicroblockClass microClass() {
                return null;
            }

            @Override
            public PlacementGrid placementGrid() {
                return null;
            }
        };
        assertTrue(properties.sneakOpposite(2, 3));
        assertTrue(properties.expand(2, 3));
        assertNull(properties.customPlacement(null));

        BlockCoord pos = new BlockCoord(1, 2, 3);
        AdditionPlacement addition = new AdditionPlacement(pos, null);
        ExpandingPlacement expansion = new ExpandingPlacement(pos, null, null);
        assertSame(pos, addition.pos());
        assertNull(addition.part());
        assertSame(pos, expansion.pos());
        assertNull(expansion.part());

        ItemStack stack = new ItemStack(net.minecraft.init.Items.stick, 4);
        addition.consume(null, null, stack);
        expansion.consume(null, null, stack);
        assertEquals(2, stack.stackSize);
    }
}
