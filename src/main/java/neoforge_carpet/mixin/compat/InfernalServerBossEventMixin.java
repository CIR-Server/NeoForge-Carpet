package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.api.InfernalBossLink;
import neoforge_carpet.network.InfernalBossPayload;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerBossEvent.class)
abstract class InfernalServerBossEventMixin implements InfernalBossLink {
    @Unique private InfernalBossPayload neoforgeCarpet$infernal;

    @Override
    public void neoforgeCarpet$bindInfernalBoss(LivingEntity boss) {
        if (!ModList.get().isLoaded("infernalmobs")) {
            return;
        }
        var event = (ServerBossEvent) (Object) this;
        // Infernal Mobs stores untranslated modifier IDs on the entity on spawn.
        String raw = CarpetSettings.infernalMobsBossBar.value()
                ? boss.getPersistentData().getString("InfernalMobsMod") : "";
        boolean elite = !raw.isBlank() && !raw.equals("notInfernal") && raw.length() <= 1024;
        var previous = neoforgeCarpet$infernal;
        if (previous == null ? !elite : elite && previous.entityId().equals(boss.getUUID())
                && previous.modifiers().equals(raw)) {
            return;
        }
        var update = new InfernalBossPayload(event.getId(), boss.getUUID(), elite ? raw : "");
        neoforgeCarpet$infernal = elite ? update : null;
        if (event.isVisible()) {
            event.getPlayers().forEach(update::send);
        }
    }

    // Attach to the exact vanilla ADD packet, even when a fight becomes visible again.
    @WrapOperation(method = {"addPlayer", "setVisible"}, require = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void neoforgeCarpet$afterPacket(ServerGamePacketListenerImpl connection, Packet<?> packet,
                                            Operation<Void> original) {
        original.call(connection, packet);
        neoforgeCarpet$sendInfernalBoss(connection.player);
    }

    @Override
    public void neoforgeCarpet$sendInfernalBoss(ServerPlayer player) {
        if (neoforgeCarpet$infernal != null && ((ServerBossEvent) (Object) this).isVisible()) {
            neoforgeCarpet$infernal.send(player);
        }
    }
}
