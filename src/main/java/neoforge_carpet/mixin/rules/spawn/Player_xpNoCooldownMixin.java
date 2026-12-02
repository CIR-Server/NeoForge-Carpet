// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * xpNoCooldown (player side): {@code Player.aiStep} collects the entities it touched and handles
 * them after the loop; XP orbs are handled immediately instead so the next orb is picked up in the
 * same tick.
 */
@Mixin(Player.class)
public abstract class Player_xpNoCooldownMixin {
    @Shadow
    protected abstract void touch(Entity entity);

    @Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "java/util/List.add(Ljava/lang/Object;)Z"))
    public boolean carpet$processXpOrbCollisions(List<Entity> entities, Object entity) {
        if (CarpetSettings.xpNoCooldown.value()) {
            this.touch((Entity) entity);
            return true;
        }
        return entities.add((Entity) entity);
    }
}
