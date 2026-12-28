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

package plus.dragons.createdragonsplus.integration.jei.category;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.compat.jei.EmptyBackground;
import com.simibubi.create.compat.jei.category.ProcessingViaFanCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.common.fluids.dye.DyeVariantRegistry;
import plus.dragons.createdragonsplus.common.kinetics.fan.coloring.ColoringRecipe;
import plus.dragons.createdragonsplus.common.kinetics.fan.coloring.ColoringRecipeParams;
import plus.dragons.createdragonsplus.common.kinetics.fan.coloring.ColoringRecipeWrapper;
import plus.dragons.createdragonsplus.common.registry.CDPFluids;
import plus.dragons.createdragonsplus.common.registry.CDPItems;
import plus.dragons.createdragonsplus.common.registry.CDPRecipes;
import plus.dragons.createdragonsplus.data.internal.CDPLang;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;
import plus.dragons.createdragonsplus.integration.jei.CDPJeiPlugin;
import plus.dragons.createdragonsplus.integration.jei.widget.FanProcessingIcon;

public class FanColoringCategory extends ProcessingViaFanCategory<ColoringRecipe> {
    public static final mezz.jei.api.recipe.RecipeType<ColoringRecipe> TYPE = new mezz.jei.api.recipe.RecipeType<>(
            CDPRecipes.COLORING.getId(), ColoringRecipe.class);

    private FanColoringCategory(Info<ColoringRecipe> info) {
        super(info);
    }

    public static FanColoringCategory create() {
        var id = CDPCommon.asResource("fan_coloring");
        var title = CDPLang.description("recipe", id).component();
        var background = new EmptyBackground(178, 72);
        var icon = new Icon();
        var catalyst = AllBlocks.ENCASED_FAN.asStack();
        catalyst.setHoverName(CDPLang.description("recipe", id, "fan").component()
                .withStyle(style -> style.withItalic(false)));
        var info = new Info<>(TYPE, title, background, icon, FanColoringCategory::getAllRecipes, CDPIntegrationContributions.gatherFanCatalysts(catalyst));
        return new FanColoringCategory(info);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ColoringRecipe recipe, IFocusGroup focuses) {
        super.setRecipe(builder, recipe, focuses);
        var dyeFluid = CDPFluids.DYES_BY_VARIANT.get(recipe.getColor());
        if (dyeFluid == null)
            return;
        builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST)
                .addIngredient(ForgeTypes.FLUID_STACK, new FluidStack((Fluid) dyeFluid.getSource(), 1000));
        dyeFluid.getBucket().ifPresent(bucket -> builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST)
                .addItemStack(new ItemStack(bucket)));
        DyeFluidCategoryHelper.addDyeItemLookupAlias(builder, recipe.getColor());
    }

    @Override
    public void draw(ColoringRecipe recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        renderWidgets(graphics, recipe, mouseX, mouseY);

        PoseStack matrixStack = graphics.pose();

        matrixStack.pushPose();
        translateFan(matrixStack);
        matrixStack.mulPose(Axis.XP.rotationDegrees(-12.5f));
        matrixStack.mulPose(Axis.YP.rotationDegrees(22.5f));

        AnimatedKinetics.defaultBlockElement(AllPartialModels.ENCASED_FAN_INNER)
                .rotateBlock(180, 0, AnimatedKinetics.getCurrentAngle() * 16)
                .scale(SCALE)
                .render(graphics);

        AnimatedKinetics.defaultBlockElement(AllBlocks.ENCASED_FAN.getDefaultState())
                .rotateBlock(0, 180, 0)
                .atLocal(0, 0, 0)
                .scale(SCALE)
                .render(graphics);

        renderAttachedBlock(graphics, recipe.getColor());
        matrixStack.popPose();
    }

    protected void renderAttachedBlock(GuiGraphics graphics, ResourceLocation color) {
        var fluid = CDPFluids.DYES_BY_VARIANT.get(color);
        if (fluid == null)
            return;
        GuiGameElement.of((Fluid) fluid.getSource())
                .scale(SCALE)
                .atLocal(0, 0, 2)
                .lighting(AnimatedKinetics.DEFAULT_LIGHTING)
                .render(graphics);
    }

    /**
     * @deprecated use color-sensitive version instead.
     */
    @Override
    @Deprecated
    protected void renderAttachedBlock(GuiGraphics graphics) {}

    record ColoringEntry(ColoringRecipe recipe, boolean automaticBulk) {}

    public static List<ColoringRecipe> getAllRecipes() {
        return getRecipeEntries().stream().map(ColoringEntry::recipe).toList();
    }

    static List<ColoringEntry> getRecipeEntries() {
        var level = CDPJeiPlugin.getLevel();
        var manager = CDPJeiPlugin.getRecipeManager();
        var recipes = new ArrayList<>(manager.<ColoringRecipeWrapper, ColoringRecipe>getAllRecipesFor(CDPRecipes.COLORING.getType()));
        CDPIntegrationContributions.gatherColoringJeiRecipes(manager, recipes);
        var entries = new ArrayList<ColoringEntry>();
        var covered = new HashMap<ResourceLocation, List<Ingredient>>();
        for (var recipe : recipes) {
            entries.add(new ColoringEntry(recipe, false));
            covered.computeIfAbsent(recipe.getColor(), color -> new ArrayList<>()).addAll(recipe.getIngredients());
        }
        // Match the mixer's lookup order: explicit and compatibility recipes, then one-to-one, then bulk.
        var craftingRecipes = manager.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(recipe -> !recipe.isSpecial())
                .filter(recipe -> recipe.getIngredients().size() == 2 || recipe.getIngredients().size() == 9)
                .sorted(Comparator.comparingInt(recipe -> recipe.getIngredients().size()))
                .toList();
        for (var crafting : craftingRecipes) {
            var ingredients = crafting.getIngredients();
            var result = crafting.getResultItem(level.registryAccess());
            boolean bulk = ingredients.size() == 9 && crafting.canCraftInDimensions(3, 3)
                    && result.getCount() == ColoringRecipeParams.AUTOMATIC_BULK_RECIPE_INPUTS;
            boolean single = ingredients.size() == 2 && crafting.canCraftInDimensions(2, 1) && result.getCount() == 1;
            if (!bulk && !single)
                continue;
            for (var variant : DyeVariantRegistry.all()) {
                var dye = variant.dyeItemStack();
                if (dye.isEmpty() || result.is(dye.getItem()))
                    continue;
                if (bulk && crafting instanceof ShapedRecipe && !ingredients.get(4).test(dye))
                    continue;
                var previous = covered.computeIfAbsent(variant.id(), color -> new ArrayList<>());
                findDyeable(ingredients, dye, result, previous).ifPresent(input -> {
                    var id = crafting.getId().withSuffix("_as_coloring");
                    var recipe = ColoringRecipe.builder(id, variant.id())
                            .require(input)
                            .output(result.copyWithCount(1))
                            .dyeFluidAmount(bulk ? ColoringRecipeParams.DEFAULT_DYE_FLUID_AMOUNT : ColoringRecipeParams.DYE_ITEM_FLUID_AMOUNT)
                            .build();
                    entries.add(new ColoringEntry(recipe, bulk));
                    previous.add(input);
                });
            }
        }
        entries.removeIf(entry -> !CDPFluids.DYES_BY_VARIANT.containsKey(entry.recipe().getColor()));
        entries.sort(Comparator
                .<ColoringEntry>comparingInt(entry -> DyeVariantRegistry.creativeModeTabIndex(entry.recipe().getColor()))
                .thenComparing(entry -> entry.recipe().getId()));
        return entries;
    }

    private static Optional<Ingredient> findDyeable(List<Ingredient> ingredients, ItemStack dye, ItemStack result, List<Ingredient> previous) {
        Ingredient dyeable = null;
        boolean hasDye = false;
        for (var ingredient : ingredients) {
            if (ingredient.isEmpty()) {
                return Optional.empty();
            } else if (ingredient.test(dye)) {
                if (hasDye)
                    return Optional.empty();
                hasDye = true;
            } else if (dyeable == null) {
                dyeable = ingredient;
            } else if (!ItemHelper.matchIngredients(dyeable, ingredient)) {
                return Optional.empty();
            }
        }
        if (!hasDye || dyeable == null)
            return Optional.empty();

        var items = dyeable.getItems();
        var allowed = Arrays.stream(items)
                .filter(stack -> !stack.is(CDPItems.MOD_TAGS.notApplicableColoring))
                .filter(stack -> !ItemStack.isSameItemSameTags(stack, result))
                .filter(stack -> previous.stream().noneMatch(ingredient -> ingredient.test(stack)))
                .toList();
        if (allowed.isEmpty())
            return Optional.empty();
        return Optional.of(allowed.size() == items.length ? dyeable : Ingredient.of(allowed.stream()));
    }

    protected static class Icon extends FanProcessingIcon {
        @Override
        protected ItemStack getCatalyst() {
            return DyeFluidCategoryHelper.getDyeBucketIcon();
        }
    }
}
