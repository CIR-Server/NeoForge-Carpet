package neoforge_carpet.script.access;

public interface LivingEntityInterface
{
    void doJumpCM(); // added CM suffix to remove potential collisions with other mods
    boolean isJumpingCM();
}
