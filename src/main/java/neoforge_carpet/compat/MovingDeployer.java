package neoforge_carpet.compat;

/** A contraption owns a separate DeployerFakePlayer for the lifetime of its actor. */
public interface MovingDeployer {
    void carpet$markMoving();
    boolean carpet$isMoving();
}
