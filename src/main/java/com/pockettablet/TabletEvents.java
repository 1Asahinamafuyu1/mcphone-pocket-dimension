package com.pockettablet;

import com.pockettablet.data.TabletData;
import com.pockettablet.world.PinnedLevelData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class TabletEvents {
    private int tickCounter;

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        PinnedLevelData.attachAll(server);
        for (ServerLevel level : server.getAllLevels()) {
            if (!PinnedLevelData.isPocket(level)) continue;
            TabletData data = TabletActions.ownerOf(level, server);
            if (data != null) {
                PinnedLevelData.applySettings(level, data);
            }
        }
    }

    @SubscribeEvent
    public void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TabletActions.evictUnauthorized(player);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;
        if (++tickCounter % 40 != 0) return;
        TabletActions.evictUnauthorized(player);
    }
}
