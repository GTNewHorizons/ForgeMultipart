package codechicken.multipart.mixin;

import javax.annotation.Nonnull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

public enum Mixins implements IMixins {

    RENDER_GLOBAL_MIXIN(new MixinBuilder("Redirects part block break renders to ISBRHModel")
            .addClientMixins("MixinRenderGlobal").addRequiredMod(TargetedMod.GTNHLIB).setPhase(Phase.EARLY)),
    FULL_CHUNK_RESEND_RESYNC(
            new MixinBuilder("Resyncs client multiparts when a watched chunk is replaced by a full chunk packet")
                    .addCommonMixins(
                            "AccessorS21PacketChunkData",
                            "AccessorS26PacketMapChunkBulk",
                            "MixinNetHandlerPlayServer")
                    .setPhase(Phase.EARLY));

    private final MixinBuilder builder;

    Mixins(MixinBuilder builder) {
        this.builder = builder;
    }

    @Nonnull
    @Override
    public MixinBuilder getBuilder() {
        return this.builder;
    }
}
