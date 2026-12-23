package com.pockettablet.net;

import com.pockettablet.TabletActions;
import com.pockettablet.data.TabletData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;


public class C2SSubmitSettingsPacket implements CustomPacketPayload {
    public static final Type<C2SSubmitSettingsPacket> TYPE = TabletNetwork.type("submit_settings");
    @Override public Type<C2SSubmitSettingsPacket> type() { return TYPE; }

    public static final int CREATE = 0;
    public static final int UPDATE = 1;
    public static final int DELETE = 2;

    private final int action;
    private final TabletData.Terrain terrain;
    private final TabletData.TimeMode time;
    private final TabletData.WeatherMode weather;
    private final TabletData.Access access;
    private final TabletData.SkySize skySize;
    private final TabletData.Template template;

    public C2SSubmitSettingsPacket(int action, TabletData.Terrain terrain, TabletData.TimeMode time,
                                   TabletData.WeatherMode weather, TabletData.Access access, TabletData.SkySize skySize, TabletData.Template template) {
        this.action = action;
        this.terrain = terrain;
        this.time = time;
        this.weather = weather;
        this.access = access;
        this.skySize = skySize;
        this.template = template;
    }

    public C2SSubmitSettingsPacket(FriendlyByteBuf buf) {
        this.action = buf.readVarInt();
        this.terrain = buf.readEnum(TabletData.Terrain.class);
        this.time = buf.readEnum(TabletData.TimeMode.class);
        this.weather = buf.readEnum(TabletData.WeatherMode.class);
        this.access = buf.readEnum(TabletData.Access.class);
        this.skySize = buf.readEnum(TabletData.SkySize.class);
        this.template = buf.readEnum(TabletData.Template.class);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeEnum(terrain);
        buf.writeEnum(time);
        buf.writeEnum(weather);
        buf.writeEnum(access);
        buf.writeEnum(skySize);
        buf.writeEnum(template);
    }

    public void handle(IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        switch (action) {
            case CREATE -> TabletActions.create(player, terrain, time, weather, access, skySize, template);
            case UPDATE -> TabletActions.update(player, terrain, time, weather, access, skySize);
            case DELETE -> TabletActions.delete(player);
            default -> {
            }
        }
    }
}
