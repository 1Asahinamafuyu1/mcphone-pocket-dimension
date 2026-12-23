package com.pockettablet.net;

import com.pockettablet.PocketTabletMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class TabletNetwork {
    private static final String VERSION = "4";
    private static int messageId = 0;

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PocketTabletMod.MODID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private TabletNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(C2SWorldAction.class,messageId++,NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SWorldAction::encode).decoder(C2SWorldAction::new).consumerMainThread(C2SWorldAction::handle).add();
        CHANNEL.messageBuilder(S2CWorldList.class,messageId++,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CWorldList::encode).decoder(S2CWorldList::new).consumerMainThread(S2CWorldList::handle).add();
        CHANNEL.messageBuilder(C2SSubmitSettingsPacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSubmitSettingsPacket::encode)
                .decoder(C2SSubmitSettingsPacket::new)
                .consumerMainThread(C2SSubmitSettingsPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SMemberActionPacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SMemberActionPacket::encode)
                .decoder(C2SMemberActionPacket::new)
                .consumerMainThread(C2SMemberActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SAddByNamePacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SAddByNamePacket::encode)
                .decoder(C2SAddByNamePacket::new)
                .consumerMainThread(C2SAddByNamePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SArchivePacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SArchivePacket::encode).decoder(C2SArchivePacket::new)
                .consumerMainThread(C2SArchivePacket::handle).add();

        CHANNEL.messageBuilder(C2SVisitPacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SVisitPacket::encode)
                .decoder(C2SVisitPacket::new)
                .consumerMainThread(C2SVisitPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SRequestDataPacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestDataPacket::encode)
                .decoder(C2SRequestDataPacket::new)
                .consumerMainThread(C2SRequestDataPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SEnterPacket.class, messageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SEnterPacket::encode)
                .decoder(C2SEnterPacket::new)
                .consumerMainThread(C2SEnterPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CAppDataPacket.class, messageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CAppDataPacket::encode)
                .decoder(S2CAppDataPacket::new)
                .consumerMainThread(S2CAppDataPacket::handle)
                .add();
    }

    public static void toClient(Object message, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void toClientAll(Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }

    public static void toServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
