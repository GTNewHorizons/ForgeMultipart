package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import codechicken.multipart.examples.RenderIdExample;

class TileMultipartRenderIdTest {

    @Test
    void accessorsExampleAndBlockShareOneGlobalValueWithoutValidation() {
        int previous = TileMultipart.getRenderID();
        BlockMultipart first = new BlockMultipart();
        BlockMultipart second = new BlockMultipart();
        try {
            for (int value : new int[] { -1, 0, 37, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
                TileMultipart.setRenderID(value);
                assertEquals(value, TileMultipart.getRenderID());
                assertEquals(value, RenderIdExample.multipartRenderType());
                assertEquals(value, first.getRenderType());
                assertEquals(value, second.getRenderType());
            }
        } finally {
            TileMultipart.setRenderID(previous);
        }
    }

    @Test
    void uninitializedRenderIdIsTheSharedMinusOneSentinel() {
        assertEquals(-1, TileMultipart.getRenderID());
        assertEquals(-1, new BlockMultipart().getRenderType());
    }
}
