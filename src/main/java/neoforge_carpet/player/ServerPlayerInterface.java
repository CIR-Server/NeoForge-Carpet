package neoforge_carpet.player;


public interface ServerPlayerInterface
{
    EntityPlayerActionPack getActionPack();
    void invalidateEntityObjectReference();
    boolean isInvalidEntityObject();
}
