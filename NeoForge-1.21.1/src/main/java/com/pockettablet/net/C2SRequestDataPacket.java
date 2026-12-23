package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;


/** Sent by the phone App when it opens, to pull the current settings snapshot. */
public class C2SRequestDataPacket implements CustomPacketPayload {
    public static final Type<C2SRequestDataPacket> TYPE = TabletNetwork.type("request_data");
    @Override public Type<C2SRequestDataPacket> type() { return TYPE; }

    public C2SRequestDataPacket() {}

    public C2SRequestDataPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        TabletActions.sendAppData(player);
    }
}
