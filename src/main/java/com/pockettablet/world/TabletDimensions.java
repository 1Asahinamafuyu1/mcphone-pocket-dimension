package com.pockettablet.world;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Every player gets their own dimension slot, so time and weather stay private.
 * Three terrains x SLOTS pre-registered dimensions; slots are plenty for a private server.
 */
public final class TabletDimensions {
    public static final int SLOTS = 8;

    private TabletDimensions() {}

    public static ResourceKey<Level> of(TabletData.Terrain terrain, int slot) {
        int index = Math.floorMod(slot, SLOTS);
        String prefix = switch (terrain) {
            case VOID -> "void_";
            case SKY_ISLAND -> "sky_";
            case FLAT -> "flat_";
        };
        return ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(PocketTabletMod.MODID, prefix + index));
    }
}
