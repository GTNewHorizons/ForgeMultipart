package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

class MultipartSaveLoadCharacterizationTest {

    @Test
    void nbtContainerReadsItsPositionAndKeepsTheWholeTag() {
        MultipartSaveLoad.TileNBTContainer tile = new MultipartSaveLoad.TileNBTContainer();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("x", 12);
        tag.setInteger("y", 34);
        tag.setInteger("z", 56);
        tile.readFromNBT(tag);

        assertEquals(12, tile.xCoord);
        assertEquals(34, tile.yCoord);
        assertEquals(56, tile.zCoord);
        assertSame(tag, tile.tag());
    }
}
