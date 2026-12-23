package com.pockettablet.net;

import com.pockettablet.TabletActions;
import com.pockettablet.data.TabletData.Terrain;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record C2SWorldAction(int action, Terrain terrain, int slot, int minutes) {
    public C2SWorldAction(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readEnum(Terrain.class), buf.readVarInt(), buf.readVarInt());
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action); buf.writeEnum(terrain); buf.writeVarInt(slot); buf.writeVarInt(minutes);
    }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        var context = ctx.get();
        var p = context.getSender();
        if (p != null && action >= 0 && action <= 6 && slot >= 0 &&
                (minutes == 0 || action == 3 && minutes > 0 && minutes <= com.pockettablet.data.TabletData.MAX_MINUTES)) {
            context.enqueueWork(() -> TabletActions.worldAction(p, action, terrain, slot, minutes));
        }
        context.setPacketHandled(true);
    }
}
