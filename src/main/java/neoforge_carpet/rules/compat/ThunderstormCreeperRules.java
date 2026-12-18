package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Charged creeper drops, thunderstorm spawning and natural-lightning targeting. */
public final class ThunderstormCreeperRules {
    private static final double LIGHTNING_PLAYER_RANGE = 64.0D;
    private static final double CREEPER_PLAYER_RANGE = 16.0D;
    private static final float LIGHTNING_CHANCE = 0.30F;

    private ThunderstormCreeperRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ThunderstormCreeperRules::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(ThunderstormCreeperRules::onPlayerDrops);
    }

    private static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CarpetSettings.playerHeadDrop.value()
                || !(event.getSource().getDirectEntity() instanceof Creeper creeper)
                || !creeper.isPowered() || !event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
            return;
        }

        // Each victim contributes one head without consuming the vanilla mob skull allowance.
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(player.getGameProfile()));
        ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), head);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!CarpetSettings.thunderstormCreeperSpawn.value()
                || event.getSpawnType() != MobSpawnType.NATURAL
                || !(event.getEntity() instanceof Creeper creeper)
                || !(event.getLevel().getLevel() instanceof ServerLevel level)
                || !level.isThundering()
                || creeper.getRandom().nextInt(4) != 0) {
            return;
        }
        setPowered(creeper);
    }

    /** Called only for the weather strike chosen by ServerLevel.tickChunk. */
    public static BlockPos naturalStrikeTarget(ServerLevel level, BlockPos original) {
        if (!CarpetSettings.thunderstormCreeperLightning.value()
                || !level.isThundering() || !level.isRainingAt(original)
                || level.getBlockState(original.below()).is(Blocks.LIGHTNING_ROD)
                || level.random.nextFloat() >= LIGHTNING_CHANCE) {
            return original;
        }
        for (Player player : level.players()) {
            if (!player.isAlive() || player.isSpectator()
                    || player.distanceToSqr(original.getBottomCenter()) > LIGHTNING_PLAYER_RANGE * LIGHTNING_PLAYER_RANGE) {
                continue;
            }
            for (Creeper creeper : level.getEntitiesOfClass(Creeper.class,
                    player.getBoundingBox().inflate(CREEPER_PLAYER_RANGE))) {
                BlockPos target = creeper.blockPosition();
                if (creeper.isAlive() && !creeper.isPowered()
                        && player.distanceToSqr(creeper) <= CREEPER_PLAYER_RANGE * CREEPER_PLAYER_RANGE
                        && level.isRainingAt(target) && level.canSeeSky(target.above())) {
                    return target;
                }
            }
        }
        return original;
    }

    private static void setPowered(Creeper creeper) {
        creeper.getEntityData().set(
                neoforge_carpet.mixin.compat.CreeperAccessor.neoforgeCarpet$poweredAccessor(), true);
    }
}
