package neoforge_carpet.rules.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.lang.reflect.Method;

/**
 * Adds 2-4 rarity-material items directly to Apotheosis invader drops.
 * This bypasses the loot table entirely, so Looting and loot criticals do not apply.
 * Luck only biases the 2-4 roll toward 4; the cap remains 4.
 */
public final class ApotheosisInvaderDrops {
    private ApotheosisInvaderDrops() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ApotheosisInvaderDrops::onDrops);
    }

    private static void onDrops(LivingDropsEvent event) {
        if (!ModList.get().isLoaded("apotheosis")
                || !(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        var data = entity.getPersistentData();
        if (!data.getBoolean("apoth.boss") || !data.contains("apoth.boss.rarity")) {
            return;
        }
        ensureAffixDrop(event, entity);
        if (!neoforge_carpet.settings.CarpetSettings.apothInvaderExtraMaterial.value()
                || !event.isRecentlyHit()) {
            return;
        }
        ResourceLocation rarityId = ResourceLocation.tryParse(data.getString("apoth.boss.rarity"));
        if (rarityId == null) {
            return;
        }
        Item material = materialFor(rarityId);
        if (material == null) {
            return;
        }

        ServerPlayer player = event.getSource().getEntity() instanceof ServerPlayer p ? p : null;
        double luck = player == null ? 0.0 : player.getAttributeValue(Attributes.LUCK);
        int count = 2 + entity.getRandom().nextInt(3);
        if (count < 4 && luck > 0.0
                && entity.getRandom().nextDouble() < Math.min(0.75, luck * 0.05)) {
            count++;
        }
        ItemStack stack = new ItemStack(material, Math.min(4, count));
        ItemEntity drop = new ItemEntity(entity.level(), entity.getX(), entity.getY() + 0.5, entity.getZ(), stack);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    /** Apotheosis guarantees one affix item; restore it if equipment handling removed it. */
    private static void ensureAffixDrop(LivingDropsEvent event, LivingEntity entity) {
        for (ItemEntity drop : event.getDrops()) {
            if (InvaderEquipmentRules.hasAffixes(drop.getItem())) {
                return;
            }
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!InvaderEquipmentRules.hasAffixes(stack)) {
                continue;
            }
            ItemEntity drop = new ItemEntity(entity.level(), entity.getX(), entity.getY() + 0.5,
                    entity.getZ(), stack.copy());
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
            return;
        }
    }

    private static Item materialFor(ResourceLocation rarityId) {
        try {
            Class<?> registry = Class.forName("dev.shadowsoffire.apotheosis.loot.RarityRegistry");
            Object instance = registry.getField("INSTANCE").get(null);
            Method getValue = registry.getMethod("getValue", ResourceLocation.class);
            Object rarity = getValue.invoke(instance, rarityId);
            if (rarity == null) {
                return null;
            }
            Object material = rarity.getClass().getMethod("getMaterial").invoke(rarity);
            return material instanceof Item item ? item : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }
}
