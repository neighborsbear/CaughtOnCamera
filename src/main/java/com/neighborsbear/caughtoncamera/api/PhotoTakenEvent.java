package com.neighborsbear.caughtoncamera.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** 기록이 담긴 새 사진이 플레이어에게 가기 직전에 서버에서 일어난다 (NeoForge.EVENT_BUS). */
public class PhotoTakenEvent extends PlayerEvent {
    private final ItemStack photo;
    private final PhotoRecord record;

    public PhotoTakenEvent(ServerPlayer player, ItemStack photo, PhotoRecord record) {
        super(player);
        this.photo = photo;
        this.record = record;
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
}
