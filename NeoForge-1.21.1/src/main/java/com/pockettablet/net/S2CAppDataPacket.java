package com.pockettablet.net;

import com.pockettablet.client.ClientTabletState;
import com.pockettablet.data.TabletData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;


public class S2CAppDataPacket implements CustomPacketPayload {
    public static final Type<S2CAppDataPacket> TYPE = TabletNetwork.type("app_data");
    @Override public Type<S2CAppDataPacket> type() { return TYPE; }

    private final TabletData data;

    public S2CAppDataPacket(TabletData data) {
        this.data = data;
    }

    public S2CAppDataPacket(FriendlyByteBuf buf) {
        this.data = buf.readBoolean() ? TabletData.read(buf) : null;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(data != null);
        if (data != null) {
            data.write(buf);
        }
    }

    public void handle(IPayloadContext ctx) {
        ClientTabletState.setAppData(data);
    }
}
