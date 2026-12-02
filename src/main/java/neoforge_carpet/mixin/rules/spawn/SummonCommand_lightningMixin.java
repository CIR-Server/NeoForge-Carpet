// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.SummonCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * summonNaturalLightning: {@code /summon lightning_bolt} rolls the same skeleton-horse-trap chance as
 * natural lightning, so command-summoned lightning behaves like a thunderstorm strike.
 */
@Mixin(SummonCommand.class)
public class SummonCommand_lightningMixin {
    @Redirect(method = "createEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;blockPosition()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos carpet$addRiders(Entity entity) {
        if (CarpetSettings.summonNaturalLightning.value()
                && entity instanceof LightningBolt
                && !entity.getCommandSenderWorld().isClientSide) {
            ServerLevel level = (ServerLevel) entity.getCommandSenderWorld();
            DifficultyInstance difficulty = level.getCurrentDifficultyAt(entity.blockPosition());
            boolean spawnTrap = level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                    && level.random.nextDouble() < (double) difficulty.getEffectiveDifficulty() * 0.01D;
            if (spawnTrap) {
                SkeletonHorse horse = EntityType.SKELETON_HORSE.create(level);
                horse.setTrap(true);
                horse.setAge(0);
                horse.setPos(entity.getX(), entity.getY(), entity.getZ());
                level.addFreshEntity(horse);
            }
        }
        return entity.blockPosition();
    }
}
