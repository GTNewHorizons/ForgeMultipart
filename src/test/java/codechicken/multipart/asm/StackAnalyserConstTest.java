package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

import codechicken.multipart.asm.StackAnalyser.Const;

class StackAnalyserConstTest {

    @Test
    void classifiesEveryBoxedPrimitiveWithoutNumericCoercion() {
        Object[][] values = { { Byte.MIN_VALUE, (byte) 0, Byte.MAX_VALUE },
                { Short.MIN_VALUE, (short) 0, Short.MAX_VALUE }, { Integer.MIN_VALUE, 0, Integer.MAX_VALUE },
                { Long.MIN_VALUE, 0L, Long.MAX_VALUE }, { -0.0f, Float.NaN, Float.POSITIVE_INFINITY },
                { -0.0d, Double.NaN, Double.NEGATIVE_INFINITY }, { Character.MIN_VALUE, 'x', Character.MAX_VALUE },
                { false, true } };
        Type[] types = { Type.BYTE_TYPE, Type.SHORT_TYPE, Type.INT_TYPE, Type.LONG_TYPE, Type.FLOAT_TYPE,
                Type.DOUBLE_TYPE, Type.CHAR_TYPE, Type.BOOLEAN_TYPE };
        for (int i = 0; i < values.length; i++) {
            for (Object value : values[i]) assertSame(types[i], new Const(value, null).getType());
        }
    }

    @Test
    void nullIsAnObjectAndTextIsAString() {
        assertEquals(Type.getObjectType("java/lang/Object"), new Const(null, null).getType());
        for (String value : new String[] { "", "text", "[I" }) {
            assertEquals(Type.getObjectType("java/lang/String"), new Const(value, null).getType());
        }
    }

    @Test
    void rejectsOtherNumbersTypesClassesArraysAndStringLikeObjects() {
        for (Object value : new Object[] { BigInteger.ONE, Type.INT_TYPE, Void.TYPE, new int[] { 1, 2 },
                new char[] { 'x' }, new Object[] { "text" }, new StringBuilder("text") }) {
            IllegalArgumentException error = assertThrows(
                    IllegalArgumentException.class,
                    () -> new Const(value, null).getType());
            assertEquals("Unknown const " + value, error.getMessage());
        }
    }
}
