package neoforge_carpet.script.access;

import neoforge_carpet.script.CarpetScriptServer;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.util.function.BooleanSupplier;

public interface ScarpetServerAccess {
    CarpetScriptServer neoforgeCarpet$getScarpet();

    void neoforgeCarpet$setScarpet(CarpetScriptServer runtime);

    LevelStorageSource.LevelStorageAccess neoforgeCarpet$getWorldStorage();

    void neoforgeCarpet$forceTick(BooleanSupplier aheadOfSchedule);
}
