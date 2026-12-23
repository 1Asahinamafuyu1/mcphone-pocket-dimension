package com.pockettablet.net;

import com.pockettablet.TabletActions;
import com.pockettablet.data.TabletData.Terrain;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SWorldAction(int action, Terrain terrain, int slot, int minutes) implements CustomPacketPayload {
    public static final Type<C2SWorldAction> TYPE = TabletNetwork.type("world_action");
    @Override public Type<C2SWorldAction> type() { return TYPE; }

    public C2SWorldAction(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readEnum(Terrain.class), buf.readVarInt(), buf.readVarInt());
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action); buf.writeEnum(terrain); buf.writeVarInt(slot); buf.writeVarInt(minutes);
    }
    public void handle(IPayloadContext ctx) {
        if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p && action >= 0 && action <= 6 && slot >= 0 &&
                (minutes == 0 || action == 3 && minutes > 0 && minutes <= com.pockettablet.data.TabletData.MAX_MINUTES)) {
            TabletActions.worldAction(p, action, terrain, slot, minutes);
        }
    }
}
