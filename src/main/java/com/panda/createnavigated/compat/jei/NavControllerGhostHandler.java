package com.panda.createnavigated.compat.jei;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.menu.NavControllerScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@JeiPlugin
public class NavControllerGhostHandler implements IModPlugin {

    @Override
    public @NotNull ResourceLocation getPluginUid() {
        return CreateNavigated.asResource("jei_plugin");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(NavControllerScreen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(@NotNull NavControllerScreen gui,
                                                                @NotNull ITypedIngredient<I> ingredient,
                                                                boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                if (ingredient.getType() != VanillaTypes.ITEM_STACK) {
                    return targets;
                }
                for (NavControllerScreen.GhostSlotTarget slot : gui.getGhostSlots()) {
                    Rect2i area = new Rect2i(slot.x(), slot.y(), slot.width(), slot.height());
                    targets.add(new Target<>() {
                        @Override
                        public @NotNull Rect2i getArea() {
                            return area;
                        }

                        @Override
                        public void accept(@NotNull I dropped) {
                            if (dropped instanceof ItemStack stack) {
                                gui.acceptGhostItem(slot.ghostIndex(), stack);
                            }
                        }
                    });
                }
                return targets;
            }

            @Override
            public void onComplete() {}

        });
    }
}
