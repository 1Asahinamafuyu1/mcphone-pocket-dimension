package com.pockettablet.net;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData.Terrain;
import com.pockettablet.world.TabletDimensions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = PocketTabletMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public record S2CAddSpace(Terrain terrain, int slot) {
    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> TabletNetwork.CHANNEL.messageBuilder(S2CAddSpace.class,120,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CAddSpace::encode).decoder(S2CAddSpace::new).consumerMainThread(S2CAddSpace::receive).add());
    }
    private S2CAddSpace(FriendlyByteBuf buf) { this(buf.readEnum(Terrain.class),buf.readVarInt()); }
    private void encode(FriendlyByteBuf buf) { buf.writeEnum(terrain); buf.writeVarInt(slot); }
    private void receive(Supplier<NetworkEvent.Context> context) {
        if (slot >= TabletDimensions.SLOTS) Client.add(terrain,slot);
        context.get().setPacketHandled(true);
    }
    private static final class Client {
        static void add(Terrain terrain, int slot) {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection != null) connection.levels().add(TabletDimensions.of(terrain,slot));
        }
    }
}
