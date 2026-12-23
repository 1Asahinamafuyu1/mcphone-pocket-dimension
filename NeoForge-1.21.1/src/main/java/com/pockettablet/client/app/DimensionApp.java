package com.pockettablet.client.app;

import com.november.mcphone.api.client.app.IPhoneApp;
import com.november.mcphone.api.client.ui.IPhonePage;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The "Personal Dimension" App on the MCphone home screen.
 *
 * <p>Everything the phone needs to know fits in these few methods; the dimension
 * logic itself lives on the server side and is reached through packets.
 *
 * <p>The page instance is kept between openings so scroll/tab state survives
 * closing the phone, matching how the built-in Apps behave.
 */
public final class DimensionApp implements IPhoneApp {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pockettablet", "dimension");
    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath("pockettablet", "textures/app/dimension.png");

    private DimensionPage page;

    public DimensionApp() {}

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("pockettablet.app.dimension");
    }

    @Override
    public ResourceLocation getIconTexture() {
        return ICON;
    }

    @Override
    public IPhonePage openPage() {
        if (page == null) {
            page = new DimensionPage();
        }
        return page;
    }

    @Override
    public void onPress() {
        // openPage() handles the press; kept empty as the interface requires it.
    }

    @Override
    public boolean opensInsidePhone() {
        return true;
    }

    /**
     * Sold in the phone store for one Dimension Tablet rather than preinstalled.
     *
     * <p>Matches how the built-in add-on Apps gate themselves: the tablet is the
     * thing you craft, and it is consumed when the App is bought.
     */
    @Override
    public boolean isPreinstalled() {
        return false;
    }

    @Override
    public String getVersion() {
        return net.neoforged.fml.ModList.get().getModContainerById("pockettablet")
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse("dev");
    }

    @Override
    public String getAuthor() {
        return "Little Code Sauce";
    }

    @Override
    public String getDescription() {
        String key = "pockettablet.app.dimension.desc";
        return I18n.exists(key) ? I18n.get(key) : "";
    }
}
