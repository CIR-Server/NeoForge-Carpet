// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.commands;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.script.utils.Colors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only port of Carpet's {@code BlockInfo} used by {@code /info block} and the
 * gray carpet shortcut. Output keeps the meaning of the upstream report; every line
 * goes through a language key.
 */
public final class BlockInfoLite {
    private BlockInfoLite() {
    }

    public static List<Component> blockInfo(BlockPos pos, ServerLevel level, CarpetLanguage language) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        StringBuilder meta = new StringBuilder();
        for (Property<?> property : state.getProperties()) {
            meta.append(", ").append(property.getName()).append('=').append(state.getValue(property));
        }
        Registry<Block> blocks = level.registryAccess().registryOrThrow(Registries.BLOCK);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.empty());
        lines.add(language.text("commands.info.block.separator"));
        lines.add(language.text("commands.info.block.title",
                String.valueOf(blocks.getKey(block)), meta.toString(), String.valueOf(blocks.getId(block))));
        lines.add(language.text("commands.info.block.map_colour",
                String.valueOf(Colors.mapColourName.get(state.getMapColor(level, pos)))));
        lines.add(language.text("commands.info.block.sound_type",
                String.valueOf(Colors.soundName.get(state.getSoundType()))));
        lines.add(Component.empty());
        lines.add(language.text("commands.info.block.full_block",
                Boolean.toString(state.isCollisionShapeFullBlock(level, pos))));
        lines.add(language.text("commands.info.block.normal_cube",
                Boolean.toString(state.isRedstoneConductor(level, pos))));
        lines.add(language.text("commands.info.block.liquid",
                Boolean.toString(state.is(Blocks.WATER) || state.is(Blocks.LAVA))));
        lines.add(Component.empty());
        lines.add(language.text("commands.info.block.light",
                Integer.toString(Math.max(level.getBrightness(LightLayer.BLOCK, pos),
                        level.getBrightness(LightLayer.SKY, pos))),
                Integer.toString(Math.max(level.getBrightness(LightLayer.BLOCK, pos.above()),
                        level.getBrightness(LightLayer.SKY, pos.above())))));
        lines.add(language.text("commands.info.block.brightness",
                String.format(java.util.Locale.ROOT, "%.2f", level.getLightLevelDependentMagicValue(pos)),
                String.format(java.util.Locale.ROOT, "%.2f", level.getLightLevelDependentMagicValue(pos.above()))));
        lines.add(language.text("commands.info.block.opaque", Boolean.toString(state.isSolid())));
        lines.add(Component.empty());
        lines.add(language.text("commands.info.block.suffocating",
                Boolean.toString(state.isSuffocating(level, pos))));
        lines.add(language.text("commands.info.block.movement_land",
                Boolean.toString(!state.isPathfindable(PathComputationType.LAND))));
        lines.add(language.text("commands.info.block.movement_air",
                Boolean.toString(!state.isPathfindable(PathComputationType.AIR))));
        lines.add(language.text("commands.info.block.movement_liquid",
                Boolean.toString(!state.isPathfindable(PathComputationType.WATER))));
        lines.add(language.text("commands.info.block.can_burn", Boolean.toString(state.ignitedByLava())));
        lines.add(language.text("commands.info.block.hardness",
                String.format(java.util.Locale.ROOT, "%.2f", state.getDestroySpeed(level, pos))));
        lines.add(language.text("commands.info.block.blast_resistance",
                String.format(java.util.Locale.ROOT, "%.2f", block.getExplosionResistance())));
        lines.add(language.text("commands.info.block.ticks_randomly", Boolean.toString(state.isRandomlyTicking())));
        lines.add(Component.empty());
        lines.add(language.text("commands.info.block.can_provide_power", Boolean.toString(state.isSignalSource())));
        lines.add(language.text("commands.info.block.strong_power",
                Integer.toString(level.getDirectSignalTo(pos))));
        lines.add(language.text("commands.info.block.redstone_power",
                Integer.toString(level.getBestNeighborSignal(pos))));
        lines.add(Component.empty());
        lines.add(wanderChances(pos.above(), level, language));

        return lines;
    }

    /** Carpet's {@code wander_chances}: samples where a piglin could wander from above. */
    private static Component wanderChances(BlockPos pos, ServerLevel level, CarpetLanguage language) {
        PathfinderMob creature = new ZombifiedPiglin(EntityType.ZOMBIFIED_PIGLIN, level);
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        creature.moveTo(pos, 0.0F, 0.0F);
        RandomStrollGoal wander = new RandomStrollGoal(creature, 0.8D);
        int success = 0;
        for (int i = 0; i < 1000; i++) {
            Vec3 target = DefaultRandomPos.getPos(creature, 10, 7);
            if (target == null) {
                continue;
            }
            success++;
        }
        long totalTicks = 0;
        for (int trial = 0; trial < 1000; trial++) {
            int ticks;
            for (ticks = 1; ticks < 30 * 20 * 60; ticks++) {
                if (wander.canUse()) {
                    break;
                }
            }
            totalTicks += 3L * ticks;
        }
        creature.discard();
        long totalSeconds = totalTicks / 1000 / 20;
        return language.text("commands.info.block.wander",
                String.format(java.util.Locale.ROOT, "%.1f", 100.0F * success / 1000),
                totalSeconds > 5000 ? language.string("commands.info.block.infinity")
                        : language.string("commands.info.block.seconds", Long.toString(totalSeconds)));
    }
}
