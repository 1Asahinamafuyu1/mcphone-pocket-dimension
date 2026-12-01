package com.pockettablet.net;

import com.pockettablet.client.ClientTabletState;
import com.pockettablet.data.TabletData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class S2CAppDataPacket {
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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientTabletState.setAppData(data)));
        context.setPacketHandled(true);
    }
}
