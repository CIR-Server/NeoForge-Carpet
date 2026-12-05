package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.CreatePlayerInteraction;
import neoforge_carpet.player.CreatePlayerMotion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.Map;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.entity.Carriage$DimensionalCarriageEntity", remap = false)
abstract class CreateCarriageAlignmentMixin {
    @Inject(method = "alignEntity", at = @At("HEAD"), require = 1)
    private void neoforgeCarpet$saveDeckPositions(@Coerce Entity carriage, CallbackInfo ci,
                                                  @Share("deckPositions") LocalRef<Map<CarpetPlayer, Vec3>> deckPositions,
                                                  @Share("oldAnchor") LocalRef<Vec3> oldAnchor) {
        if (!(carriage.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !(carriage instanceof CreateContraptionMotionAccess movement)) {
            return;
        }
        for (var entry : movement.neoforgeCarpet$deckContacts().entrySet()) {
            if (!(entry.getKey() instanceof CarpetPlayer bot) || !bot.isAlive() || bot.level() != level
                    || level.tickRateManager().isEntityFrozen(bot) || !movement.neoforgeCarpet$canCollideWith(bot)
                    || !carriage.getBoundingBox().inflate(2).intersects(bot.getBoundingBox())
                    || !neoforgeCarpet$confirmDeckContact(carriage, movement, bot, entry.getValue().intValue())) {
                continue;
            }
            if (deckPositions.get() == null) {
                deckPositions.set(new IdentityHashMap<>());
                oldAnchor.set(carriage.position());
            }
            deckPositions.get().put(bot, movement.neoforgeCarpet$toLocal(bot.position(), 1));
        }
    }

    @Unique
    private static boolean neoforgeCarpet$confirmDeckContact(Entity carriage, CreateContraptionMotionAccess movement,
                                                               CarpetPlayer bot, int contactAge) {
        Vec3 velocity = bot.getDeltaMovement();
        double gravity = bot.getAttributeValue(Attributes.GRAVITY);
        if (contactAge == 0) {
            if (bot.onGround() && velocity.y <= 0.05) {
                return true;
            }
            // Create can register a fresh contact after the bot has already been marked airborne.
            // Restore the footing only when the deck is still under its feet and it is not jumping.
            return velocity.y <= 0.05 && velocity.y >= -gravity
                    && neoforgeCarpet$snapToDeckFloor(carriage, movement, bot, velocity, gravity);
        }
        if (contactAge != 1 || bot.onGround() || velocity.y > 0 || velocity.y < -gravity) {
            return false;
        }
        return neoforgeCarpet$snapToDeckFloor(carriage, movement, bot, velocity, gravity);
    }

    @Unique
    private static boolean neoforgeCarpet$snapToDeckFloor(Entity carriage, CreateContraptionMotionAccess movement,
                                                            CarpetPlayer bot, Vec3 velocity, double gravity) {
        // On a shallow descent the deck can drop just beyond the collider's ground contact.
        // Confirm the surface under the feet before restoring the contact for the next frame.
        Vec3 feet = bot.position();
        var floor = CreatePlayerInteraction.deckFloor(carriage, feet, gravity);
        if (floor.isEmpty()) {
            return false;
        }
        Vec3 lift = new Vec3(0, floor.getAsDouble() - feet.y, 0);
        Vec3 allowed = CreateContraptionCollisionAccess.neoforgeCarpet$clipMovement(lift, bot);
        if (Math.abs(allowed.y - lift.y) > 1.0E-7) {
            return false;
        }

        bot.setPos(feet.add(allowed));
        bot.setOnGround(true);
        bot.setDeltaMovement(velocity.multiply(1, 0, 1));
        bot.resetFallDistance();
        movement.neoforgeCarpet$registerColliding(bot);
        return true;
    }

    @Inject(method = "alignEntity", at = @At("RETURN"), require = 1)
    private void neoforgeCarpet$transportStandingBots(@Coerce Entity carriage, CallbackInfo ci,
                                                       @Share("deckPositions") LocalRef<Map<CarpetPlayer, Vec3>> deckPositions,
                                                       @Share("oldAnchor") LocalRef<Vec3> oldAnchor) {
        if (deckPositions.get() == null || !(carriage instanceof CreateContraptionMotionAccess movement)) {
            return;
        }
        Vec3 translation = carriage.position().subtract(oldAnchor.get());
        for (var entry : deckPositions.get().entrySet()) {
            CarpetPlayer bot = entry.getKey();
            Vec3 before = bot.position();
            Vec3 step = movement.neoforgeCarpet$toGlobal(entry.getValue(), 1).subtract(before);
            double turnDistance = step.subtract(translation).horizontalDistanceSqr();
            double width = bot.getBbWidth();
            // Let Create resolve the next contact when a turn or drop moves the footing too far.
            if (!Double.isFinite(step.lengthSqr()) || Math.abs(step.y) > bot.maxUpStep()
                    || turnDistance > width * width || !carriage.getBoundingBox().inflate(2).intersects(bot.getBoundingBox())) {
                movement.neoforgeCarpet$deckContacts().remove(bot);
                bot.forgetCreateDeck();
                continue;
            }
            boolean moved = step.lengthSqr() >= 1.0E-12;
            if (moved) {
                Vec3 clipped = CreateContraptionCollisionAccess.neoforgeCarpet$clipMovement(step, bot);
                bot.setPos(before.add(clipped));
            }
            CreatePlayerMotion.syncDeck(bot, carriage, movement.neoforgeCarpet$toLocal(bot.position(), 1),
                    before.x - bot.xo, before.z - bot.zo, moved);
        }
    }
}
