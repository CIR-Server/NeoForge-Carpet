// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.api.LevelEntityLimitAccess;

import com.google.common.collect.Lists;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Level.class)
public abstract class Level_getOtherEntitiesLimited implements LevelEntityLimitAccess
{
    private static final RuntimeException neoforgeCarpet$controlFlow =
            new RuntimeException("Should be caught for control flow in getOtherEntitiesLimited!");

    @Override
    public List<Entity> getOtherEntitiesLimited(@Nullable Entity except, AABB box, Predicate<? super Entity> predicate, int limit)
    {
        this.getProfiler().incrementCounter("getEntities");
        AtomicInteger checkedEntities = new AtomicInteger();
        List<Entity> list = Lists.newArrayList();
        try
        {
            this.getEntities().get(box, (entity) ->
            {
                if (checkedEntities.getAndIncrement() > limit)
                {
                    throw neoforgeCarpet$controlFlow;
                }

                if (entity != except && predicate.test(entity))
                {
                    list.add(entity);
                }

                if (entity instanceof EnderDragon enderDragon)
                {
                    for (EnderDragonPart enderDragonPart : enderDragon.getSubEntities())
                    {
                        if (entity != except && predicate.test(enderDragonPart))
                        {
                            list.add(enderDragonPart);
                        }
                    }
                }
            });
        }
        catch (RuntimeException ex)
        {
            // Any other runtime exception is a real failure and must keep propagating.
            if (ex != neoforgeCarpet$controlFlow)
            {
                throw ex;
            }
        }
        return list;
    }

    @Shadow
    public abstract ProfilerFiller getProfiler();

    @Shadow
    protected abstract LevelEntityGetter<Entity> getEntities();
}
