package com.pockettablet.client.app;

import com.november.mcphone.api.cost.IAppPriceProvider;
import com.november.mcphone.api.cost.ICost;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.Map;

/**
 * Prices the Personal Dimension App in the phone store.
 *
 * <p>One iron ingot: reachable on day one, but still a deliberate purchase.
 * Swap the line below for {@link ICost#FREE} to hand it out for nothing.
 */
public final class DimensionPriceProvider implements IAppPriceProvider {

    private static final ResourceLocation APP_ID = ResourceLocation.fromNamespaceAndPath("pockettablet", "dimension");

    public DimensionPriceProvider() {}

    @Override
    public Map<ResourceLocation, ICost> prices() {
        return Map.of(APP_ID, ICost.of(Items.IRON_INGOT, 1));
    }
}
