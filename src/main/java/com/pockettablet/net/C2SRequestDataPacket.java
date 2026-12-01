package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sent by the phone App when it opens, to pull the current settings snapshot. */
public class C2SRequestDataPacket {
    public C2SRequestDataPacket() {}

    public C2SRequestDataPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            TabletActions.sendAppData(player);
        });
        context.setPacketHandled(true);
    }
}
