package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class C2SVisitPacket {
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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            TabletActions.visit(player, ownerName);
        });
        context.setPacketHandled(true);
    }
}
