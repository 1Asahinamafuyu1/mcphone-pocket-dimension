package com.pockettablet.net;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData.Terrain;
import com.pockettablet.world.TabletDimensions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CAddSpace(Terrain terrain, int slot) implements CustomPacketPayload {
    public static final Type<S2CAddSpace> TYPE = TabletNetwork.type("add_space");
    @Override public Type<S2CAddSpace> type() { return TYPE; }

    public S2CAddSpace(FriendlyByteBuf buf) { this(buf.readEnum(Terrain.class),buf.readVarInt()); }
    public void encode(FriendlyByteBuf buf) { buf.writeEnum(terrain); buf.writeVarInt(slot); }
    public void handle(IPayloadContext ctx) {
        if (slot >= TabletDimensions.SLOTS) Client.add(terrain,slot);
    }
    private static final class Client {
        static void add(Terrain terrain, int slot) {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection != null) connection.levels().add(TabletDimensions.of(terrain,slot));
        }
    }
}
