package com.thevoos.megatools.compat;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.client.SwapRulesScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Optional JEI integration: dragging or Shift-clicking items from JEI onto the Swap Rules filter slots. */
@JeiPlugin
public class MegaToolsJeiPlugin implements IModPlugin
{
    @Override
    public ResourceLocation getPluginUid()
    {
        return MegaTools.id("jei");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration)
    {
        registration.addGhostIngredientHandler(SwapRulesScreen.class, new FilterHandler());
    }

    private static class FilterHandler implements IGhostIngredientHandler<SwapRulesScreen>
    {
        @Override
        public <I> List<Target<I>> getTargetsTyped(SwapRulesScreen screen, ITypedIngredient<I> ingredient, boolean doStart)
        {
            Optional<ItemStack> stack = ingredient.getItemStack(); // fluids can't be filters
            if (stack.isEmpty())
                return List.of();

            List<Target<I>> targets = new ArrayList<>();
            List<Rect2i> areas = screen.getFilterAreas();
            for (int i = 0; i < areas.size(); i++)
            {
                final int index = i;
                final Rect2i area = areas.get(i);
                targets.add(new Target<>()
                {
                    @Override
                    public Rect2i getArea()
                    {
                        return area;
                    }

                    @Override
                    public void accept(I dropped)
                    {
                        screen.setFilter(index, stack.get());
                    }
                });
            }
            return targets;
        }

        /** Adds the Shift-clicked item as a filter of the selected tool. */
        @Override
        public <I> boolean quickMove(SwapRulesScreen screen, ITypedIngredient<I> ingredient)
        {
            Optional<ItemStack> stack = ingredient.getItemStack();
            if (stack.isEmpty() || screen.getFilterAreas().isEmpty())
                return false;
            screen.addFilter(stack.get());
            return true;
        }

        @Override
        public void onComplete()
        {
        }
    }
}
