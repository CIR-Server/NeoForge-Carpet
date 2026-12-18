package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.fluids.FlowSource;
import com.simibubi.create.content.fluids.PipeConnection;
import java.util.Optional;
import neoforge_carpet.compat.CreatePipeState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.PipeConnection", remap = false)
abstract class CreatePipeProgressMixin implements CreatePipeState {
    @Shadow Optional<FlowSource> source;
    @Shadow Optional<PipeConnection.Flow> flow;

    @Override
    public boolean carpet$dryInternal() {
        PipeConnection pipe = (PipeConnection) (Object) this;
        if (pipe.getClass() != PipeConnection.class || flow.isPresent() || pipe.hasNetwork() || pipe.hasPressure())
            return false;
        FlowSource endpoint = source.orElse(null);
        return endpoint != null && (endpoint.getClass() == FlowSource.OtherPipe.class
                || endpoint.getClass() == FlowSource.Blocked.class);
    }

    @Override
    public boolean carpet$progressSettled() {
        PipeConnection.Flow current = flow.orElse(null);
        return current == null || (current.complete && current.progress.getValue() == 1.0f);
    }
}
