package neoforge_carpet.rules.ai;

import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos.PossibleJump;

/**
 * Prefix sums over the original candidate order. One Fenwick tree holds remaining weights,
 * the other counts live entries so we can remove by index from vanilla's shrinking list.
 * Sampling still uses one nextInt(total) per draw, including the last draw.
 */
public final class FrogJumpIndex {
    private final List<PossibleJump> candidates;
    private final int[] weights;
    private final int[] counts;
    private int total;
    private int remaining;

    public FrogJumpIndex(List<PossibleJump> candidates) {
        this.candidates = candidates;
        remaining = candidates.size();
        weights = new int[remaining + 1];
        counts = new int[remaining + 1];
        for (int i = 1; i <= remaining; i++) {
            int weight = candidates.get(i - 1).getWeight().asInt();
            total += weight;
            weights[i] += weight;
            counts[i]++;
            int parent = i + Integer.lowestOneBit(i);
            if (parent <= remaining) {
                weights[parent] += weights[i];
                counts[parent] += counts[i];
            }
        }
    }

    public boolean matches(List<PossibleJump> list) {
        return list == candidates && list.size() == remaining && total > 0;
    }

    public PossibleJump draw(RandomSource random) {
        int ticket = random.nextInt(total);
        int prefix = 0;
        int rank = 0;
        for (int bit = Integer.highestOneBit(weights.length - 1); bit != 0; bit >>= 1) {
            int next = prefix + bit;
            if (next < weights.length && weights[next] <= ticket) {
                ticket -= weights[next];
                rank += counts[next];
                prefix = next;
            }
        }
        PossibleJump result = candidates.remove(rank);
        int weight = result.getWeight().asInt();
        total -= weight;
        remaining--;
        for (int i = prefix + 1; i < weights.length; i += Integer.lowestOneBit(i)) {
            weights[i] -= weight;
            counts[i]--;
        }
        return result;
    }
}
