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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
abstract class CreateContraptionColliderMixin {
    @Unique
    private static final ResourceLocation neoforgeCarpet$carriageType =
            ResourceLocation.fromNamespaceAndPath("create", "carriage_contraption");

    @Inject(method = "collideEntities", at = @At("HEAD"), require = 1)
    private static void neoforgeCarpet$findCarriage(@Coerce Entity entity, CallbackInfo ci,
                                                    @Share("carriage") LocalRef<CreateContraptionMotionAccess> carriage) {
        if (!entity.level().isClientSide() && entity instanceof CreateContraptionMotionAccess movement
                && neoforgeCarpet$carriageType.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
            carriage.set(movement);
        }
    }

    @Inject(method = "collideEntities", require = 1,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/ContraptionCollider;getWorldToLocalTranslation(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lcom/simibubi/create/foundation/collision/Matrix3d;F)Lnet/minecraft/world/phys/Vec3;"))
    private static void neoforgeCarpet$solveInDeckFrame(CallbackInfo ci, @Local(ordinal = 0) Entity entity,
                                                       @Local(ordinal = 1) LocalRef<Vec3> contraptionMotion,
                                                       @Share("carriage") LocalRef<CreateContraptionMotionAccess> carriage,
                                                       @Share("railMotion") LocalRef<Vec3> railMotion) {
        if (carriage.get() == null) {
            return;
        }
        if (railMotion.get() == null) {
            railMotion.set(contraptionMotion.get());
        }
        // The train already transported its standing bots when this pose was published.
        var contact = entity instanceof CarpetPlayer ? carriage.get().neoforgeCarpet$deckContacts().get(entity) : null;
        boolean onDeck = contact != null && contact.intValue() <= 1 && entity.getDeltaMovement().y <= 0.05;
        contraptionMotion.set(onDeck ? Vec3.ZERO : railMotion.get());
    }

    @Inject(method = "collideEntities", require = 1,
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;registerColliding(Lnet/minecraft/world/entity/Entity;)V"))
    private static void neoforgeCarpet$rememberDeck(@Coerce Entity carrier, CallbackInfo ci,
                                                    @Local(ordinal = 0) Entity entity,
                                                    @Share("carriage") LocalRef<CreateContraptionMotionAccess> carriage) {
        if (carriage.get() != null && entity instanceof CarpetPlayer bot) {
            bot.rememberCreateDeck(carrier);
        }
    }

    @ModifyExpressionValue(method = "collideEntities", require = 1,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;getContactPointMotion(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 neoforgeCarpet$carryOnlyWhenTrainMoves(Vec3 motion, @Local(ordinal = 0) Entity entity,
                                                              @Share("carriage") LocalRef<CreateContraptionMotionAccess> carriage) {
        return carriage.get() != null && entity instanceof CarpetPlayer ? Vec3.ZERO : motion;
    }

    @Redirect(method = "getPlayerType", at = @At(value = "CONSTANT",
            args = "classValue=net.minecraft.world.entity.player.Player"), require = 1)
    private static boolean neoforgeCarpet$solveServerCollision(Object entity, Class<?> type) {
        return entity instanceof Player && !(entity instanceof CarpetPlayer);
    }

    @WrapOperation(method = "collideEntities", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setPos(DDD)V", ordinal = 1))
    private static void neoforgeCarpet$syncOtherContraptions(Entity entity, double x, double y, double z,
                                                            Operation<Void> original,
                                                            @Share("carriage") LocalRef<CreateContraptionMotionAccess> carriage) {
        double beforeX = entity.getX();
        double beforeZ = entity.getZ();
        original.call(entity, x, y, z);
        if (carriage.get() == null && entity instanceof CarpetPlayer bot && (x != beforeX || z != beforeZ)) {
            CreatePlayerMotion.syncLimbSwing(bot, beforeX - bot.xo, beforeZ - bot.zo);
        }
    }
}
