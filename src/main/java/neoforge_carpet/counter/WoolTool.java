// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.counter;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.commands.BlockInfoLite;
import neoforge_carpet.rules.commands.CommandRules;
import neoforge_carpet.rules.commands.SpawnReporterLite;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;

import static java.util.Map.entry;

/**
 * Carpet's colored wool/carpet shortcuts.
 *
 * <ul>
 *     <li>brown - distance measurement (reuses the {@code /distance} command);</li>
 *     <li>green - print the hopper counter of the wool below;</li>
 *     <li>red - reset that counter;</li>
 *     <li>gray - block info at the position above the carpet;</li>
 *     <li>pink - read-only local spawn report for the position;</li>
 *     <li>black - mobcaps (tracking may take over through {@link CommandRules#trackingToggle}).</li>
 * </ul>
 *
 * <p>The action is triggered from vanilla's carpet placement path
 * ({@code WoolCarpetBlock.getStateForPlacement}); only real server-side placements by a
 * player are handled. Fake players are players in that path, matching upstream Carpet,
 * so their placement behaves exactly like a real player's.</p>
 */
public final class WoolTool {
    private static final Map<Block, DyeColor> WOOL_BLOCK_TO_DYE = Map.ofEntries(
            entry(Blocks.WHITE_WOOL, DyeColor.WHITE),
            entry(Blocks.ORANGE_WOOL, DyeColor.ORANGE),
            entry(Blocks.MAGENTA_WOOL, DyeColor.MAGENTA),
            entry(Blocks.LIGHT_BLUE_WOOL, DyeColor.LIGHT_BLUE),
            entry(Blocks.YELLOW_WOOL, DyeColor.YELLOW),
            entry(Blocks.LIME_WOOL, DyeColor.LIME),
            entry(Blocks.PINK_WOOL, DyeColor.PINK),
            entry(Blocks.GRAY_WOOL, DyeColor.GRAY),
            entry(Blocks.LIGHT_GRAY_WOOL, DyeColor.LIGHT_GRAY),
            entry(Blocks.CYAN_WOOL, DyeColor.CYAN),
            entry(Blocks.PURPLE_WOOL, DyeColor.PURPLE),
            entry(Blocks.BLUE_WOOL, DyeColor.BLUE),
            entry(Blocks.BROWN_WOOL, DyeColor.BROWN),
            entry(Blocks.GREEN_WOOL, DyeColor.GREEN),
            entry(Blocks.RED_WOOL, DyeColor.RED),
            entry(Blocks.BLACK_WOOL, DyeColor.BLACK)
    );

    private WoolTool() {
    }

    /** Entry point from the carpet placement mixin (upstream {@code carpetPlacedAction}). */
    public static void carpetPlacedAction(DyeColor color, Player placer, BlockPos pos, ServerLevel level) {
        if (!CarpetSettings.carpets.value()) {
            return;
        }
        if (!(placer instanceof ServerPlayer player)) {
            return;
        }
        CommandSourceStack source = player.createCommandSourceStack();
        CarpetLanguage language = CarpetLanguage.forPlayer(player);
        switch (color) {
            case PINK -> {
                if (CarpetSettings.permits(source, CarpetSettings.commandSpawn.value())) {
                    send(player, SpawnReporterLite.report(pos, level, language));
                }
            }
            case BLACK -> {
                if (CarpetSettings.permits(source, CarpetSettings.commandSpawn.value())
                        && !CommandRules.trackingToggle(player, level, pos)) {
                    send(player, SpawnReporterLite.mobcaps(level, language));
                }
            }
            case BROWN -> {
                if (CarpetSettings.permits(source, CarpetSettings.commandDistance.value())) {
                    measureDistance(player, pos);
                }
            }
            case GRAY -> {
                if (CarpetSettings.permits(source, CarpetSettings.commandInfo.value())) {
                    send(player, BlockInfoLite.blockInfo(pos.below(), level, language));
                }
            }
            case GREEN -> {
                if (CarpetSettings.hopperCounters.value()) {
                    DyeColor under = getWoolColorAtPosition(level, pos.below());
                    if (under != null) {
                        send(player, HopperCounter.getCounter(under).format(level.getServer(), false, language));
                    }
                }
            }
            case RED -> {
                if (CarpetSettings.hopperCounters.value()) {
                    DyeColor under = getWoolColorAtPosition(level, pos.below());
                    if (under != null) {
                        HopperCounter.getCounter(under).reset(level.getServer());
                        send(player, List.of(language.text("commands.carpet.counter_reset", under.getName())));
                    }
                }
            }
            default -> {
            }
        }
    }

    /**
     * Grey/brown shortcut distance reuse: dispatch the existing {@code /distance} command
     * (shift sets a new start point, otherwise the carpet position is the end point).
     */
    private static void measureDistance(ServerPlayer player, BlockPos pos) {
        String mode = player.isShiftKeyDown() ? "from" : "to";
        String command = String.format(java.util.Locale.ROOT, "distance %s %d %d %d",
                mode, pos.getX(), pos.getY(), pos.getZ());
        player.createCommandSourceStack().getServer().getCommands()
                .performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    private static void send(ServerPlayer player, List<Component> lines) {
        for (Component line : lines) {
            player.sendSystemMessage(line);
        }
    }

    /** Gets the colour of wool at the position, for hoppers to pick their counter. */
    public static DyeColor getWoolColorAtPosition(Level level, BlockPos pos) {
        return WOOL_BLOCK_TO_DYE.get(level.getBlockState(pos).getBlock());
    }
}
