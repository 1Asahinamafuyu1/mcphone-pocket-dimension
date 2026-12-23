package com.pockettablet.net;

import com.pockettablet.client.WorldList;
import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.List;
import java.util.UUID;

public record S2CWorldList(List<Entry> active, List<Entry> history) implements CustomPacketPayload {
    public static final Type<S2CWorldList> TYPE = TabletNetwork.type("world_list");
    @Override public Type<S2CWorldList> type() { return TYPE; }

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
    public void handle(IPayloadContext ctx) {
        WorldList.set(this);
    }
}
