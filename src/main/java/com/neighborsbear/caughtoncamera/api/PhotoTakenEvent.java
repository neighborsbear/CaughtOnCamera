package com.neighborsbear.caughtoncamera.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Set;

/** 기록이 담긴 새 사진이 플레이어에게 가기 직전에 서버에서 일어난다 (NeoForge.EVENT_BUS). */
public class PhotoTakenEvent extends PlayerEvent {
    private final ItemStack photo;
    private final PhotoRecord record;
    private final Set<Block> blocks;

    public PhotoTakenEvent(ServerPlayer player, ItemStack photo, PhotoRecord record, Set<Block> blocks) {
        super(player);
        this.photo = photo;
        this.record = record;
        this.blocks = Set.copyOf(blocks);
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    public ItemStack getPhoto() {
        return photo;
    }

    public PhotoRecord getRecord() {
        return record;
    }

    /** 찍힌 블록의 종류. 사진에는 남지 않는다. Field Guide가 있을 때만 작은 식물까지 들어 있다. */
    public Set<Block> getBlocks() {
        return blocks;
    }
}
