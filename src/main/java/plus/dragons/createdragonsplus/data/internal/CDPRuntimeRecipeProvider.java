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

package plus.dragons.createdragonsplus.data.internal;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllRecipeTypes;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.advancements.Advancement.Builder;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPBlocks;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.data.recipe.CreateRecipeBuilders;

@EventBusSubscriber
public class CDPRuntimeRecipeProvider extends RecipeProvider {
    private static final Logger LOGGER = LogUtils.getLogger();

    public CDPRuntimeRecipeProvider(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        if (CDPConfig.features().generateSandPaperPolishingRecipeForPolishedBlocks.get()) {
            buildPolishedBlockRecipes(output);
        }
    }

    private static void buildPolishedBlockRecipes(RecipeOutput output) {
        BuiltInRegistries.BLOCK.holders()
                .filter(holder -> holder.key().location().getPath().contains("polished_"))
                .forEach(holder -> {
                    var polishedId = holder.key().location();
                    var baseId = polishedId.withPath(name -> name.replace("polished_", ""));
                    if (!BuiltInRegistries.BLOCK.containsKey(baseId))
                        return;
                    var polishedItem = holder.value().asItem();
                    var baseBlock = BuiltInRegistries.BLOCK.getHolder(baseId);
                    if (baseBlock.isEmpty())
                        return;
                    var baseItem = baseBlock.get().value().asItem();
                    if (polishedItem == Items.AIR || baseItem == Items.AIR)
                        return;
                    CreateRecipeBuilders.polishing(automaticPolishingRecipeId(baseId))
                            .require(baseItem)
                            .output(polishedItem)
                            .build(output);
                });
    }

    private static ResourceLocation automaticPolishingRecipeId(ResourceLocation baseId) {
        return CDPCommon.asResource(baseId.toString().replace(':', '/'));
    }

    private static void removeNotApplicablePolishedBlockRecipes(UpdateRecipesEvent event) {
        BuiltInRegistries.BLOCK.holders()
                .filter(holder -> holder.key().location().getPath().contains("polished_"))
                .forEach(holder -> {
                    var polishedId = holder.key().location();
                    var baseId = polishedId.withPath(name -> name.replace("polished_", ""));
                    var baseBlock = BuiltInRegistries.BLOCK.getHolder(baseId);
                    if (baseBlock.isEmpty() || !baseBlock.get().is(CDPBlocks.MOD_TAGS.notApplicablePolishing))
                        return;
                    var polishedItem = holder.value().asItem();
                    var baseItem = baseBlock.get().value().asItem();
                    if (polishedItem == Items.AIR || baseItem == Items.AIR)
                        return;
                    event.getRecipe(automaticPolishingRecipeId(baseId))
                            .filter(recipe -> recipe.value().getType() == AllRecipeTypes.SANDPAPER_POLISHING.getType())
                            .ifPresent(event::removeRecipe);
                });
    }

    private record Conversion(ResourceLocation id, Item result) {}

    private static void buildSurfacePolishingRecipes(UpdateRecipesEvent event, RecipeOutput output) {
        boolean deoxidize = CDPConfig.features().generateSandPaperPolishingRecipeForOxidizedBlocks.get();
        boolean unwax = CDPConfig.features().generateSandPaperPolishingRecipeForWaxedBlocks.get();
        if (!deoxidize && !unwax)
            return;

        Map<Item, Conversion> conversions = new LinkedHashMap<>();
        for (var block : BuiltInRegistries.BLOCK) {
            // Query the hooks: other mods can supply additional mappings outside the inverse maps.
            var target = DataMapHooks.getBlockUnwaxed(block);
            if (target != null) {
                if (!unwax)
                    continue;
            } else if (deoxidize) {
                target = DataMapHooks.getPreviousOxidizedStage(block);
            }
            if (target == null)
                continue;
            var input = block.asItem();
            var result = target.asItem();
            if (input == Items.AIR || result == Items.AIR || input == result)
                continue;
            var id = automaticPolishingRecipeId(BuiltInRegistries.BLOCK.getKey(block));
            conversions.merge(input, new Conversion(id, result), (first, other) -> {
                if (first.result == other.result)
                    return first;
                LOGGER.warn("Skipping ambiguous polishing recipes for {} from {} and {}", input, first.id, other.id);
                return new Conversion(first.id, Items.AIR);
            });
        }

        var type = AllRecipeTypes.SANDPAPER_POLISHING;
        var existing = event.getRecipes(type.getType()).stream()
                .map(holder -> holder.value().getIngredients())
                .filter(ingredients -> !ingredients.isEmpty())
                .map(ingredients -> ingredients.getFirst())
                .toList();
        conversions.forEach((input, conversion) -> {
            if (conversion.result == Items.AIR || event.getRecipe(conversion.id.withPrefix(type.getId().getPath() + "/")).isPresent())
                return;
            var stack = new ItemStack(input);
            if (existing.stream().anyMatch(ingredient -> ingredient.test(stack)))
                return;
            CreateRecipeBuilders.polishing(conversion.id)
                    .require(DataComponentIngredient.of(true, DataComponentPredicate.EMPTY, input))
                    .output(conversion.result)
                    .build(output);
        });
    }

    @SubscribeEvent
    public static void buildRecipesForUpdate(final UpdateRecipesEvent event) {
        if (CDPConfig.features().generateSandPaperPolishingRecipeForPolishedBlocks.get()) {
            removeNotApplicablePolishedBlockRecipes(event);
        }
        final RecipeOutput output = new RecipeOutput() {
            @Override
            public Builder advancement() {
                return Builder.advancement();
            }

            @Override
            public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
                event.addRecipe(new RecipeHolder<>(id, recipe));
            }
        };
        buildSurfacePolishingRecipes(event, output);
    }
}
