package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SArchivePacket(int action) implements CustomPacketPayload {
    public static final Type<C2SArchivePacket> TYPE = TabletNetwork.type("archive");
    @Override public Type<C2SArchivePacket> type() { return TYPE; }

    public C2SArchivePacket(FriendlyByteBuf buf) { this(buf.readVarInt()); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(action); }
    public void handle(IPayloadContext ctx) {
        if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sender) TabletActions.manage(sender, action);
    }
}
