package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;


/** Thunderstorm creeper spawning and natural-lightning targeting. */
public final class ThunderstormCreeperRules {
    private static final double LIGHTNING_PLAYER_RANGE = 64.0D;
    private static final double CREEPER_PLAYER_RANGE = 16.0D;
    private static final float LIGHTNING_CHANCE = 0.30F;

    private ThunderstormCreeperRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ThunderstormCreeperRules::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ThunderstormCreeperRules::onLightningJoin);
    }

    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!CarpetSettings.thunderstormCreeperSpawn.value()
                || event.getSpawnType() != MobSpawnType.NATURAL
                || !(event.getEntity() instanceof Creeper creeper)
                || !(event.getLevel().getLevel() instanceof ServerLevel level)
                || !level.isThundering()
                || !level.canSeeSky(creeper.blockPosition().above())) {
            return;
        }
        setPowered(creeper);
    }

    private static void onLightningJoin(EntityJoinLevelEvent event) {
        if (!CarpetSettings.thunderstormCreeperLightning.value()
                || event.loadedFromDisk()
                || !(event.getEntity() instanceof LightningBolt bolt)
                || !(event.getLevel() instanceof ServerLevel level)
                || bolt.getCause() != null
                || level.random.nextFloat() >= LIGHTNING_CHANCE) {
            return;
        }
        for (Player player : level.players()) {
            if (player.distanceToSqr(bolt.position()) > LIGHTNING_PLAYER_RANGE * LIGHTNING_PLAYER_RANGE) {
                continue;
            }
            for (Creeper creeper : level.getEntitiesOfClass(Creeper.class,
                    player.getBoundingBox().inflate(CREEPER_PLAYER_RANGE))) {
                if (!level.canSeeSky(creeper.blockPosition().above())) {
                    continue;
                }
                creeper.thunderHit(level, bolt);
                return;
            }
        }
    }

    private static void setPowered(Creeper creeper) {
        creeper.getEntityData().set(
                neoforge_carpet.mixin.compat.CreeperAccessor.neoforgeCarpet$poweredAccessor(), true);
    }
}
