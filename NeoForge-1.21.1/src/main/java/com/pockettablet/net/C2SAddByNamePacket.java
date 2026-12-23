package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;


public class C2SAddByNamePacket implements CustomPacketPayload {
    public static final Type<C2SAddByNamePacket> TYPE = TabletNetwork.type("add_by_name");
    @Override public Type<C2SAddByNamePacket> type() { return TYPE; }

    private final String name;
    private final int action;

    public C2SAddByNamePacket(String name, int action) {
        this.name = name;
        this.action = action;
    }

    public C2SAddByNamePacket(FriendlyByteBuf buf) {
        this.name = buf.readUtf(32);
        this.action = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(name, 32);
        buf.writeVarInt(action);
    }

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        TabletActions.memberActionByName(player, name, action);
    }
}
