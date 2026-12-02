package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.CarpetScriptServer;
import neoforge_carpet.script.access.ScarpetServerAccess;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
abstract class ScarpetServerMixin extends ReentrantBlockableEventLoop<TickTask> implements ScarpetServerAccess {
    @Shadow @Final protected LevelStorageSource.LevelStorageAccess storageSource;
    @Shadow private long nextTickTimeNanos;
    @Shadow private long lastOverloadWarningNanos;
    @Shadow protected abstract void tickServer(BooleanSupplier aheadOfSchedule);

    @Unique private CarpetScriptServer neoforgeCarpet$scarpet;

    private ScarpetServerMixin(String name) {
        super(name);
    }

    @Override
    public CarpetScriptServer neoforgeCarpet$getScarpet() {
        return neoforgeCarpet$scarpet;
    }

    @Override
    public void neoforgeCarpet$setScarpet(CarpetScriptServer runtime) {
        neoforgeCarpet$scarpet = runtime;
    }

    @Override
    public LevelStorageSource.LevelStorageAccess neoforgeCarpet$getWorldStorage() {
        return storageSource;
    }

    @Override
    public void neoforgeCarpet$forceTick(BooleanSupplier aheadOfSchedule) {
        nextTickTimeNanos = lastOverloadWarningNanos = Util.getNanos();
        tickServer(aheadOfSchedule);
        while (pollTask()) {
            Thread.yield();
        }
    }
}
