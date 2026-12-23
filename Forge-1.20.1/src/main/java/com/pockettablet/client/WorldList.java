package com.pockettablet.client;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.net.S2CWorldList;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;

@Mod.EventBusSubscriber(modid=PocketTabletMod.MODID, value=Dist.CLIENT)
public final class WorldList {
    private static S2CWorldList snapshot = new S2CWorldList(List.of(),List.of());
    private WorldList() {}
    public static S2CWorldList get() { return snapshot; }
    public static void set(S2CWorldList value) { snapshot=value; }
    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        snapshot=new S2CWorldList(List.of(),List.of());
    }
}
