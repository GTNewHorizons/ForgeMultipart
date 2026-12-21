package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class MultipartSaveLoadCharacterizationTest {

    @Test
    void keepsTheNbtContainerShapeAndReadBehavior() throws Exception {
        Class<?> type = load("codechicken.multipart.handler.MultipartSaveLoad$TileNBTContainer");
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isStatic(type.getModifiers()));
        assertFalse(Modifier.isFinal(type.getModifiers()));
        assertSame(load("codechicken.multipart.handler.MultipartSaveLoad"), type.getEnclosingClass());
        assertSame(TileEntity.class, type.getSuperclass());
        assertArrayEquals(new Class<?>[0], type.getInterfaces());
        assertEquals(
                new TreeSet<>(
                        Arrays.asList(
                                "readFromNBT(Lnet/minecraft/nbt/NBTTagCompound;)V",
                                "tag()Lnet/minecraft/nbt/NBTTagCompound;")),
                publicMethodSignatures(type));

        Field field = type.getDeclaredField("tag");
        assertSame(NBTTagCompound.class, field.getType());
        assertTrue(Modifier.isPrivate(field.getModifiers()));
        assertFalse(Modifier.isFinal(field.getModifiers()));

        TileEntity tile = (TileEntity) type.getDeclaredConstructor().newInstance();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("x", 12);
        tag.setInteger("y", 34);
        tag.setInteger("z", 56);
        type.getMethod("readFromNBT", NBTTagCompound.class).invoke(tile, tag);

        assertEquals(12, tile.xCoord);
        assertEquals(34, tile.yCoord);
        assertEquals(56, tile.zCoord);
        assertSame(tag, type.getMethod("tag").invoke(tile));
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name, false, MultipartSaveLoadCharacterizationTest.class.getClassLoader());
    }

    private static Set<String> publicMethodSignatures(Class<?> type) {
        Set<String> signatures = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                signatures.add(method.getName() + Type.getMethodDescriptor(method));
            }
        }
        return signatures;
    }
}
