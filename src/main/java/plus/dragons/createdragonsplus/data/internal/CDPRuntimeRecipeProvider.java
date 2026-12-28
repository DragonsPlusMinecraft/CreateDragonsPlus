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

import com.simibubi.create.AllRecipeTypes;
import java.util.concurrent.CompletableFuture;
import net.minecraft.advancements.Advancement.Builder;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPBlocks;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.data.recipe.CreateRecipeBuilders;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;

@EventBusSubscriber
public class CDPRuntimeRecipeProvider extends RecipeProvider {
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
                    CreateRecipeBuilders.polishing(BlockConversions.recipeId(baseId))
                            .require(baseItem)
                            .output(polishedItem)
                            .build(output);
                });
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
                    event.getRecipe(BlockConversions.recipeId(baseId))
                            .filter(recipe -> recipe.value().getType() == AllRecipeTypes.SANDPAPER_POLISHING.getType())
                            .ifPresent(event::removeRecipe);
                });
    }

    private static void buildBlockRecipes(UpdateRecipesEvent event, RecipeOutput output) {
        boolean deoxidize = CDPConfig.features().generateSandPaperPolishingRecipeForOxidizedBlocks.get();
        boolean unwax = CDPConfig.features().generateSandPaperPolishingRecipeForWaxedBlocks.get();
        boolean wax = CDPConfig.features().generateDeployingRecipeForWaxing.get();
        boolean oxidize = CDPConfig.features().generateSplashingRecipeForOxidation.get();
        if (!deoxidize && !unwax && !wax && !oxidize)
            return;

        var polishing = new BlockConversions(AllRecipeTypes.SANDPAPER_POLISHING);
        var waxing = new BlockConversions(AllRecipeTypes.DEPLOYING);
        var washing = new BlockConversions(AllRecipeTypes.SPLASHING);
        for (var block : BuiltInRegistries.BLOCK) {
            // Query the hooks: other mods can supply additional mappings outside the inverse maps.
            var unwaxed = DataMapHooks.getBlockUnwaxed(block);
            if (unwaxed != null) {
                if (unwax)
                    polishing.add(block, unwaxed);
                continue;
            }
            if (deoxidize)
                polishing.add(block, DataMapHooks.getPreviousOxidizedStage(block));
            if (wax)
                waxing.add(block, DataMapHooks.getBlockWaxed(block));
            if (oxidize) {
                var next = DataMapHooks.getNextOxidizedStage(block);
                if (next != null && DataMapHooks.getBlockUnwaxed(next) == null)
                    washing.add(block, next);
            }
        }
        polishing.generate(event, conversion -> CreateRecipeBuilders.polishing(conversion.id())
                .require(conversion.ingredient())
                .output(conversion.result())
                .build(output));
        washing.generate(event, conversion -> CreateRecipeBuilders.splashing(conversion.id())
                .require(conversion.ingredient())
                .output(conversion.result())
                .build(output));
        if (wax) {
            CDPIntegrationContributions.gatherWaxingRecipes(event, waxing::add);
            waxing.generate(event, conversion -> CreateRecipeBuilders.deploying(conversion.id())
                    .require(conversion.ingredient())
                    .require(Items.HONEYCOMB_BLOCK)
                    .toolNotConsumed()
                    .output(conversion.result())
                    .build(output));
        }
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
        buildBlockRecipes(event, output);
    }
}
