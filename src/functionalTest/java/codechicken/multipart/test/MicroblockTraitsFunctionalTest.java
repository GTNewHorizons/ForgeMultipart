package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import codechicken.microblock.CommonMicroblock;
import codechicken.microblock.FaceMicroClass$;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockClient;
import codechicken.microblock.MicroblockGenerator;

class MicroblockTraitsFunctionalTest {

    @Test
    void generatedCommonTraitUsesMaterialShapeBoundsAndClass() {
        int material = MicroMaterialRegistry.materialID("minecraft:stone");
        Microblock part = MicroblockGenerator.create(FaceMicroClass$.MODULE$, material, false);
        CommonMicroblock common = (CommonMicroblock) part;
        assertFalse(part instanceof MicroblockClient);
        assertEquals(material, part.material());
        assertEquals(0, part.shape());
        for (int side = 0; side < 6; side++) {
            part.setShape(3, side);
            assertEquals(side, common.getSlot());
            assertEquals(1 << side, common.getSlotMask());
            assertSame(FaceMicroClass$.MODULE$, common.microClass());
            assertEquals(FaceMicroClass$.MODULE$.getClassId(), part.itemClassID());
            assertEquals(1, common.getPartialOcclusionBoxes().size());
            assertSame(part.getBounds(), common.getPartialOcclusionBoxes().get(0));
        }
    }

    @Test
    void generatedClientGetBrokenIconIsNotStrippedOnTheServer() {
        int material = MicroMaterialRegistry.materialID("minecraft:stone");
        MicroblockClient part = (MicroblockClient) ClientMicroblocks
                .create(FaceMicroClass$.MODULE$, "codechicken.microblock.FaceMicroblockClientTrait", material);
        // Forge strips the icon lookups on a dedicated server; reaching one proves the trait method survived.
        NoSuchMethodError error = assertThrows(NoSuchMethodError.class, () -> part.getBrokenIcon(0));
        assertTrue(error.getMessage().contains("Icon"), error.getMessage());
    }
}
