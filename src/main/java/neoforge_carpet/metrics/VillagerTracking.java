package neoforge_carpet.metrics;

import neoforge_carpet.mixin.diagnostics.EntityNameDataAccess;
import neoforge_carpet.script.utils.ShapeDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

// Villager state and particle diagnostics from Carpet. Labels are sent as temporary vanilla entity data.
public final class VillagerTracking {
    private static final EnumSet<Aspect> ACTIVE = EnumSet.noneOf(Aspect.class);
    private static MinecraftServer server;

    private VillagerTracking() {
    }

    public enum Aspect {
        BREEDING("breeding"), IRON_GOLEM_SPAWNING("iron_golem_spawning");

        private final String commandName;

        Aspect(String commandName) {
            this.commandName = commandName;
        }

        public String commandName() {
            return commandName;
        }
    }

    public static void start(MinecraftServer runningServer, Aspect aspect) {
        if (server != runningServer) {
            ACTIVE.clear();
            server = runningServer;
        }
        ACTIVE.add(aspect);
    }

    public static boolean active(Villager villager, Aspect aspect) {
        return server != null && ACTIVE.contains(aspect)
                && villager.level() instanceof ServerLevel level && level.getServer() == server;
    }

    public static boolean shouldUpdate(Villager villager) {
        return server != null && villager.tickCount % 20 == 0
                && villager.level() instanceof ServerLevel level && level.getServer() == server;
    }

    public static void update(Villager villager, int foodPoints) {
        MutableComponent label = Component.empty();
        var brain = villager.getBrain();
        if (ACTIVE.contains(Aspect.BREEDING)) {
            boolean hasBed = brain.hasMemoryValue(MemoryModuleType.HOME);
            int meals = foodPoints / 12;
            int age = villager.getAge();
            label.append(mark("☖ ", hasBed, ChatFormatting.YELLOW))
                    .append(mark("♨ " + meals + " ", meals > 0, ChatFormatting.YELLOW))
                    .append(mark("♡ " + age, age == 0, ChatFormatting.GREEN));
        }
        if (ACTIVE.contains(Aspect.IRON_GOLEM_SPAWNING)) {
            if (!label.getSiblings().isEmpty()) {
                label.append("  ·  ");
            }
            long now = villager.level().getGameTime();
            boolean slept = brain.getMemory(MemoryModuleType.LAST_SLEPT)
                    .filter(lastSleep -> now - lastSleep < 24000L).isPresent();
            boolean panicked = brain.isActive(Activity.PANIC);
            long cooldown = brain.hasMemoryValue(MemoryModuleType.GOLEM_DETECTED_RECENTLY)
                    ? brain.getTimeUntilExpiry(MemoryModuleType.GOLEM_DETECTED_RECENTLY) : 0L;
            label.append(mark("☽ ", slept, ChatFormatting.YELLOW))
                    .append(mark("☣ ", panicked, ChatFormatting.GREEN))
                    .append(Component.literal(cooldown == Long.MAX_VALUE ? "∞" : Long.toString(cooldown))
                            .withStyle(cooldown > 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
        }
        sendLabel(villager, label, true);
    }

    public static void clear(MinecraftServer runningServer) {
        if (server != runningServer) {
            return;
        }
        reset(runningServer);
        for (ServerLevel level : runningServer.getAllLevels()) {
            for (Villager villager : level.getEntities(EntityType.VILLAGER, entity -> true)) {
                sendLabel(villager, villager.getCustomName(), villager.isCustomNameVisible());
            }
        }
    }

    public static void reset(MinecraftServer stoppedServer) {
        if (server == stoppedServer) {
            ACTIVE.clear();
            server = null;
        }
    }

    public static boolean inspectHome(Villager villager, ServerPlayer player, Item item) {
        ServerLevel level = player.serverLevel();
        if (item == Items.EMERALD) {
            var home = villager.getBrain().getMemory(MemoryModuleType.HOME);
            if (home.isPresent() && home.get().dimension() == level.dimension()) {
                Vec3 from = villager.position().add(0, 0.5, 0);
                Vec3 to = Vec3.atCenterOf(home.get().pos());
                double distance = from.distanceTo(to);
                ShapeDispatcher.drawParticleLine(List.of(player), ParticleTypes.HAPPY_VILLAGER,
                        from, to, Math.max(0.5, distance / 64.0));
            } else {
                markPosition(player, barrier(), villager.position().add(0, villager.getEyeHeight() + 1, 0));
            }
            return true;
        }
        if (!(item instanceof BedItem)) {
            return false;
        }

        level.getPoiManager().getInRange(type -> type.is(PoiTypes.HOME), villager.blockPosition(),
                48, PoiManager.Occupancy.ANY).forEach(poi -> {
            ParticleOptions marker;
            if (!poi.hasSpace()) {
                marker = ParticleTypes.HAPPY_VILLAGER;
            } else {
                var path = villager.getNavigation().createPath(poi.getPos(), poi.getPoiType().value().validRange());
                marker = path != null && path.canReach() ? ParticleTypes.END_ROD : barrier();
            }
            markPosition(player, marker, Vec3.atCenterOf(poi.getPos()).add(0, 1, 0));
        });
        return true;
    }

    public static void golemAttempt(ServerLevel level, Villager villager) {
        level.sendParticles(barrier(), villager.getX(), villager.getY() + 3, villager.getZ(),
                1, 0.1, 0.1, 0.1, 0.0);
    }

    private static MutableComponent mark(String text, boolean active, ChatFormatting color) {
        return Component.literal(text).withStyle(active ? color : ChatFormatting.WHITE);
    }

    private static void markPosition(ServerPlayer viewer, ParticleOptions particle, Vec3 pos) {
        viewer.serverLevel().sendParticles(viewer, particle, true, pos.x, pos.y, pos.z,
                1, 0.0, 0.0, 0.0, 0.0);
    }

    private static BlockParticleOption barrier() {
        return new BlockParticleOption(ParticleTypes.BLOCK_MARKER, Blocks.BARRIER.defaultBlockState());
    }

    private static void sendLabel(Villager villager, Component label, boolean visible) {
        var values = List.of(DataValue.create(EntityNameDataAccess.neoforgeCarpet$customName(), Optional.ofNullable(label)),
                DataValue.create(EntityNameDataAccess.neoforgeCarpet$customNameVisible(), visible));
        ((ServerLevel) villager.level()).getChunkSource().broadcast(villager,
                new ClientboundSetEntityDataPacket(villager.getId(), values));
    }
}
