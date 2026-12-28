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
import net.mehvahdjukaar.amendments.common.item.DyeBottleItem;
import net.mehvahdjukaar.amendments.common.recipe.DyeBottleRecipe;
import net.mehvahdjukaar.amendments.configs.CommonConfigs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.fluids.dye.DyeColors;
import plus.dragons.createdragonsplus.common.kinetics.fan.coloring.ColoringRecipeParams;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPFluids;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.data.recipe.CreateRecipeBuilders;

@Mod.EventBusSubscriber(modid = CDPCommon.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AmendmentsExtension {
    private static final ResourceLocation DYE_BOTTLE = new ResourceLocation("amendments", "dye_bottle");

    @SubscribeEvent
    public static void construct(FMLConstructModEvent event) {
        if (ModList.get().isLoaded(DYE_BOTTLE.getNamespace()))
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, AmendmentsExtension::addDyeBottleRecipes);
    }

    private static void addDyeBottleRecipes(UpdateRecipesEvent event) {
        if (!CDPConfig.features().dyeFluids.get() || !CommonConfigs.LIQUID_CAULDRON.get() || !CommonConfigs.DYE_WATER.get())
            return;
        if (BuiltInRegistries.ITEM.get(DYE_BOTTLE) == Items.AIR || event.getRecipe(DYE_BOTTLE).filter(DyeBottleRecipe.class::isInstance).isEmpty())
            return;

        var glass = new ItemStack(Items.GLASS_BOTTLE);
        var existing = event.getRecipes(AllRecipeTypes.FILLING.getType()).stream()
                .filter(FillingRecipe.class::isInstance)
                .map(FillingRecipe.class::cast)
                .filter(recipe -> !recipe.getIngredients().isEmpty() && recipe.getIngredients().get(0).test(glass))
                .flatMap(recipe -> recipe.getFluidIngredients().stream())
                .toList();
        int amount = ColoringRecipeParams.DYE_ITEM_FLUID_AMOUNT;
        for (var color : DyeColors.VANILLA_CREATIVE_MODE_TAB) {
            var name = color.getSerializedName();
            var entry = CDPFluids.DYES_BY_VARIANT.get(new ResourceLocation("minecraft", name));
            if (entry == null)
                continue;
            var id = CDPCommon.asResource("filling/amendments/" + name + "_dye_bottle");
            var source = entry.getSource();
            var fluid = new FluidStack(source, amount);
            if (event.getRecipe(id).isPresent() || existing.stream().anyMatch(ingredient -> ingredient.test(fluid)))
                continue;
            var result = DyeBottleItem.fromFluidStack(DyeBottleItem.toFluidStack(color, 1));
            var recipe = CreateRecipeBuilders.filling(id)
                    .require(StrictNBTIngredient.of(glass))
                    .require(source, amount)
                    .output(result)
                    .build();
            event.addRecipe(recipe);
        }
    }
}
