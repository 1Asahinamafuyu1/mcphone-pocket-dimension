package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;


public class C2SVisitPacket implements CustomPacketPayload {
    public static final Type<C2SVisitPacket> TYPE = TabletNetwork.type("visit");
    @Override public Type<C2SVisitPacket> type() { return TYPE; }

    private final String ownerName;

    public C2SVisitPacket(String ownerName) {
        this.ownerName = ownerName;
    }

    public C2SVisitPacket(FriendlyByteBuf buf) {
        this.ownerName = buf.readUtf(32);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(ownerName, 32);
    }

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        TabletActions.visit(player, ownerName);
    }
}
