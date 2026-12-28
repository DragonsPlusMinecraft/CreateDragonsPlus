/*
 * Copyright (C) 2025  DragonsPlus
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package plus.dragons.createdragonsplus.integration.quark;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;

@Mod.EventBusSubscriber(modid = CDPCommon.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class QuarkExtension {
    private static final String MOD_ID = "quark";
    private static final List<String> CORUNDUM_COLORS = List.of("red", "orange", "yellow", "green", "blue", "indigo", "violet", "white", "black");

    @SubscribeEvent
    public static void construct(FMLConstructModEvent event) {
        if (ModList.get().isLoaded(MOD_ID))
            CDPIntegrationContributions.registerWaxingCompat(QuarkExtension::gatherWaxingRecipes);
    }

    private static void gatherWaxingRecipes(UpdateRecipesEvent event, BiConsumer<Block, Block> output) {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var honeycomb = new ItemStack(Items.HONEYCOMB);
        for (var color : CORUNDUM_COLORS) {
            // The recipe is conditional on Quark's Corundum module and can be removed by a data pack.
            var id = new ResourceLocation(MOD_ID, "world/crafting/waxed_" + color + "_corundum");
            if (!(event.getRecipe(id).orElse(null) instanceof ShapelessRecipe recipe) || recipe.isSpecial())
                continue;
            var source = BuiltInRegistries.BLOCK.get(new ResourceLocation(MOD_ID, color + "_corundum"));
            var target = BuiltInRegistries.BLOCK.get(new ResourceLocation(MOD_ID, "waxed_" + color + "_corundum"));
            var input = new ItemStack(source);
            var ingredients = recipe.getIngredients();
            if (input.isEmpty() || ingredients.size() != 2 || !ItemStack.matches(recipe.getResultItem(registries), new ItemStack(target)))
                continue;
            var first = ingredients.get(0);
            var last = ingredients.get(1);
            if (first.test(input) && last.test(honeycomb) || first.test(honeycomb) && last.test(input))
                output.accept(source, target);
        }
    }
}
