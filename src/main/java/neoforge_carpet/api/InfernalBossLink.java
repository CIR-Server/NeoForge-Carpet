package neoforge_carpet.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public interface InfernalBossLink {
    void neoforgeCarpet$bindInfernalBoss(LivingEntity boss);
    void neoforgeCarpet$sendInfernalBoss(ServerPlayer player);
}
