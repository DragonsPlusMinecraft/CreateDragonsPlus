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
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import org.slf4j.Logger;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.recipe.UpdateRecipesEvent;
import plus.dragons.createdragonsplus.common.registry.CDPBlocks;

final class BlockConversions {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final AllRecipeTypes type;
    private final Map<Item, Conversion> conversions = new LinkedHashMap<>();

    BlockConversions(AllRecipeTypes type) {
        this.type = type;
    }

    void add(Block source, Block target) {
        if (type == AllRecipeTypes.DEPLOYING && source.defaultBlockState().is(CDPBlocks.MOD_TAGS.notApplicableWaxing))
            return;
        var input = source.asItem();
        var result = target.asItem();
        if (input == Items.AIR || result == Items.AIR || input == result)
            return;

        var id = recipeId(type, BuiltInRegistries.BLOCK.getKey(source));
        conversions.merge(input, new Conversion(id, input, result), (first, other) -> {
            if (first.result == other.result)
                return first;
            LOGGER.warn("Skipping ambiguous {} recipes for {} from {} and {}", type.getId(), input, first.id, other.id);
            return new Conversion(first.id, input, Items.AIR);
        });
    }

    static ResourceLocation recipeId(AllRecipeTypes type, ResourceLocation source) {
        return CDPCommon.asResource(type.getId().getPath() + "/" + source.getNamespace() + "/" + source.getPath());
    }

    void generate(UpdateRecipesEvent event, Function<Conversion, Recipe<?>> builder) {
        if (conversions.isEmpty())
            return;
        var existing = existingInputs(event);
        for (var conversion : conversions.values()) {
            if (conversion.result == Items.AIR || event.getRecipe(conversion.id).isPresent())
                continue;
            var stack = new ItemStack(conversion.input);
            if (existing.stream().noneMatch(ingredient -> ingredient.test(stack)))
                event.addRecipe(builder.apply(conversion));
        }
    }

    private List<Ingredient> existingInputs(UpdateRecipesEvent event) {
        boolean waxing = type == AllRecipeTypes.DEPLOYING;
        var types = waxing ? Stream.of(type, AllRecipeTypes.ITEM_APPLICATION) : Stream.of(type);
        var honeycomb = new ItemStack(Items.HONEYCOMB_BLOCK);
        return types.flatMap(recipeType -> event.getRecipes(recipeType.getType()).stream())
                .map(Recipe::getIngredients)
                .filter(ingredients -> waxing
                        ? ingredients.size() == 2 && ingredients.get(1).test(honeycomb)
                        : !ingredients.isEmpty())
                .map(ingredients -> ingredients.get(0))
                .toList();
    }

    record Conversion(ResourceLocation id, Item input, Item result) {
        Ingredient ingredient() {
            return StrictNBTIngredient.of(new ItemStack(input));
        }
    }
}
