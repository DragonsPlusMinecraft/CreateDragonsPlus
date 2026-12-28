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

import static plus.dragons.createdragonsplus.common.CDPCommon.PERSISTENT_DATA_KEY;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.item.ItemHelper;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.createmod.catnip.theme.Color;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.slf4j.Logger;
import plus.dragons.createdragonsplus.common.fluids.dye.DyeVariant;
import plus.dragons.createdragonsplus.common.registry.CDPItems;
import plus.dragons.createdragonsplus.common.registry.CDPRecipes;
import plus.dragons.createdragonsplus.config.CDPConfig;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;
import plus.dragons.createdragonsplus.util.ItemStackKey;
import plus.dragons.createdragonsplus.util.PersistentDataHelper;

public class ColoringFanProcessingType implements FanProcessingType {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int CONTACT_COLORING_COOLDOWN = 10;
    private static final ResourceLocation SUPPLEMENTARIES_SUS_CRAFTING = new ResourceLocation("supplementaries", "sus_crafting");
    private static final Set<ResourceLocation> FAILED_AUTOMATIC_COLORING_RECIPES = ConcurrentHashMap.newKeySet();
    private final DyeVariant variant;
    private final Vector3f rgb;
    private final Map<ItemStackKey, Boolean> canProcessCache = new ConcurrentHashMap<>();
    private final Map<ItemStackKey, AutomaticColoringResult> craftingResultCache = new ConcurrentHashMap<>();
    private final Map<Block, Block> blockColoringResultCache = new ConcurrentHashMap<>();

    public ColoringFanProcessingType(DyeVariant variant) {
        this.variant = variant;
        this.rgb = new Color(this.variant.color()).asVectorF();
    }

    @Override
    public boolean isValidAt(Level level, BlockPos pos) {
        if (!CDPConfig.recipes().enableBulkColoring.get())
            return false;
        if (level.getFluidState(pos).is(variant.coloringCatalystFluidTag()))
            return true;
        return level.getBlockState(pos).is(variant.coloringCatalystBlockTag());
    }

    public void recreateCache() {
        canProcessCache.clear();
        craftingResultCache.clear();
        blockColoringResultCache.clear();
    }

    @Override
    public int getPriority() {
        return 500; // Should be greater than splashing (400)
    }

    @Override
    public boolean canProcess(ItemStack stack, Level level) {
        if (!CDPConfig.recipes().enableBulkColoring.get())
            return false;
        return canProcessCache.computeIfAbsent(ItemStackKey.of(stack), key -> canProcessUncached(stack, level));
    }

    private boolean canProcessUncached(ItemStack stack, Level level) {
        var recipe = level.getRecipeManager()
                .<ColoringRecipeWrapper, ColoringRecipe>getRecipeFor(CDPRecipes.COLORING.getType(),
                        new ColoringRecipeWrapper(this.variant.id(), stack),
                        level);
        if (recipe.isPresent())
            return true;
        if (CDPIntegrationContributions.canColorByCompat(this.variant, stack, level))
            return true;
        return this.processByCrafting(stack, level).isPresent();
    }

    @Override
    public @Nullable List<ItemStack> process(ItemStack stack, Level level) {
        return level.getRecipeManager()
                .<ColoringRecipeWrapper, ColoringRecipe>getRecipeFor(CDPRecipes.COLORING.getType(),
                        new ColoringRecipeWrapper(this.variant.id(), stack),
                        level)
                .map(recipe -> RecipeApplier.applyRecipeOn(level, stack, recipe, false))
                .or(() -> CDPIntegrationContributions.processColoringByCompat(this.variant, stack, level))
                .or(() -> processByCrafting(stack, level)
                        .map(result -> ItemHelper.multipliedOutput(stack, result)))
                .orElse(null);
    }

    public Optional<BlockState> processBlockState(BlockState state, Level level) {
        var block = state.getBlock();
        if (block.asItem() == Items.AIR)
            return Optional.empty();
        var result = blockColoringResultCache.computeIfAbsent(block, key -> processBlockUncached(key, level));
        if (result == Blocks.AIR)
            return Optional.empty();
        return Optional.of(BlockHelper.copyProperties(state, result.defaultBlockState()));
    }

    public boolean canProcessBlock(Level level, BlockPos pos, BlockState state) {
        return processBlockState(state, level)
                .filter(result -> canReplaceBlockEntity(level, pos, result))
                .isPresent();
    }

    public boolean processBlock(Level level, BlockPos pos, BlockState state) {
        return processBlockState(state, level)
                .filter(result -> canReplaceBlockEntity(level, pos, result))
                .map(result -> replaceBlockState(level, pos, state, result))
                .orElse(false);
    }

    private static boolean canReplaceBlockEntity(Level level, BlockPos pos, BlockState result) {
        var blockEntity = level.getBlockEntity(pos);
        return blockEntity == null || blockEntity.getType().isValid(result);
    }

    private static boolean replaceBlockState(Level level, BlockPos pos, BlockState originalState, BlockState result) {
        if (!level.getBlockState(pos).equals(originalState) || result.equals(originalState))
            return false;

        var blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null)
            return level.setBlockAndUpdate(pos, result);

        CompoundTag data;
        try {
            data = blockEntity.saveWithoutMetadata();
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to save block entity data before coloring block at {}", pos, exception);
            return false;
        }

        level.removeBlockEntity(pos);
        try {
            if (!level.setBlockAndUpdate(pos, result))
                throw new IllegalStateException("Failed to set the colored block state");

            var resultBlockEntity = level.getBlockEntity(pos);
            if (resultBlockEntity == null || resultBlockEntity.getType() != blockEntity.getType())
                throw new IllegalStateException("Colored block did not create the expected block entity type");
            resultBlockEntity.load(data);
            resultBlockEntity.setChanged();
            level.sendBlockUpdated(pos, result, result, Block.UPDATE_CLIENTS);
            return true;
        } catch (RuntimeException exception) {
            boolean restored = false;
            try {
                restoreBlockState(level, pos, originalState, blockEntity, data);
                restored = true;
            } catch (RuntimeException rollbackException) {
                exception.addSuppressed(rollbackException);
            }
            if (restored) {
                LOGGER.error("Failed to transfer block entity data while coloring block at {}; restored its original state",
                        pos, exception);
            } else {
                LOGGER.error("Failed to transfer block entity data while coloring block at {}; restoring it also failed",
                        pos, exception);
            }
            return false;
        }
    }

    private static void restoreBlockState(Level level, BlockPos pos, BlockState originalState,
            BlockEntity originalBlockEntity, CompoundTag data) {
        level.removeBlockEntity(pos);
        if (!level.getBlockState(pos).equals(originalState))
            level.setBlockAndUpdate(pos, originalState);
        if (!level.getBlockState(pos).equals(originalState))
            throw new IllegalStateException("Failed to restore the original block state after coloring");

        var restoredBlockEntity = level.getBlockEntity(pos);
        if (restoredBlockEntity == null) {
            restoredBlockEntity = originalBlockEntity.getType().create(pos, originalState);
            if (restoredBlockEntity != null)
                level.setBlockEntity(restoredBlockEntity);
        }
        if (restoredBlockEntity == null || restoredBlockEntity.getType() != originalBlockEntity.getType())
            throw new IllegalStateException("Failed to restore the original block entity after coloring");
        restoredBlockEntity.load(data);
        restoredBlockEntity.setChanged();
        level.sendBlockUpdated(pos, originalState, originalState, Block.UPDATE_CLIENTS);
    }

    private Block processBlockUncached(Block block, Level level) {
        var result = process(new ItemStack(block), level);
        if (result == null || result.size() != 1)
            return Blocks.AIR;
        return Block.byItem(result.get(0).getItem());
    }

    @Override
    public void spawnProcessingParticles(Level level, Vec3 pos) {
        if (level.random.nextInt(8) == 0) {
            level.addParticle(new DustParticleOptions(this.rgb, 2),
                    pos.x + (level.random.nextFloat() - .5f) * .5f,
                    pos.y + .5f,
                    pos.z + (level.random.nextFloat() - .5f) * .5f,
                    0, 1 / 8f, 0);
        }
    }

    @Override
    public void morphAirFlow(AirFlowParticleAccess particleAccess, RandomSource random) {
        particleAccess.setColor(this.variant.color());
        particleAccess.setAlpha(1f);
    }

    @Override
    public void affectEntity(Entity entity, Level level) {
        if (level.isClientSide)
            return;
        if (entity instanceof LivingEntity livingEntity)
            this.applyColoring(livingEntity, level);
        if (entity instanceof EnderMan || entity.getType() == EntityType.SNOW_GOLEM || entity.getType() == EntityType.BLAZE) {
            entity.hurt(entity.damageSources().drown(), 2);
        }
        if (entity.isOnFire()) {
            entity.clearFire();
            level.playSound(null, entity.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE,
                    SoundSource.NEUTRAL, 0.7F, 1.6F + (level.random.nextFloat() - level.random.nextFloat()) * 0.4F);
        }
    }

    private Optional<ItemStack> processByCrafting(ItemStack stack, Level level) {
        return getAutomaticColoringResult(stack, level).map(AutomaticColoringResult::result);
    }

    private Optional<AutomaticColoringResult> getAutomaticColoringResult(ItemStack stack, Level level) {
        if (stack.is(CDPItems.MOD_TAGS.notApplicableColoring))
            return Optional.empty();

        var key = ItemStackKey.of(stack);
        var cached = craftingResultCache.get(key);
        if (cached != null)
            return cached.result().isEmpty() ? Optional.empty() : Optional.of(cached.copy());

        var result = processByCraftingUncached(stack, level);
        craftingResultCache.put(key, result.map(AutomaticColoringResult::copy).orElse(AutomaticColoringResult.EMPTY));
        return result;
    }

    private Optional<AutomaticColoringResult> processByCraftingUncached(ItemStack stack, Level level) {
        // 1 Dye + 1 Colorless = 1 Dyed
        var dye = this.variant.dyeItemStack();
        if (dye.isEmpty())
            return Optional.empty();
        var input = craftingInput(2, 1, List.of(stack, dye));
        var result = findAutomaticColoringCraftingResult(input, dye, level, 1);
        if (result.isPresent())
            return Optional.of(new AutomaticColoringResult(result.get(), false));
        // 1 Dye + 8 Colorless = 8 Dyed
        var items = NonNullList.withSize(9, stack);
        items.set(4, dye);
        input = craftingInput(3, 3, items);
        return findAutomaticColoringCraftingResult(input, dye, level, ColoringRecipeParams.AUTOMATIC_BULK_RECIPE_INPUTS)
                .map(output -> new AutomaticColoringResult(output.copyWithCount(1), true));
    }

    public Optional<DyeFluidMixingResult> processForDyeFluidMixing(ItemStack stack, Level level) {
        var input = stack.copy();
        input.setCount(1);
        var coloringInput = new ColoringRecipeWrapper(this.variant.id(), input);
        var coloringRecipe = level.getRecipeManager().<ColoringRecipeWrapper, ColoringRecipe>getRecipeFor(
                CDPRecipes.COLORING.getType(), coloringInput, level);
        if (coloringRecipe.isPresent()) {
            var recipe = coloringRecipe.get();
            return createDyeFluidMixingResult(input, recipe.getRollableResults(), recipe.getDyeFluidAmount(), false);
        }

        var compatResult = CDPIntegrationContributions.getColoringProcessingOutputsByCompat(this.variant, input, level);
        if (compatResult.isPresent()) {
            return createDyeFluidMixingResult(input, compatResult.get(), ColoringRecipeParams.DEFAULT_DYE_FLUID_AMOUNT, false);
        }

        return getAutomaticColoringResult(input, level)
                .flatMap(result -> createDyeFluidMixingResult(input,
                        List.of(new ProcessingOutput(result.result().copy(), 1)),
                        result.bulk() ? ColoringRecipeParams.DEFAULT_DYE_FLUID_AMOUNT : ColoringRecipeParams.DYE_ITEM_FLUID_AMOUNT,
                        result.bulk()));
    }

    private static Optional<DyeFluidMixingResult> createDyeFluidMixingResult(ItemStack input,
            List<ProcessingOutput> outputs, int dyeFluidAmount, boolean automaticBulk) {
        var nonEmptyOutputs = outputs.stream()
                .filter(output -> !output.getStack().isEmpty())
                .toList();
        if (nonEmptyOutputs.isEmpty())
            return Optional.empty();
        if (nonEmptyOutputs.stream()
                .map(ProcessingOutput::getStack)
                .anyMatch(output -> ItemStack.isSameItemSameTags(input, output)))
            return Optional.empty();
        return Optional.of(new DyeFluidMixingResult(nonEmptyOutputs, dyeFluidAmount, automaticBulk));
    }

    private static Optional<ItemStack> findAutomaticColoringCraftingResult(CraftingContainer input, ItemStack dye, Level level,
            int resultCount) {
        for (CraftingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (isIgnoredAutomaticColoringRecipe(recipe))
                continue;
            try {
                if (!recipe.matches(input, level))
                    continue;
                var result = recipe.assemble(input, level.registryAccess());
                if (result != null && !result.isEmpty() && result.getCount() == resultCount && !result.is(dye.getItem()))
                    return Optional.of(result);
            } catch (RuntimeException exception) {
                if (FAILED_AUTOMATIC_COLORING_RECIPES.add(recipe.getId())) {
                    LOGGER.warn("Crafting recipe {} threw while probing an automatic Bulk Coloring input; ignoring that probe",
                            recipe.getId(), exception);
                }
            }
        }
        return Optional.empty();
    }

    private static CraftingContainer craftingInput(int width, int height, List<ItemStack> items) {
        AbstractContainerMenu menu = new AbstractContainerMenu(null, -1) {
            @Override
            public ItemStack quickMoveStack(Player player, int index) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(Player player) {
                return false;
            }
        };
        TransientCraftingContainer input = new TransientCraftingContainer(menu, width, height);
        for (int i = 0; i < items.size(); i++)
            input.setItem(i, items.get(i));
        return input;
    }

    private static boolean isIgnoredAutomaticColoringRecipe(CraftingRecipe recipe) {
        var serializerId = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        return SUPPLEMENTARIES_SUS_CRAFTING.equals(serializerId);
    }

    public void applyColoring(LivingEntity entity, Level level) {
        if (processColoring(entity)) {
            applyColoringImmediately(entity, level);
        }
    }

    public boolean applyContactColoring(ItemEntity entity, Level level) {
        if (level.isClientSide || entity.isRemoved())
            return false;
        var processed = process(entity.getItem(), level);
        if (processed == null)
            return false;
        var stacks = new ArrayList<>(processed);
        if (stacks.isEmpty()) {
            entity.discard();
            return true;
        }
        entity.setItem(stacks.remove(0));
        for (ItemStack additional : stacks) {
            if (additional.isEmpty())
                continue;
            var additionalEntity = new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(), additional.copy());
            additionalEntity.setDeltaMovement(entity.getDeltaMovement());
            level.addFreshEntity(additionalEntity);
        }
        return true;
    }

    public boolean applyContactColoring(LivingEntity entity, Level level) {
        if (level.isClientSide || entity.isRemoved() || !canApplyContactColoring(entity))
            return false;
        return applyColoringImmediately(entity, level);
    }

    private boolean canApplyContactColoring(LivingEntity entity) {
        CompoundTag nbt = PersistentDataHelper.getOrCreate(entity.getPersistentData(), PERSISTENT_DATA_KEY, "ContactColoring");
        var color = this.variant.id().toString();
        if (nbt.contains("Color", Tag.TAG_STRING)
                && nbt.getString("Color").equals(color)
                && nbt.contains("LastProcess", Tag.TAG_INT)
                && entity.tickCount - nbt.getInt("LastProcess") < CONTACT_COLORING_COOLDOWN) {
            return false;
        }
        nbt.putString("Color", color);
        nbt.putInt("LastProcess", entity.tickCount);
        return true;
    }

    private boolean applyColoringImmediately(LivingEntity entity, Level level) {
        boolean changed = false;
        var vanillaColor = this.variant.vanillaColor();
        if (vanillaColor != null) {
            if (entity instanceof Sheep sheep) {
                if (sheep.getColor() != vanillaColor) {
                    sheep.setColor(vanillaColor);
                    changed = true;
                }
            } else if (entity instanceof Shulker shulker) {
                if (!shulker.getVariant().equals(Optional.of(vanillaColor))) {
                    shulker.setVariant(Optional.of(vanillaColor));
                    changed = true;
                }
            } else if (entity instanceof Cat cat) {
                if (cat.getCollarColor() != vanillaColor) {
                    cat.setCollarColor(vanillaColor);
                    changed = true;
                }
            } else if (entity instanceof Wolf wolf) {
                if (wolf.getCollarColor() != vanillaColor) {
                    wolf.setCollarColor(vanillaColor);
                    changed = true;
                }
            }
        }
        for (var slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty())
                continue;
            var result = this.applyColoring(stack, level);
            if (result.isPresent()) {
                var colored = result.get();
                colored.setCount(stack.getCount());
                entity.setItemSlot(slot, colored);
                changed = true;
            }
        }
        return changed;
    }

    private boolean processColoring(LivingEntity entity) {
        CompoundTag nbt = PersistentDataHelper.getOrCreate(entity.getPersistentData(), PERSISTENT_DATA_KEY, "Coloring");
        int sinceLastProcess = 0;
        if (!(nbt.contains("Color", Tag.TAG_STRING) && nbt.getString("Color").equals(this.variant.id().toString()))) {
            nbt.putString("Color", this.variant.id().toString());
            nbt.remove("Time");
        } else if (nbt.contains("LastProcess", Tag.TAG_INT)) {
            int lastProcess = nbt.getInt("LastProcess");
            sinceLastProcess = entity.tickCount - lastProcess - 1;
        }
        nbt.putInt("LastProcess", entity.tickCount);
        int processingTime = AllConfigs.server().kinetics.fanProcessingTime.get();
        if (!nbt.contains("Time", Tag.TAG_INT) || sinceLastProcess < 0) {
            nbt.putInt("Time", processingTime);
            return false;
        }
        int time = nbt.getInt("Time") + sinceLastProcess;
        if (time == 0) {
            nbt.remove("Color");
            nbt.remove("LastProcess");
            nbt.remove("Time");
            return true;
        }
        nbt.putInt("Time", Math.min(processingTime, time - 1));
        return false;
    }

    private Optional<ItemStack> applyColoring(ItemStack stack, Level level) {
        var coloringInput = new ColoringRecipeWrapper(this.variant.id(), stack);
        var coloringRecipe = level.getRecipeManager().<ColoringRecipeWrapper, ColoringRecipe>getRecipeFor(
                CDPRecipes.COLORING.getType(), coloringInput, level);
        if (coloringRecipe.isPresent()) {
            ItemStack result = coloringRecipe.get().assemble(coloringInput, level.registryAccess());
            return Optional.of(result);
        }
        return this.processByCrafting(stack, level);
    }

    public record DyeFluidMixingResult(List<ProcessingOutput> outputs, int dyeFluidAmount, boolean automaticBulk) {
        public DyeFluidMixingResult(List<ProcessingOutput> outputs, int dyeFluidAmount) {
            this(outputs, dyeFluidAmount, false);
        }

        public DyeFluidMixingResult {
            outputs = List.copyOf(outputs);
        }
    }

    private record AutomaticColoringResult(ItemStack result, boolean bulk) {
        private static final AutomaticColoringResult EMPTY = new AutomaticColoringResult(ItemStack.EMPTY, false);

        private AutomaticColoringResult copy() {
            return result.isEmpty() ? EMPTY : new AutomaticColoringResult(result.copy(), bulk);
        }
    }
}
