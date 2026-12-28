package com.neighborsbear.caughtoncamera;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

/**
 * 셔터가 눌린 화면에 무엇이 보였는지. 확대 정도와 화면 비율은 클라이언트만 알기 때문에 거기서 가려낸다.
 *
 * @param entities 보인 생물의 번호. 크게 나온 것부터
 * @param points   화면을 고르게 나눈 점마다 보인 블록 자리
 * @param blocks   알아볼 만하게 찍힌 블록의 자리. 종류마다 하나
 */
public record SightingPayload(UUID photo, List<Integer> entities, List<BlockPos> points, List<BlockPos> blocks) implements CustomPacketPayload {
    public static final int MAX_ENTITIES = 128, MAX_POINTS = 128, MAX_BLOCKS = 128;

    public static final Type<SightingPayload> TYPE = new Type<>(CaughtOnCamera.id("sighting"));
    public static final StreamCodec<ByteBuf, SightingPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SightingPayload::photo,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_ENTITIES)), SightingPayload::entities,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_POINTS)), SightingPayload::points,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BLOCKS)), SightingPayload::blocks,
            SightingPayload::new);

    @Override
    public Type<SightingPayload> type() {
        return TYPE;
    }
}
