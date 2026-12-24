package codechicken.multipart.test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;

/** Swaps entries of the active material map until {@link #restore()}. */
final class MaterialMapOverride {

    private final Object[] entries;
    private final Object[] original;

    MaterialMapOverride() {
        try {
            Field idMap = MicroMaterialRegistry.class.getDeclaredField("idMap");
            idMap.setAccessible(true);
            entries = (Object[]) idMap.get(null);
            original = entries.clone();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    void set(int id, IMicroMaterial material) {
        set(id, MicroMaterialRegistry.materialName(id), material);
    }

    void set(int id, String name, IMicroMaterial material) {
        try {
            Constructor<?> entry = entries.getClass().getComponentType()
                    .getDeclaredConstructor(String.class, IMicroMaterial.class);
            entry.setAccessible(true);
            entries[id] = entry.newInstance(name, material);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    void restore() {
        System.arraycopy(original, 0, entries, 0, entries.length);
    }
}
