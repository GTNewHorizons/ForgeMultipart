package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Characterizes CornerMicroblockTrait shape packing and slot decoding. */
class CornerMicroblockTraitsCharacterizationTest {

    @Test
    void packsSupportedCornersThroughTheVirtualShapeSetterExactlyOnce() throws Exception {
        Fixture f = new Fixture();
        assertEquals(29, f.part.material());
        assertEquals(0, f.part.shape());
        int writes = 0;
        for (int size = 1; size <= 7; size++) {
            for (int corner = 0; corner < 8; corner++) {
                f.part.setShape(size, corner + 7);
                byte expected = (byte) (size * 16 + corner);
                assertEquals(expected, f.part.shape());
                assertEquals(expected, f.get("writtenShape"));
                assertEquals(++writes, f.get("writes"));
                assertEquals(size, f.part.getSize());
                assertEquals(corner + 7, f.corner.getSlot());
                assertEquals(1 << (corner + 7), f.corner.getSlotMask());
                assertEquals(29, f.part.material());
            }
        }
    }

    @Test
    void preservesTruncationAndOutOfRangeSlotBitsWithoutValidation() throws Exception {
        Fixture f = new Fixture();
        int[][] cases = { { 1, 6, -1, -1, 22 }, { 8, 7, -128, -8, 7 }, { 16, 7, 0, 0, 7 }, { 0, 23, 16, 1, 7 },
                { -1, 14, -9, -1, 14 }, { Integer.MAX_VALUE, Integer.MIN_VALUE, -7, -1, 16 } };
        for (int[] value : cases) {
            f.part.setShape(value[0], value[1]);
            assertEquals((byte) value[2], f.part.shape());
            assertEquals(value[3], f.part.getSize());
            assertEquals(value[4], f.corner.getSlot());
        }
        assertEquals(cases.length, f.get("writes"));
    }

    @Test
    void slotDecodingUsesTheVirtualGetterAndKeepsIntegerOverflow() throws Exception {
        Fixture f = new Fixture();
        f.set("overrideShape", boolean.class, true);
        int[][] cases = { { -8, -1 }, { 0, 7 }, { 25, 32 }, { Integer.MAX_VALUE, Integer.MIN_VALUE + 6 } };
        int reads = 0;
        for (int[] value : cases) {
            f.set("selectedShape", int.class, value[0]);
            assertEquals(value[1], f.corner.getSlot());
            assertEquals(++reads, f.get("reads"));
            assertEquals(1 << value[1], f.corner.getSlotMask());
            assertEquals(++reads, f.get("reads"));
        }
        assertEquals(0, f.get("writes"));
        assertEquals(0, f.part.shape());
    }

    /** Drives CornerMicroblockTrait as a plain class with observable virtual shape access. */
    public static final class Reference extends CornerMicroblockTrait {

        public int writes;
        public byte writtenShape;
        public int reads;
        public boolean overrideShape;
        public int selectedShape;

        public Reference() {
            material_$eq(29);
        }

        @Override
        public void shape_$eq(byte value) {
            writes++;
            writtenShape = value;
            super.shape_$eq(value);
        }

        @Override
        public int getShape() {
            reads++;
            return overrideShape ? selectedShape : super.getShape();
        }
    }

    private static final class Fixture {

        final Microblock part = new Reference();
        final CornerMicroblock corner = (CornerMicroblock) part;

        Object get(String name) throws Exception {
            return Reference.class.getField(name).get(part);
        }

        void set(String name, Class<?> type, Object value) throws Exception {
            Reference.class.getField(name).set(part, value);
        }
    }
}
