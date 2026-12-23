package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;


/** Sent when the player taps "Enter" in the App. */
public class C2SEnterPacket implements CustomPacketPayload {
    public static final Type<C2SEnterPacket> TYPE = TabletNetwork.type("enter");
    @Override public Type<C2SEnterPacket> type() { return TYPE; }

    public C2SEnterPacket() {}

    public C2SEnterPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        TabletActions.enterOwn(player);
    }
}
