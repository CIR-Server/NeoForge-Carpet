// Adapted from Create CIR Addition, CC BY-SA 4.0. See NOTICE.md.
package neoforge_carpet.rules.boss;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Server-side boss combat and notifications. */
public final class BossCombatHandler {
    private static final ResourceLocation ATTACK_BONUS =
            ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "boss_berserk_attack");
    // Preserve one-time phase state in saves upgraded from CIR.
    private static final String HALF_USED = "cir_boss_guard_half_used";
    private static final String INITIAL_MAX = "cir_boss_guard_initial_max";
    private static final double TITLE_RANGE_SQUARED = 64.0 * 64.0;
    private static final Map<LivingEntity, BerserkState> STATES = new WeakHashMap<>();
    private static final Map<DamageContainer, Float> RAW_HITS = new WeakHashMap<>();
    private static final Map<DamageContainer, PendingHit> PENDING_HITS = new WeakHashMap<>();
    private static volatile boolean enabled;

    private static final class PendingHit {
        final float raw;
        final float absorptionBefore;
        boolean healAfterDamage;

        PendingHit(float raw, float absorptionBefore) {
            this.raw = raw;
            this.absorptionBefore = absorptionBefore;
        }
    }

    private BossCombatHandler() {
    }

    public static boolean available() {
        return ModList.get().isLoaded("apotheosis");
    }

    public static void register() {
        if (!available()) {
            if (ModList.get().isLoaded("cataclysm")) {
                NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> CataclysmBossLimits.update(false));
            }
            return;
        }
        CarpetSettings.apothBossGuard.onChange(requested -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> {
                    if (ServerLifecycleHooks.getCurrentServer() == server) {
                        setEnabled(CarpetSettings.apothBossGuard.value());
                    }
                });
            }
        });
        NeoForge.EVENT_BUS.register(new BossCombatHandler());
    }

    private static void setEnabled(boolean requested) {
        if (requested && !enabled) {
            enabled = BossGuardConfig.reload();
        } else if (!requested && enabled) {
            enabled = false;
            clearAll();
        }
        CataclysmBossLimits.update(enabled);
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean isProtected(LivingEntity entity) {
        return enabled && !entity.level().isClientSide() && BossGuardConfig.current().bosses()
                .containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    public static int reload(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!available()) {
            source.sendFailure(language.text("rules.apoth_required"));
            return 0;
        }
        if (!BossGuardConfig.reload()) {
            source.sendFailure(language.text("boss_guard.reload_failed"));
            return 0;
        }
        clearAll();
        enabled = CarpetSettings.apothBossGuard.value();
        CataclysmBossLimits.update(enabled);
        source.sendSuccess(() -> language.text("boss_guard.reloaded", BossGuardConfig.current().bosses().size()), false);
        return 1;
    }

    @SubscribeEvent
    public void starting(ServerAboutToStartEvent event) {
        setEnabled(CarpetSettings.apothBossGuard.value());
    }

    @SubscribeEvent
    public void stopping(ServerStoppingEvent event) {
        enabled = false;
        CataclysmBossLimits.update(false);
        clearAll();
        BossGuardConfig.clear();
    }

    private static BerserkState state(LivingEntity entity) {
        return STATES.computeIfAbsent(entity, boss -> {
            float initial = boss.getPersistentData().getFloat(INITIAL_MAX);
            if (!Float.isFinite(initial) || initial <= 0) {
                initial = boss.getMaxHealth();
                boss.getPersistentData().putFloat(INITIAL_MAX, initial);
            }
            return new BerserkState(initial);
        });
    }

    @SubscribeEvent
    public void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity entity && isProtected(entity)) {
            state(entity);
        }
    }

    @SubscribeEvent
    public void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            clear(entity);
        }
    }

    private static boolean forcedKill(LivingEntity boss, DamageContainer hit) {
        DamageSource source = hit.getSource();
        return source.is(DamageTypes.GENERIC_KILL)
                || (source.is(DamageTypes.FELL_OUT_OF_WORLD) && hit.getOriginalDamage() == Float.MAX_VALUE
                && boss.getY() < -2_000 && CarpetSettings.entityHeightGuard.value());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void incoming(LivingIncomingDamageEvent event) {
        LivingEntity boss = event.getEntity();
        if (!isProtected(boss)) {
            return;
        }
        if (forcedKill(boss, event.getContainer())) {
            clear(boss);
            return;
        }
        // Snapshot target and source at entry. The hit itself can provoke the boss.
        // A bypassed hit must neither consume the half-health phase nor clear an existing one.
        if (BossGuardContext.bypass(boss, event.getSource())) return;
        BerserkState state = state(boss);
        long now = System.nanoTime();
        double threshold = BossGuardConfig.current().global().lowHealthThresholdRatio;
        boolean pendingPhase = !boss.getPersistentData().getBoolean(HALF_USED)
                && boss.getHealth() >= boss.getMaxHealth() * threshold;
        if (state.active(now)) {
            if (!pendingPhase) {
                event.setCanceled(true);
                return;
            }
        } else {
            removeBonus(boss);
        }
        float raw = event.getAmount();
        RAW_HITS.put(event.getContainer(), raw > 0 ? raw : event.getContainer().getOriginalDamage());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforeDamage(LivingDamageEvent.Pre event) {
        LivingEntity boss = event.getEntity();
        if (!isProtected(boss)) return;
        // Only hits admitted by incoming() participate, including for nested damage.
        Float incoming = RAW_HITS.remove(event.getContainer());
        if (incoming == null) return;
        float damage = event.getNewDamage();
        if (Float.isNaN(damage)) {
            event.setNewDamage(0);
            return;
        }
        float raw = Math.max(incoming, damage);
        PENDING_HITS.put(event.getContainer(), new PendingHit(raw, boss.getAbsorptionAmount()));
    }

    /** Runs after armor, resistance and absorption, immediately before vanilla takes health. */
    public static void applyFinalDamage(LivingEntity boss, DamageSource source, DamageContainer container) {
        PendingHit hit = PENDING_HITS.get(container);
        if (hit == null) {
            return;
        }
        BerserkState state = state(boss);
        long now = System.nanoTime();
        var snapshot = BossGuardConfig.current();
        var group = snapshot.bosses().get(BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType()));
        var resolution = BossCombatRules.resolveFinal(container.getNewDamage(), hit.raw, boss.getMaxHealth(),
                boss.getHealth(), source.getEntity() instanceof ServerPlayer, state.active(now), state.ready(now),
                boss.getPersistentData().getBoolean(HALF_USED), group, snapshot.global());
        switch (resolution.kind()) {
            case HALF_HEALTH -> {
                boss.getPersistentData().putBoolean(HALF_USED, true);
                hit.healAfterDamage = true;
                enter(boss, source, state, true, now);
            }
            case OVERKILL, BURST -> {
                boss.setAbsorptionAmount(hit.absorptionBefore);
                if (resolution.kind() == BossCombatRules.Kind.OVERKILL && boss.getHealth() < 1.0F) {
                    boss.setHealth(1.0F);
                }
                enter(boss, source, state, false, now);
            }
            case IMMUNE -> boss.setAbsorptionAmount(hit.absorptionBefore);
            case NORMAL -> {
            }
        }
        container.setNewDamage(resolution.healthLoss());
    }

    /** Uses the native container as the hit identity even when another listener deals nested damage. */
    public static void afterDamage(LivingEntity boss, DamageContainer container) {
        PendingHit hit = PENDING_HITS.remove(container);
        if (hit == null || !hit.healAfterDamage || !boss.isAlive()) {
            return;
        }
        var global = BossGuardConfig.current().global();
        float before = boss.getHealth();
        double heal = BossCombatRules.healAmount(state(boss).initialMaxHealth, global);
        boss.setHealth((float) Math.min(boss.getMaxHealth(), before + heal));
        sendHalfHealthTitle(boss, boss.getHealth() - before);
    }

    private static void sendHalfHealthTitle(LivingEntity boss, float healed) {
        if (!(boss.level() instanceof ServerLevel bossLevel)) {
            return;
        }
        boolean dragon = boss.getType() == EntityType.ENDER_DRAGON;
        ServerLevel audience = dragon ? bossLevel.getServer().getLevel(Level.END) : bossLevel;
        if (audience == null) {
            return;
        }
        String recovered = String.format(Locale.ROOT, "%.1f", healed).replaceFirst("\\.0$", "");
        for (ServerPlayer player : audience.players()) {
            if (dragon || player.distanceToSqr(boss) <= TITLE_RANGE_SQUARED) {
                CarpetLanguage language = CarpetLanguage.forPlayer(player);
                player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 10));
                player.connection.send(new ClientboundSetSubtitleTextPacket(
                        language.text("boss_guard.half_subtitle", boss.getDisplayName(), recovered)
                                .withStyle(ChatFormatting.GOLD)));
                // Vanilla starts the subtitle timer only when it receives a title.
                player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
            }
        }
    }

    public static void notifyExecutionBlocked(LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) {
            player.displayClientMessage(CarpetLanguage.forPlayer(player).text("boss_guard.execution_blocked")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    private static String seconds(long millis) {
        return millis % 1000 == 0 ? Long.toString(millis / 1000) : Double.toString(millis / 1000.0);
    }

    private static void enter(LivingEntity boss, DamageSource source, BerserkState state, boolean half, long now) {
        var config = BossGuardConfig.current().global();
        state.startedAt = now;
        state.hasTriggered = true;
        state.berserkUntil = now + TimeUnit.MILLISECONDS.toNanos(config.berserkDurationMs);
        state.readyAt = state.berserkUntil + TimeUnit.MILLISECONDS.toNanos(config.berserkCooldownMs);
        state.nextRingAt = now;
        state.halfHealth = half;
        AttributeInstance attack = boss.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.removeModifier(ATTACK_BONUS);
            attack.addTransientModifier(new AttributeModifier(
                    ATTACK_BONUS, config.berserkAttackBonus, AttributeModifier.Operation.ADD_VALUE));
        }
        if (!half && source.getEntity() instanceof ServerPlayer player) {
            player.displayClientMessage(CarpetLanguage.forPlayer(player)
                    .text("boss_guard.berserk", seconds(config.berserkDurationMs)).withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public void tick(EntityTickEvent.Post event) {
        if (!enabled || STATES.isEmpty() || !(event.getEntity() instanceof LivingEntity boss)
                || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        BerserkState state = STATES.get(boss);
        if (state == null) {
            return;
        }
        if (!isProtected(boss) || !boss.isAlive()) {
            clear(boss);
            return;
        }
        long now = System.nanoTime();
        if (!state.active(now)) {
            removeBonus(boss);
            return;
        }
        if (now - state.nextRingAt < 0) {
            return;
        }
        ParticleOptions particle = state.halfHealth ? ParticleTypes.FLAME : ParticleTypes.HAPPY_VILLAGER;
        double radius = BossGuardConfig.current().global().particleRadius;
        double y = boss.getY() + boss.getBbHeight() / 2.0;
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2 / 24;
            level.sendParticles(particle, boss.getX() + Math.cos(angle) * radius, y,
                    boss.getZ() + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
        long intervalMs = now - state.startedAt < TimeUnit.SECONDS.toNanos(1) ? 100 : 2000;
        state.nextRingAt = now + TimeUnit.MILLISECONDS.toNanos(intervalMs);
    }

    private static void removeBonus(LivingEntity boss) {
        AttributeInstance attack = boss.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && attack.hasModifier(ATTACK_BONUS)) {
            attack.removeModifier(ATTACK_BONUS);
        }
    }

    private static void clear(LivingEntity boss) {
        if (STATES.remove(boss) != null) {
            removeBonus(boss);
        }
    }

    private static void clearAll() {
        for (LivingEntity boss : STATES.keySet()) {
            removeBonus(boss);
        }
        STATES.clear();
        RAW_HITS.clear();
        PENDING_HITS.clear();
    }
}
