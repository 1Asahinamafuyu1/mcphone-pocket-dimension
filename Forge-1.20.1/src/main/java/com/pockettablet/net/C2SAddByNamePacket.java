package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class C2SAddByNamePacket {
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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            TabletActions.memberActionByName(player, name, action);
        });
        context.setPacketHandled(true);
    }
}
