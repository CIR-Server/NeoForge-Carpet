// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * The structure block halves of upstream's limits mixin.
 *
 * <p>{@link #ignoredBlock} is the pre-existing {@code structureBlockIgnored} rule and is kept
 * unchanged. The two {@code @ModifyConstant} handlers add the {@code structureBlockLimit} rule:
 * upstream's {@code StructureBlockEntity.MAX_SIZE_PER_AXIS} clamps in {@code loadAdditional} are
 * still inlined as {@code -48}/{@code +48} in the 1.21.1 bytecode (verified with javap), so the
 * constant injection points are the same as upstream. With the rule at its default 48 these
 * handlers return exactly vanilla's bound.</p>
 *
 * <p>{@code loadAdditional} also runs on the client for the block entity update packet, so the limit
 * is read from {@link ClientRuleCache} first (falling back to the local rule value): a dedicated
 * client then keeps a server-side structure larger than 48 instead of clamping it on arrival. The
 * cache is empty on a dedicated server, where the local value is the server config anyway.</p>
 */
@Mixin(StructureBlockEntity.class)
public abstract class StructureBlockEntity_limitsMixin
{
    @ModifyConstant(
            method = "loadAdditional",
            constant = @Constant(intValue = StructureBlockEntity.MAX_SIZE_PER_AXIS)
    )
    private int neoforgeCarpet$positiveLimit(int original)
    {
        return neoforgeCarpet$structureBlockLimit();
    }

    @ModifyConstant(
            method = "loadAdditional",
            constant = @Constant(intValue = -StructureBlockEntity.MAX_SIZE_PER_AXIS)
    )
    private int neoforgeCarpet$negativeLimit(int original)
    {
        return -neoforgeCarpet$structureBlockLimit();
    }

    private static int neoforgeCarpet$structureBlockLimit()
    {
        return ClientRuleCache.integer("structureBlockLimit", CarpetSettings.structureBlockLimit.value());
    }

    @ModifyArg(
            method = "saveStructure(Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;fillFromWorld(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Vec3i;ZLnet/minecraft/world/level/block/Block;)V"
            ),
            index = 4
    )
    private Block ignoredBlock(Block original)
    {
        String raw = CarpetSettings.structureBlockIgnored.value();
        ResourceLocation id = raw == null ? null : ResourceLocation.tryParse(raw.strip());
        if (id == null)
        {
            return Blocks.STRUCTURE_VOID;
        }
        return BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.STRUCTURE_VOID);
    }
}
