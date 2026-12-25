package codechicken.multipart.mixin.early;

import net.minecraft.network.play.server.S21PacketChunkData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(S21PacketChunkData.class)
public interface AccessorS21PacketChunkData {

    @Accessor("field_149284_a")
    int forgemultipart$getChunkX();

    @Accessor("field_149282_b")
    int forgemultipart$getChunkZ();

    @Accessor("field_149283_c")
    int forgemultipart$getPrimaryBitMask();

    @Accessor("field_149279_g")
    boolean forgemultipart$isFullChunk();
}
