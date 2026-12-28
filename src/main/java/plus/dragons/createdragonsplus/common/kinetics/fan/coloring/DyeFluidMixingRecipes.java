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

package plus.dragons.createdragonsplus.common.kinetics.fan.coloring;

import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeBuilder;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeBuilder.ProcessingRecipeParams;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import org.jetbrains.annotations.ApiStatus.Internal;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.fluids.dye.DyeVariant;
import plus.dragons.createdragonsplus.common.registry.CDPFanProcessingTypes;
import plus.dragons.createdragonsplus.common.registry.CDPFluids;
import plus.dragons.createdragonsplus.config.CDPConfig;

public final class DyeFluidMixingRecipes {
    private static final int MAX_ITEM_OUTPUTS = 4;
    private static final int BATCH_SIZE = 4;
    private static final int BATCH_FLUID_AMOUNT = ColoringRecipeParams.DYE_ITEM_FLUID_AMOUNT * BATCH_SIZE
            / ColoringRecipeParams.AUTOMATIC_BULK_RECIPE_INPUTS;

    private DyeFluidMixingRecipes() {}

    public static boolean isEnabled() {
        return CDPConfig.features().dyeFluids.get() && CDPConfig.recipes().enableAutomatedColoring.get();
    }

    public static Optional<MixingRecipe> create(DyeVariant variant, ItemStack input, Level level) {
        if (input.isEmpty())
            return Optional.empty();
        var processingType = CDPFanProcessingTypes.COLORING.get(variant.id());
        if (processingType == null)
            return Optional.empty();
        var fluidTag = CDPFluids.COMMON_TAGS.dyesByVariant.get(variant.id());
        if (fluidTag == null)
            return Optional.empty();

        return processingType.get()
                .processForDyeFluidMixing(input, level)
                .filter(result -> result.outputs().size() <= MAX_ITEM_OUTPUTS)
                .map(result -> {
                    var id = runtimeRecipeId(variant);
                    var ingredient = StrictNBTIngredient.of(input.copyWithCount(1));
                    var output = result.outputs().get(0).getStack();
                    ProcessingRecipeBuilder.ProcessingRecipeFactory<MixingRecipe> factory = MixingRecipe::new;
                    if (result.automaticBulk() && output.getMaxStackSize() >= BATCH_SIZE) {
                        var batch = buildBatch(new ProcessingRecipeBuilder<>(MixingRecipe::new, id.withSuffix("_batch")),
                                ingredient, fluidTag, output);
                        factory = params -> new SingleItemRecipe(params, batch);
                    }
                    return new ProcessingRecipeBuilder<>(factory, id)
                            .require(ingredient)
                            .require(fluidTag, result.dyeFluidAmount())
                            .withItemOutputs(result.outputs().toArray(ProcessingOutput[]::new))
                            .build();
                });
    }

    private static MixingRecipe buildBatch(ProcessingRecipeBuilder<? extends MixingRecipe> builder,
            Ingredient ingredient, TagKey<Fluid> fluidTag, ItemStack output) {
        for (int i = 0; i < BATCH_SIZE; i++)
            builder.require(ingredient);
        return builder.require(fluidTag, BATCH_FLUID_AMOUNT)
                .output(output.copyWithCount(BATCH_SIZE))
                .build();
    }

    @Internal
    public static Optional<MixingRecipe> getBatch(Recipe<?> recipe) {
        return recipe instanceof SingleItemRecipe single ? Optional.of(single.batch) : Optional.empty();
    }

    public static Optional<BasinRecipe> createJeiRecipe(ColoringRecipe coloringRecipe) {
        return createJeiRecipe(coloringRecipe, false);
    }

    @Internal
    public static Stream<BasinRecipe> createJeiRecipes(ColoringRecipe coloringRecipe, boolean automaticBulk) {
        var single = createJeiRecipe(coloringRecipe).stream();
        return automaticBulk ? Stream.concat(createJeiRecipe(coloringRecipe, true).stream(), single) : single;
    }

    private static Optional<BasinRecipe> createJeiRecipe(ColoringRecipe coloringRecipe, boolean batch) {
        var fluidTag = CDPFluids.COMMON_TAGS.dyesByVariant.get(coloringRecipe.getColor());
        if (fluidTag == null || coloringRecipe.getRollableResults().isEmpty() || coloringRecipe.getRollableResults().size() > MAX_ITEM_OUTPUTS)
            return Optional.empty();

        var recipeId = jeiRecipeId(coloringRecipe.getId(), coloringRecipe.getColor());
        if (batch)
            recipeId = recipeId.withPrefix("batch/");
        var builder = new ProcessingRecipeBuilder<>(
                params -> new JeiMixingRecipe(params, coloringRecipe.getColor()), recipeId);
        BasinRecipe recipe;
        if (batch) {
            var output = coloringRecipe.getRollableResults().get(0).getStack();
            if (output.getMaxStackSize() < BATCH_SIZE)
                return Optional.empty();
            recipe = buildBatch(builder, coloringRecipe.getIngredients().get(0), fluidTag, output);
        } else {
            recipe = builder.withItemIngredients(coloringRecipe.getIngredients())
                    .require(fluidTag, coloringRecipe.getDyeFluidAmount())
                    .withItemOutputs(coloringRecipe.getRollableResults().toArray(ProcessingOutput[]::new))
                    .build();
        }
        return Optional.of(recipe);
    }

    @Internal
    public static Optional<ResourceLocation> getJeiRecipeColor(BasinRecipe recipe) {
        return recipe instanceof JeiMixingRecipe jeiRecipe
                ? Optional.of(jeiRecipe.color)
                : Optional.empty();
    }

    private static ResourceLocation runtimeRecipeId(DyeVariant variant) {
        return CDPCommon.asResource("dye_fluid_coloring/" + variant.serializedName());
    }

    private static ResourceLocation jeiRecipeId(ResourceLocation coloringRecipeId, ResourceLocation color) {
        return CDPCommon.asResource("dye_fluid_coloring/"
                + color.getNamespace()
                + "/"
                + color.getPath()
                + "/"
                + coloringRecipeId.getNamespace()
                + "/"
                + coloringRecipeId.getPath());
    }

    private static final class SingleItemRecipe extends MixingRecipe {
        private final MixingRecipe batch;

        private SingleItemRecipe(ProcessingRecipeParams params, MixingRecipe batch) {
            super(params);
            this.batch = batch;
        }
    }

    private static final class JeiMixingRecipe extends MixingRecipe {
        private final ResourceLocation color;

        private JeiMixingRecipe(ProcessingRecipeParams params, ResourceLocation color) {
            super(params);
            this.color = color;
        }
    }
}
