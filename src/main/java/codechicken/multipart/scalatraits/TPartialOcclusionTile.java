package codechicken.multipart.scalatraits;

import java.util.ArrayList;
import java.util.List;

import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.PartialOcclusionTest;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

/** Implementation for the partial occlusion test. */
public class TPartialOcclusionTile extends TileMultipart {

    @Override
    public boolean occlusionTest(List<TMultiPart> parts, TMultiPart newPart) {
        if (newPart instanceof JPartialOcclusion) {
            List<TMultiPart> all = new ArrayList<>(parts);
            all.add(newPart);
            if (!partialOcclusionTest(all)) return false;
        }
        return super.occlusionTest(parts, newPart);
    }

    /**
     * Whether every {@link JPartialOcclusion} part keeps some volume of its own, unless it allows complete occlusion.
     */
    public boolean partialOcclusionTest(List<TMultiPart> parts) {
        PartialOcclusionTest test = new PartialOcclusionTest(parts.size());
        for (int index = 0; index < parts.size(); index++) {
            TMultiPart part = parts.get(index);
            if (part instanceof JPartialOcclusion) {
                test.fill(index, (JPartialOcclusion) part);
            }
        }
        return test.apply();
    }
}
