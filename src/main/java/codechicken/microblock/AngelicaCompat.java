package codechicken.microblock;

import net.coderbot.iris.Iris;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.Tessellator;

import com.gtnewhorizon.gtnhlib.client.renderer.CapturingTessellator;

public class AngelicaCompat {

    public void setShaderMaterialOverride(Block block, int meta) {
        try {
            if (Tessellator.instance instanceof CapturingTessellator) {
                Iris.setShaderMaterialOverride(block, meta);
            }
        } catch (ClassCastException ignored) {}
    }

    public void resetShaderMaterialOverride() {
        try {
            if (Tessellator.instance instanceof CapturingTessellator) {
                Iris.resetShaderMaterialOverride();
            }
        } catch (ClassCastException ignored) {}
    }
}
