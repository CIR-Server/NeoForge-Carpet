package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.access.MobEntityInterface;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

@Mixin(Mob.class)
public abstract class MobMixin implements MobEntityInterface
{
    @Shadow @Final protected GoalSelector targetSelector;
    @Shadow @Final protected GoalSelector goalSelector;
    @Shadow private boolean persistenceRequired;
    @Unique private Map<String, Goal> neoforgeCarpet$temporaryTasks;

    @Override
    public GoalSelector getAI(boolean target)
    {
        return target?targetSelector:goalSelector;
    }

    @Override
    public Map<String, Goal> getTemporaryTasks()
    {
        if (neoforgeCarpet$temporaryTasks == null) {
            neoforgeCarpet$temporaryTasks = new HashMap<>();
        }
        return neoforgeCarpet$temporaryTasks;
    }

    @Override
    public void setPersistence(boolean what)
    {
        persistenceRequired = what;
    }
}
