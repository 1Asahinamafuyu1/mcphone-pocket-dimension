package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class C2SMemberActionPacket {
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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            TabletActions.memberAction(player, target, action);
        });
        context.setPacketHandled(true);
    }
}
