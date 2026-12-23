package com.pockettablet.client;

import com.pockettablet.PocketTabletMod;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;

/** Only Xaero's transient selector is filtered. Never remove registered worlds or map data. */
@Mod.EventBusSubscriber(modid = PocketTabletMod.MODID, value = Dist.CLIENT)
public final class XaeroDimensionMenu {
    private static boolean incompatible;

    private XaeroDimensionMenu() {}

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientTabletState.setAppData(null);
    }

    public static Object filter(Object options) {
        return filter(options, () -> Level.OVERWORLD);
    }

    static Object filter(Object options, java.util.function.Supplier<ResourceKey<?>> fallback) {
        if (options == null || incompatible) return options;
        try {
            Class<?> type = options.getClass();
            ResourceKey<?>[] keys = (ResourceKey<?>[]) type.getField("values").get(options);
            int selected = type.getField("selected").getInt(options);
            ResourceKey<?>[] kept = new ResourceKey<?>[keys.length];
            // Xaero treats -1 as no selection; cycling starts at the first visible entry.
            int count = 0, index = -1;
            for (int i = 0; i < keys.length; i++) {
                ResourceKey<?> key = keys[i];
                if (PocketTabletMod.MODID.equals(key.location().getNamespace())) continue;
                if (i == selected) index = count;
                kept[count++] = key;
            }
            if (count != keys.length || count == 0) {
                // MapWorld.toggleDimension indexes values[0] even when selected == -1.
                ResourceKey<?>[] visible = count == 0 ? new ResourceKey<?>[]{fallback.get()} : Arrays.copyOf(kept, count);
                return type.getConstructor(int.class, ResourceKey[].class).newInstance(index, visible);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            incompatible = true;
            PocketTabletMod.LOGGER.warn("Xaero dimension menu changed; leaving its options untouched", e);
        }
        return options;
    }
}
