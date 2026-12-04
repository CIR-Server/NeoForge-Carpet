package neoforge_carpet.mixin.diagnostics;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import neoforge_carpet.metrics.ServerProfiles;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerProfileMixin {
    @Shadow
    private ProfilerFiller profiler;

    @WrapMethod(method = "tickServer")
    private void neoforgeCarpet$sampleServerTick(BooleanSupplier hasTimeLeft, Operation<Void> tick) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        var sampler = ServerProfiles.sampler(server);
        if (sampler == null) {
            tick.call(hasTimeLeft);
            return;
        }

        ProfilerFiller original = profiler;
        sampler.startTick();
        profiler = ProfilerFiller.tee(original, sampler);
        try {
            tick.call(hasTimeLeft);
        } finally {
            profiler = original;
            sampler.endTick();
        }
        ServerProfiles.finishTick(server, sampler);
    }
}
