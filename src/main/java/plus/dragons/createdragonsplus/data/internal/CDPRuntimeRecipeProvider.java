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
import java.util.HashMap;
import java.util.HashSet;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPBlocks;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.data.recipe.CreateRecipeBuilders;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;

@Mod.EventBusSubscriber
public class CDPRuntimeRecipeProvider extends RecipeProvider {
    public CDPRuntimeRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> output) {
        if (CDPConfig.features().generateSandPaperPolishingRecipeForPolishedBlocks.get()) {
            buildPolishedBlockRecipes(output);
        }
    }

    private static void buildPolishedBlockRecipes(Consumer<FinishedRecipe> output) {
        var generatedRecipeIds = new HashSet<ResourceLocation>();
        BuiltInRegistries.BLOCK.holders()
                .filter(holder -> holder.key().location().getPath().contains("polished_"))
                .forEach(holder -> {
                    var polishedId = holder.key().location();
                    var baseId = polishedId.withPath(name -> name.replace("polished_", ""));
                    if (!BuiltInRegistries.BLOCK.containsKey(baseId))
                        return;
                    var polishedItem = holder.value().asItem();
                    var baseBlock = BuiltInRegistries.BLOCK.get(baseId);
                    var baseItem = baseBlock.asItem();
                    if (polishedItem == Items.AIR || baseItem == Items.AIR)
                        return;
                    var recipeId = automaticPolishingRecipeId(baseId);
                    if (!generatedRecipeIds.add(recipeId))
                        return;
                    CreateRecipeBuilders.polishing(recipeId)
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
                    var baseBlock = BuiltInRegistries.BLOCK.get(baseId);
                    if (baseBlock == Blocks.AIR || !baseBlock.defaultBlockState().is(CDPBlocks.MOD_TAGS.notApplicablePolishing))
                        return;
                    var polishedItem = holder.value().asItem();
                    var baseItem = baseBlock.asItem();
                    if (polishedItem == Items.AIR || baseItem == Items.AIR)
                        return;
                    event.getRecipe(BlockConversions.recipeId(AllRecipeTypes.SANDPAPER_POLISHING, baseId))
                            .filter(recipe -> recipe.getType() == AllRecipeTypes.SANDPAPER_POLISHING.getType())
                            .ifPresent(event::removeRecipe);
                });
    }

    private static void buildBlockRecipes(UpdateRecipesEvent event) {
        boolean deoxidize = CDPConfig.features().generateSandPaperPolishingRecipeForOxidizedBlocks.get();
        boolean unwax = CDPConfig.features().generateSandPaperPolishingRecipeForWaxedBlocks.get();
        boolean wax = CDPConfig.features().generateDeployingRecipeForWaxing.get();
        boolean oxidize = CDPConfig.features().generateSplashingRecipeForOxidation.get();
        if (!deoxidize && !unwax && !wax && !oxidize)
            return;

        // Mods can replace the forward maps after vanilla has cached their inverses.
        var waxed = new HashMap<>(HoneycombItem.WAX_OFF_BY_BLOCK.get());
        waxed.putAll(HoneycombItem.WAXABLES.get().inverse());
        var oxidized = new HashMap<>(WeatheringCopper.NEXT_BY_BLOCK.get().inverse());
        CDPIntegrationContributions.gatherCopperConversions(
                (bare, coated) -> waxed.putIfAbsent(coated, bare),
                (previous, next) -> oxidized.putIfAbsent(next, previous));
        if (wax) {
            var waxing = new BlockConversions(AllRecipeTypes.DEPLOYING);
            waxed.forEach((coated, bare) -> waxing.add(bare, coated));
            CDPIntegrationContributions.gatherWaxingRecipes(event, waxing::add);
            waxing.generate(event, conversion -> CreateRecipeBuilders.deploying(conversion.id())
                    .require(conversion.ingredient())
                    .require(Items.HONEYCOMB_BLOCK)
                    .toolNotConsumed()
                    .output(conversion.result())
                    .build());
        }
        if (!deoxidize && !unwax && !oxidize)
            return;

        var polishing = new BlockConversions(AllRecipeTypes.SANDPAPER_POLISHING);
        var washing = new BlockConversions(AllRecipeTypes.SPLASHING);
        if (oxidize) {
            oxidized.forEach((next, previous) -> {
                if (!waxed.containsKey(previous) && !waxed.containsKey(next))
                    washing.add(previous, next);
            });
        }
        for (var block : BuiltInRegistries.BLOCK) {
            var bare = waxed.get(block);
            if (bare != null) {
                if (unwax)
                    polishing.add(block, bare);
                continue;
            }
            if (deoxidize) {
                var previous = WeatheringCopper.getPrevious(block.defaultBlockState()).map(BlockState::getBlock).orElse(oxidized.get(block));
                if (previous != null)
                    polishing.add(block, previous);
            }
            // Some blocks expose their next stage only through the state-level weathering hook.
            if (oxidize && block instanceof WeatheringCopper copper) {
                copper.getNext(block.defaultBlockState())
                        .map(BlockState::getBlock)
                        .filter(next -> !waxed.containsKey(next))
                        .ifPresent(next -> washing.add(block, next));
            }
        }
        polishing.generate(event, conversion -> CreateRecipeBuilders.polishing(conversion.id())
                .require(conversion.ingredient())
                .output(conversion.result())
                .build());
        washing.generate(event, conversion -> CreateRecipeBuilders.splashing(conversion.id())
                .require(conversion.ingredient())
                .output(conversion.result())
                .build());
    }

    @SubscribeEvent
    public static void buildRecipesForUpdate(final UpdateRecipesEvent event) {
        if (CDPConfig.features().generateSandPaperPolishingRecipeForPolishedBlocks.get()) {
            removeNotApplicablePolishedBlockRecipes(event);
        }
        buildBlockRecipes(event);
    }
}
