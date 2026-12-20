package com.panda.createnavigated.compat.jei;

import com.panda.createnavigated.menu.NavControllerMenu.GhostLinkSlot;
import com.panda.createnavigated.menu.NavControllerScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class NavControllerGhostHandler implements IGhostIngredientHandler<NavControllerScreen> {

    @Override
    public @NotNull <I> List<Target<I>> getTargetsTyped(
            @NotNull NavControllerScreen screen,
            @NotNull ITypedIngredient<I> ingredient,
            boolean doStart
    ) {
        List<Target<I>> targets = new ArrayList<>();
        if (!(ingredient.getIngredient() instanceof ItemStack stack)) {
            return targets;
        }

        for (GhostLinkSlot slot : screen.getMenu().getGhostSlots()) {
            if (!slot.isActive()) continue;
            Rect2i area = new Rect2i(
                    screen.getGuiLeft() + slot.x,
                    screen.getGuiTop() + slot.y,
                    16,
                    16
            );
            targets.add(new Target<>() {
                @Override
                public @NotNull Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(@NotNull I ignored) {
                    screen.acceptGhostIngredient(slot, stack);
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {}
}
