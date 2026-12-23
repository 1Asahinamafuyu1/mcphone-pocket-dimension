package com.pockettablet.net;

import com.pockettablet.PocketTabletMod;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;

public final class TabletNetwork {
    private static final String VERSION = "4";
    private TabletNetwork() {}

    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PocketTabletMod.MODID, path));
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(TabletNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var r = event.registrar(VERSION).executesOn(HandlerThread.MAIN);
        r.playToServer(C2SWorldAction.TYPE, StreamCodec.ofMember(C2SWorldAction::encode, C2SWorldAction::new), C2SWorldAction::handle);
        r.playToServer(C2SSubmitSettingsPacket.TYPE, StreamCodec.ofMember(C2SSubmitSettingsPacket::encode, C2SSubmitSettingsPacket::new), C2SSubmitSettingsPacket::handle);
        r.playToServer(C2SMemberActionPacket.TYPE, StreamCodec.ofMember(C2SMemberActionPacket::encode, C2SMemberActionPacket::new), C2SMemberActionPacket::handle);
        r.playToServer(C2SAddByNamePacket.TYPE, StreamCodec.ofMember(C2SAddByNamePacket::encode, C2SAddByNamePacket::new), C2SAddByNamePacket::handle);
        r.playToServer(C2SArchivePacket.TYPE, StreamCodec.ofMember(C2SArchivePacket::encode, C2SArchivePacket::new), C2SArchivePacket::handle);
        r.playToServer(C2SVisitPacket.TYPE, StreamCodec.ofMember(C2SVisitPacket::encode, C2SVisitPacket::new), C2SVisitPacket::handle);
        r.playToServer(C2SRequestDataPacket.TYPE, StreamCodec.ofMember(C2SRequestDataPacket::encode, C2SRequestDataPacket::new), C2SRequestDataPacket::handle);
        r.playToServer(C2SEnterPacket.TYPE, StreamCodec.ofMember(C2SEnterPacket::encode, C2SEnterPacket::new), C2SEnterPacket::handle);
        r.playToClient(S2CAppDataPacket.TYPE, StreamCodec.ofMember(S2CAppDataPacket::encode, S2CAppDataPacket::new), S2CAppDataPacket::handle);
        r.playToClient(S2CWorldList.TYPE, StreamCodec.ofMember(S2CWorldList::encode, S2CWorldList::new), S2CWorldList::handle);
        r.playToClient(S2CAddSpace.TYPE, StreamCodec.ofMember(S2CAddSpace::encode, S2CAddSpace::new), S2CAddSpace::handle);
    }

    public static void toClient(CustomPacketPayload message, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, message);
    }
    public static void toClientAll(CustomPacketPayload message) {
        PacketDistributor.sendToAllPlayers(message);
    }
    public static void toServer(CustomPacketPayload message) {
        PacketDistributor.sendToServer(message);
    }
}
