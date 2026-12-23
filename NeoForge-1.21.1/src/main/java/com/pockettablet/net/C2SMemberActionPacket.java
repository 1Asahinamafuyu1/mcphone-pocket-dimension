package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public class C2SMemberActionPacket implements CustomPacketPayload {
    public static final Type<C2SMemberActionPacket> TYPE = TabletNetwork.type("member_action");
    @Override public Type<C2SMemberActionPacket> type() { return TYPE; }

    private final UUID target;
    private final int action;

    public C2SMemberActionPacket(UUID target, int action) {
        this.target = target;
        this.action = action;
    }

    public C2SMemberActionPacket(FriendlyByteBuf buf) {
        this.target = buf.readUUID();
        this.action = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(target);
        buf.writeVarInt(action);
    }

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        TabletActions.memberAction(player, target, action);
    }
}
