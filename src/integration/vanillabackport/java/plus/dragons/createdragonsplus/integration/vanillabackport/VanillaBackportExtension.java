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

package plus.dragons.createdragonsplus.integration.vanillabackport;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent;
import plus.dragons.createdragonsplus.common.CDPCommon;
import plus.dragons.createdragonsplus.integration.CDPIntegrationContributions;

@Mod.EventBusSubscriber(modid = CDPCommon.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class VanillaBackportExtension {
    private static final String MOD_ID = "vanillabackport";
    private static final List<String> STAGES = List.of("", "exposed_", "weathered_", "oxidized_");

    @SubscribeEvent
    public static void construct(FMLConstructModEvent event) {
        if (ModList.get().isLoaded(MOD_ID))
            CDPIntegrationContributions.registerCopperCompat(VanillaBackportExtension::gather);
    }

    private static void gather(BiConsumer<Block, Block> waxing, BiConsumer<Block, Block> oxidation) {
        var common = ConfigTracker.INSTANCE.fileMap().get(MOD_ID + "-common.toml");
        if (common == null || common.getConfigData() == null)
            return;
        var config = common.getConfigData();
        if (config.getOrElse("Tricky Trials.copper_blockset", true)) {
            for (var name : List.of("chiseled_copper", "copper_bulb", "copper_door", "copper_grate", "copper_trapdoor"))
                addFamily(name, waxing, oxidation);
        }
        for (var name : List.of("copper_chest", "copper_golem_statue", "copper_lantern", "copper_bars", "copper_chain"))
            addFamily(name, waxing, oxidation);
        if (config.getOrElse("Copper Age.has_weathering_lightning_rods", false))
            addFamily("lightning_rod", waxing, oxidation);
    }

    private static void addFamily(String name, BiConsumer<Block, Block> waxing, BiConsumer<Block, Block> oxidation) {
        Block previous = Blocks.AIR;
        for (var stage : STAGES) {
            var bare = BuiltInRegistries.BLOCK.get(new ResourceLocation("minecraft", stage + name));
            var coated = BuiltInRegistries.BLOCK.get(new ResourceLocation("minecraft", "waxed_" + stage + name));
            if (bare != Blocks.AIR) {
                if (coated != Blocks.AIR)
                    waxing.accept(bare, coated);
                if (previous != Blocks.AIR)
                    oxidation.accept(previous, bare);
            }
            previous = bare;
        }
    }
}
