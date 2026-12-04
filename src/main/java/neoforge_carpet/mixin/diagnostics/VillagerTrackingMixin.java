package neoforge_carpet.mixin.diagnostics;

import neoforge_carpet.metrics.VillagerTracking;
import neoforge_carpet.metrics.VillagerTracking.Aspect;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
abstract class VillagerTrackingMixin {
    @Shadow
    private int foodLevel;

    @Shadow
    private int countFoodPointsInInventory() {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void neoforgeCarpet$updateTrackingLabel(CallbackInfo ci) {
        Villager villager = (Villager) (Object) this;
        if (VillagerTracking.shouldUpdate(villager)) {
            int food = VillagerTracking.active(villager, Aspect.BREEDING) ? countFoodPointsInInventory() : 0;
            VillagerTracking.update(villager, food);
        }
    }

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$inspectBreeding(Player player, InteractionHand hand,
                                               CallbackInfoReturnable<InteractionResult> cir) {
        Villager villager = (Villager) (Object) this;
        if (!(player instanceof ServerPlayer viewer) || !VillagerTracking.active(villager, Aspect.BREEDING)
                || !CarpetSettings.allows(viewer.createCommandSourceStack(), CarpetSettings.commandTrackAI)) {
            return;
        }
        var item = player.getItemInHand(hand).getItem();
        if (item == Items.ROTTEN_FLESH) {
            int food = countFoodPointsInInventory();
            while (food >= 12) {
                int before = food + Math.max(0, foodLevel);
                villager.eatAndDigestFood();
                food = countFoodPointsInInventory();
                if (food + Math.max(0, foodLevel) >= before) {
                    break;
                }
            }
            cir.setReturnValue(InteractionResult.CONSUME);
        } else if (VillagerTracking.inspectHome(villager, viewer, item)) {
            cir.setReturnValue(InteractionResult.CONSUME);
        }
    }

    @Inject(method = "spawnGolemIfNeeded", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/SpawnUtil;trySpawnMob(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;IIILnet/minecraft/util/SpawnUtil$Strategy;)Ljava/util/Optional;"))
    private void neoforgeCarpet$markGolemAttempt(ServerLevel level, long tick, int villagers, CallbackInfo ci) {
        Villager villager = (Villager) (Object) this;
        if (VillagerTracking.active(villager, Aspect.IRON_GOLEM_SPAWNING)) {
            VillagerTracking.golemAttempt(level, villager);
        }
    }
}
