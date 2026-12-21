package codechicken.microblock;

public abstract class CommonMicroClass extends MicroblockClass {

    private static final CommonMicroClass[] classes = new CommonMicroClass[256];

    private int classId;

    public static CommonMicroClass[] classes() {
        return classes;
    }

    public static CommonMicroClass getMicroClass(int modelId) {
        return classes[modelId >> 8];
    }

    public static void registerMicroClass(CommonMicroClass microClass, int id) {
        if (classes[id] != null) {
            throw new IllegalArgumentException(
                    "Microblock class id " + id
                            + " is already taken by "
                            + classes[id].getName()
                            + " when adding "
                            + microClass.getName());
        }
        classes[id] = microClass;
    }

    public int getClassId() {
        return classId;
    }

    public abstract int itemSlot();

    public abstract PlacementProperties placementProperties();

    public void register(int id) {
        register();
        classId = id;
        registerMicroClass(this, id);
    }
}
