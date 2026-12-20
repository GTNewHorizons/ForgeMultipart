package codechicken.multipart;

/**
 * Normal occlusion for parts that also extend {@link TMultiPart}.
 * <p>
 * A superclass method beats an interface default on the JVM, so implementors must override occlusionTest themselves
 * with {@code NormalOcclusionTest.apply(this, npart) && super.occlusionTest(npart)}, as {@link NormallyOccludedPart}
 * does. Declaring it default here would silently lose to TMultiPart's version.
 */
public interface TNormalOcclusion extends JNormalOcclusion {

    boolean occlusionTest(TMultiPart npart);
}
