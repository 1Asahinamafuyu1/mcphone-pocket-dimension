package com.pockettablet;

import com.mojang.logging.LogUtils;
import com.pockettablet.net.TabletNetwork;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Personal dimension backend plus the MCphone App that drives it.
 *
 * <p>Everything player-facing lives in the phone App now; the server side keeps
 * the per-player settings, the dimension slots and the packets the App talks to.
 */
@Mod(PocketTabletMod.MODID)
public class PocketTabletMod {
    public static final String MODID = "pockettablet";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PocketTabletMod(net.neoforged.bus.api.IEventBus bus) {
        TabletNetwork.register(bus);
        NeoForge.EVENT_BUS.register(new TabletEvents());
    }
}
