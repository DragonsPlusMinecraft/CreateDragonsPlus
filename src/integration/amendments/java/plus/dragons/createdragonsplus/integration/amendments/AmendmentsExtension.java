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

package plus.dragons.createdragonsplus.integration.amendments;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import net.mehvahdjukaar.amendments.common.recipe.DyeBottleRecipe;
import net.mehvahdjukaar.amendments.configs.CommonConfigs;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.fluids.dye.DyeColors;
import plus.dragons.createdragonsplus.common.kinetics.fan.coloring.ColoringRecipeParams;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPFluids;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.data.recipe.CreateRecipeBuilders;

@Mod(CDPCommon.ID)
public class AmendmentsExtension {
    private static final ResourceLocation DYE_BOTTLE = ResourceLocation.fromNamespaceAndPath("amendments", "dye_bottle");

    public AmendmentsExtension() {
        if (ModList.get().isLoaded(DYE_BOTTLE.getNamespace()))
            NeoForge.EVENT_BUS.addListener(EventPriority.LOW, AmendmentsExtension::addDyeBottleRecipes);
    }

    private static void addDyeBottleRecipes(UpdateRecipesEvent event) {
        if (!CDPConfig.features().dyeFluids.get() || !CommonConfigs.LIQUID_CAULDRON.get() || !CommonConfigs.DYE_WATER.get())
            return;
        var bottle = BuiltInRegistries.ITEM.get(DYE_BOTTLE);
        if (bottle == Items.AIR || event.getRecipe(DYE_BOTTLE).filter(holder -> holder.value() instanceof DyeBottleRecipe).isEmpty())
            return;

        var glass = new ItemStack(Items.GLASS_BOTTLE);
        var existing = event.getRecipes(AllRecipeTypes.FILLING.getType()).stream()
                .map(RecipeHolder::value)
                .filter(FillingRecipe.class::isInstance)
                .map(FillingRecipe.class::cast)
                .filter(recipe -> !recipe.getIngredients().isEmpty() && recipe.getIngredients().getFirst().test(glass))
                .flatMap(recipe -> recipe.getFluidIngredients().stream())
                .map(ingredient -> ingredient.ingredient())
                .toList();
        int amount = ColoringRecipeParams.DYE_ITEM_FLUID_AMOUNT;
        for (var color : DyeColors.VANILLA_CREATIVE_MODE_TAB) {
            var name = color.getSerializedName();
            var entry = CDPFluids.DYES_BY_VARIANT.get(ResourceLocation.withDefaultNamespace(name));
            if (entry == null)
                continue;
            var id = CDPCommon.asResource("filling/amendments/" + name + "_dye_bottle");
            var source = entry.getSource();
            var fluid = new FluidStack(source, amount);
            if (event.getRecipe(id).isPresent() || existing.stream().anyMatch(ingredient -> ingredient.test(fluid)))
                continue;
            var result = new ItemStack(bottle);
            result.set(DataComponents.DYED_COLOR, new DyedItemColor(color.getTextureDiffuseColor(), true));
            var recipe = CreateRecipeBuilders.filling(id)
                    .require(DataComponentIngredient.of(true, DataComponentPredicate.EMPTY, Items.GLASS_BOTTLE))
                    .require(source, amount)
                    .output(result)
                    .build();
            event.addRecipe(new RecipeHolder<>(id, recipe));
        }
    }
}
