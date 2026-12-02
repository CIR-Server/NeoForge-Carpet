package neoforge_carpet.api;

/**
 * Duck interface added to {@code PrimedTnt} by {@link PrimedTntMergeMixin} so that one merging
 * TNT can read how many explosions another one already represents (mergeTNT rule).
 */
public interface TntMergeAccess {
    int neoforgeCarpet$mergedCount();
}
