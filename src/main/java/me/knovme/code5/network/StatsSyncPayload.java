package me.knovme.code5.network;

import io.netty.buffer.ByteBuf;
import me.knovme.code5.Code5;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** S2C: актуальные стамина и мана владельца — клиент рисует их в HUD. */
public record StatsSyncPayload(float stamina, float mana) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StatsSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "stats_sync"));

    public static final StreamCodec<ByteBuf, StatsSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, StatsSyncPayload::stamina,
            ByteBufCodecs.FLOAT, StatsSyncPayload::mana,
            StatsSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
