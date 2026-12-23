package com.pockettablet.client.mixin;

import com.pockettablet.client.XaeroDimensionMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both the dimension dropdown and the cycle button use this factory in World Map 1.47.0. */
@Pseudo
@Mixin(targets = "xaero.map.gui.GuiMapSwitching", remap = false)
abstract class XaeroMapSwitchingMixin {
    @Inject(method = "getSortedDimensionOptions(Lxaero/map/world/MapDimension;)Lxaero/map/gui/GuiDimensionOptions;",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void pockettablet$filterOptions(CallbackInfoReturnable<Object> result) {
        Object original = result.getReturnValue();
        Object filtered = XaeroDimensionMenu.filter(original);
        if (filtered != original) result.setReturnValue(filtered);
    }
}
