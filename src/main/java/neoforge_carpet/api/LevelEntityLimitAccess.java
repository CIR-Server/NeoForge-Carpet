// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.api;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Local replacement for Carpet's {@code carpet.fakes.LevelInterface} (the rest of that
 * interface belongs to other areas). Implemented by {@link Level_getOtherEntitiesLimited}.
 */
public interface LevelEntityLimitAccess
{
    List<Entity> getOtherEntitiesLimited(@Nullable Entity except, AABB box, Predicate<? super Entity> predicate, int limit);
}
