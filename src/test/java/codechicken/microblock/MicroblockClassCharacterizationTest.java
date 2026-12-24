package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

class MicroblockClassCharacterizationTest {

    @Test
    void registersAndLooksUpCommonClassesBeforeRejectingDuplicates() throws Exception {
        int id = 251;
        CommonMicroClass[] classes = CommonMicroClass.classes();
        assertSame(classes, CommonMicroClass.classes());
        CommonMicroClass original = classes[id];
        assertNull(original);

        RecordingCommonMicroClass first = allocateInstance(RecordingCommonMicroClass.class);
        RecordingCommonMicroClass second = allocateInstance(RecordingCommonMicroClass.class);
        first.name = "first";
        first.idDuringRegistration = -1;
        second.name = "second";
        try {
            first.register(id);
            assertEquals(1, first.registrations);
            assertEquals(0, first.idDuringRegistration);
            assertEquals(id, first.getClassId());
            assertSame(first, CommonMicroClass.getMicroClass(id << 8 | 0xA5));
            assertSame(first, CommonMicroClass.getMicroClass(id << 8 | 0x5A));

            IllegalArgumentException duplicate = assertThrows(
                    IllegalArgumentException.class,
                    () -> CommonMicroClass.registerMicroClass(second, id));
            assertEquals(
                    "Microblock class id " + id + " is already taken by first when adding second",
                    duplicate.getMessage());
            assertSame(first, classes[id]);
        } finally {
            classes[id] = original;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T allocateInstance(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field field = unsafe.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (T) unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type);
    }

    private static final class RecordingCommonMicroClass extends CommonMicroClass {

        private String name;
        private int registrations;
        private int idDuringRegistration = -1;

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.CornerMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.CommonMicroblockClientTrait";
        }

        @Override
        public float getResistanceFactor() {
            return 1;
        }

        @Override
        public int itemSlot() {
            return 0;
        }

        @Override
        public PlacementProperties placementProperties() {
            return null;
        }

        @Override
        public void register() {
            registrations++;
            idDuringRegistration = getClassId();
        }
    }
}
