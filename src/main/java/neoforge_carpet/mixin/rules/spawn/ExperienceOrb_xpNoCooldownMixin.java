// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * xpNoCooldown (orb side): an orb with a count larger than 1 hands over its whole stack on touch
 * instead of waiting for the vanilla pickup cooldown, which is what limits XP throughput.
 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrb_xpNoCooldownMixin extends Entity {
    @Shadow
    private int count;

    @Shadow
    private int value;

    public ExperienceOrb_xpNoCooldownMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Shadow
    protected abstract int repairPlayerItems(ServerPlayer player, int amount);

    @Inject(method = "playerTouch", at = @At("HEAD"))
    private void carpet$addXP(Player player, CallbackInfo ci) {
        if (CarpetSettings.xpNoCooldown.value() && !this.level().isClientSide) {
            player.takeXpDelay = 0;
            // Reduce the count to 1 and let vanilla deal with the remainder.
            while (this.count > 1) {
                int remainder = this.repairPlayerItems((ServerPlayer) player, this.value);
                if (remainder > 0) {
                    player.giveExperiencePoints(remainder);
                }
                this.count--;
            }
        }
    }
}
