package com.pockettablet.net;

import com.pockettablet.TabletActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record C2SArchivePacket(int action) {
    public C2SArchivePacket(FriendlyByteBuf buf) { this(buf.readVarInt()); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(action); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        var sender = ctx.get().getSender();
        if (sender != null) TabletActions.manage(sender, action);
        ctx.get().setPacketHandled(true);
    }
}
