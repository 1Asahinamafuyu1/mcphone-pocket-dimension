package com.pockettablet.world;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Every player gets their own dimension slot, so time and weather stay private.
 * SLOTS is the number of legacy datapack slots per terrain, not an allocation limit.
 */
public final class TabletDimensions {
    public static final int SLOTS = 8;

    private TabletDimensions() {}

    public static ResourceKey<Level> of(TabletData.Terrain terrain, int slot) {
        ResourceLocation id = location(terrain,slot);
        return ResourceKey.create(Registries.DIMENSION,id);
    }

    static ResourceLocation location(TabletData.Terrain terrain, int slot) {
        if (slot < 0) throw new IllegalArgumentException("Unassigned pocket slot: " + slot);
        String prefix = switch (terrain) {
            case VOID -> "void_";
            case SKY_ISLAND -> "sky_";
            case FLAT -> "flat_";
            case RESOURCE -> "resource_";
        };
        return ResourceLocation.fromNamespaceAndPath(PocketTabletMod.MODID, prefix + slot);
    }
}
