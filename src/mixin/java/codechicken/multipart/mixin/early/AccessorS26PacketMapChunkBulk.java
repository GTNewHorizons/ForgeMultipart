package codechicken.multipart.mixin.early;

import net.minecraft.network.play.server.S26PacketMapChunkBulk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(S26PacketMapChunkBulk.class)
public interface AccessorS26PacketMapChunkBulk {

    @Accessor("field_149266_a")
    int[] forgemultipart$getChunkXPositions();

    @Accessor("field_149264_b")
    int[] forgemultipart$getChunkZPositions();
}
