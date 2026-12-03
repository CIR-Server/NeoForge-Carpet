package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.CreatePlayerMotion;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.Map;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
abstract class CreateContraptionColliderMixin {
    @Unique
    private static final ResourceLocation neoforgeCarpet$carriageType =
            ResourceLocation.fromNamespaceAndPath("create", "carriage_contraption");

    @Shadow
    static Vec3 collide(Vec3 motion, Entity entity) {
        throw new AssertionError();
    }

    @Inject(method = "collideEntities", at = @At("HEAD"), require = 1)
    private static void neoforgeCarpet$carryStandingPlayers(@Coerce Entity carriage, CallbackInfo ci,
                                                            @Share("carriedBots") LocalRef<Map<Entity, Vec3>> carried) {
        if (carriage.level().isClientSide() || !(carriage instanceof CreateContraptionMotionAccess movement)
                || !neoforgeCarpet$carriageType.equals(BuiltInRegistries.ENTITY_TYPE.getKey(carriage.getType()))) {
            return;
        }
        // A turn can move a narrow deck outside the previous contact before Create's surface solver runs.
        for (var contact : movement.neoforgeCarpet$deckContacts().entrySet()) {
            if (!(contact.getKey() instanceof CarpetPlayer bot) || contact.getValue().intValue() > 1
                    || !bot.isAlive() || bot.level() != carriage.level() || bot.isPassenger()
                    || bot.getDeltaMovement().y > 0.05 || !movement.neoforgeCarpet$canCollideWith(bot)) {
                continue;
            }

            Vec3 motion = movement.neoforgeCarpet$contactPointMotion(bot.position()).multiply(1, 0, 1);
            if (motion.lengthSqr() < 1.0E-12) {
                continue;
            }
            Vec3 clipped = collide(motion, bot);
            Vec3 displacement = clipped.multiply(1, 0, 1);
            bot.setPos(bot.position().add(displacement));
            if (carried.get() == null) {
                carried.set(new IdentityHashMap<>());
            }
            carried.get().put(bot, displacement);
        }
    }

    @ModifyExpressionValue(method = "collideEntities", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;subtract(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", ordinal = 1))
    private static Vec3 neoforgeCarpet$solveInCurrentFrame(Vec3 motion, @Local(ordinal = 0) Entity entity,
                                                         @Share("carriedBots") LocalRef<Map<Entity, Vec3>> carried) {
        return carried.get() != null && carried.get().containsKey(entity) ? entity.getDeltaMovement() : motion;
    }

    @ModifyExpressionValue(method = "collideEntities", require = 1,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;getContactPointMotion(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 neoforgeCarpet$skipAppliedContactMotion(Vec3 motion, @Local(ordinal = 0) Entity entity,
                                                               @Share("carriedBots") LocalRef<Map<Entity, Vec3>> carried) {
        return carried.get() != null && carried.get().containsKey(entity) ? motion.multiply(0, 1, 0) : motion;
    }

    @Redirect(method = "getPlayerType", at = @At(value = "CONSTANT",
            args = "classValue=net.minecraft.world.entity.player.Player"), require = 1)
    private static boolean neoforgeCarpet$solveServerCollision(Object entity, Class<?> type) {
        return entity instanceof Player && !(entity instanceof CarpetPlayer);
    }

    @WrapOperation(method = "collideEntities", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setPos(DDD)V", ordinal = 1))
    private static void neoforgeCarpet$syncCarriedPlayer(Entity entity, double x, double y, double z,
                                                       Operation<Void> original,
                                                       @Share("carriedBots") LocalRef<Map<Entity, Vec3>> carried) {
        if (!(entity instanceof CarpetPlayer bot)) {
            original.call(entity, x, y, z);
            return;
        }
        double beforeX = bot.getX();
        double beforeZ = bot.getZ();
        original.call(bot, x, y, z);
        Vec3 displacement = carried.get() == null ? null : carried.get().get(bot);
        if (displacement != null) {
            CreatePlayerMotion.syncLimbSwing(bot, beforeX - bot.xo - displacement.x, beforeZ - bot.zo - displacement.z);
        } else if (bot.getX() != beforeX || bot.getZ() != beforeZ) {
            CreatePlayerMotion.syncLimbSwing(bot, beforeX - bot.xo, beforeZ - bot.zo);
        }
    }
}
