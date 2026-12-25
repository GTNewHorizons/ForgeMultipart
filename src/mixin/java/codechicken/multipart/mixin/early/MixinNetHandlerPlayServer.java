package codechicken.multipart.mixin.early;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import codechicken.multipart.handler.MultipartChunkResendHandler;

@Mixin(NetHandlerPlayServer.class)
public class MixinNetHandlerPlayServer {

    @Shadow
    public EntityPlayerMP playerEntity;

    @Inject(method = "sendPacket", at = @At("TAIL"))
    private void forgemultipart$resyncOnFullChunkResend(Packet packet, CallbackInfo ci) {
        if (packet instanceof S21PacketChunkData) {
            AccessorS21PacketChunkData chunkData = (AccessorS21PacketChunkData) packet;
            if (chunkData.forgemultipart$isFullChunk() && chunkData.forgemultipart$getPrimaryBitMask() != 0) {
                MultipartChunkResendHandler.onFullChunkSent(
                        this.playerEntity,
                        chunkData.forgemultipart$getChunkX(),
                        chunkData.forgemultipart$getChunkZ());
            }
        } else if (packet instanceof S26PacketMapChunkBulk) {
            AccessorS26PacketMapChunkBulk bulk = (AccessorS26PacketMapChunkBulk) packet;
            int[] chunkXs = bulk.forgemultipart$getChunkXPositions();
            int[] chunkZs = bulk.forgemultipart$getChunkZPositions();
            for (int i = 0; i < chunkXs.length; i++) {
                MultipartChunkResendHandler.onFullChunkSent(this.playerEntity, chunkXs[i], chunkZs[i]);
            }
        }
    }
}
