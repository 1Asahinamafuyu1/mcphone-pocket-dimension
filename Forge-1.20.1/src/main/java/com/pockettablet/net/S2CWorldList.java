package com.pockettablet.net;

import com.pockettablet.client.WorldList;
import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public record S2CWorldList(List<Entry> active, List<Entry> history) {
    public record Entry(TabletData.Terrain terrain, int slot, TabletData.Template template,
                        boolean purge, boolean started, int minutes) {
        Entry(TabletData d) { this(d.terrain,d.slot,d.template,d.purge,d.purgeStarted,d.resetMinutes); }
        Entry(FriendlyByteBuf b) {
            this(b.readEnum(TabletData.Terrain.class),b.readVarInt(),b.readEnum(TabletData.Template.class),
                    b.readBoolean(),b.readBoolean(),b.readVarInt());
        }
        void write(FriendlyByteBuf b) {
            b.writeEnum(terrain); b.writeVarInt(slot); b.writeEnum(template);
            b.writeBoolean(purge); b.writeBoolean(started); b.writeVarInt(minutes);
        }
    }
    public S2CWorldList(TabletSavedData saved, UUID player) {
        this(saved.active(player).stream().map(Entry::new).toList(),saved.history(player).stream().map(Entry::new).toList());
    }
    public S2CWorldList(FriendlyByteBuf buf) {
        this(List.copyOf(buf.readList(Entry::new)),List.copyOf(buf.readList(Entry::new)));
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeCollection(active,(b,e)->e.write(b)); buf.writeCollection(history,(b,e)->e.write(b));
    }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        var context = ctx.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WorldList.set(this)));
        context.setPacketHandled(true);
    }
}
