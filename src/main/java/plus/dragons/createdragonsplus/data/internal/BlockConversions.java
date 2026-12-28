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
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPBlocks;

final class BlockConversions {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final AllRecipeTypes type;
    private final Map<Item, Conversion> conversions = new LinkedHashMap<>();
    private int excluded;

    BlockConversions(AllRecipeTypes type) {
        this.type = type;
    }

    void add(Block source, @Nullable Block target) {
        if (target == null)
            return;
        var input = source.asItem();
        var result = target.asItem();
        if (input == Items.AIR || result == Items.AIR || input == result
                || type == AllRecipeTypes.DEPLOYING && source.defaultBlockState().is(CDPBlocks.MOD_TAGS.notApplicableWaxing)) {
            excluded++;
            return;
        }
        var id = recipeId(BuiltInRegistries.BLOCK.getKey(source));
        conversions.merge(input, new Conversion(id, input, result), (first, other) -> {
            if (first.result == other.result)
                return first;
            LOGGER.warn("Skipping ambiguous {} recipes for {} from {} and {}", type.getId(), input, first.id, other.id);
            return new Conversion(first.id, input, Items.AIR);
        });
    }

    static ResourceLocation recipeId(ResourceLocation source) {
        return CDPCommon.asResource(source.getNamespace() + "/" + source.getPath());
    }

    void generate(UpdateRecipesEvent event, Consumer<Conversion> output) {
        if (conversions.isEmpty())
            return;
        var existing = existingInputs(event);
        int generated = 0;
        int covered = 0;
        int conflicts = 0;
        for (var conversion : conversions.values()) {
            var id = conversion.id.withPrefix(type.getId().getPath() + "/");
            if (conversion.result == Items.AIR || event.getRecipe(id).isPresent()) {
                conflicts++;
                continue;
            }
            var stack = new ItemStack(conversion.input);
            if (existing.stream().anyMatch(ingredient -> ingredient.test(stack))) {
                covered++;
                continue;
            }
            output.accept(conversion);
            generated++;
        }
        LOGGER.debug("{} block conversions: {} generated, {} already covered, {} conflicting, {} excluded",
                type.getId(), generated, covered, conflicts, excluded);
    }

    private List<Ingredient> existingInputs(UpdateRecipesEvent event) {
        boolean waxing = type == AllRecipeTypes.DEPLOYING;
        var types = waxing ? Stream.of(type, AllRecipeTypes.ITEM_APPLICATION) : Stream.of(type);
        var honeycomb = new ItemStack(Items.HONEYCOMB_BLOCK);
        return types.flatMap(recipeType -> event.getRecipes(recipeType.getType()).stream())
                .map(holder -> holder.value().getIngredients())
                .filter(ingredients -> waxing
                        ? ingredients.size() == 2 && ingredients.get(1).test(honeycomb)
                        : !ingredients.isEmpty())
                .map(ingredients -> ingredients.getFirst())
                .toList();
    }

    record Conversion(ResourceLocation id, Item input, Item result) {
        Ingredient ingredient() {
            return DataComponentIngredient.of(true, DataComponentPredicate.EMPTY, input);
        }
    }
}
