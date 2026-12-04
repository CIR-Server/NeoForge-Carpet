// RedstoneWireTurbo by theosib, adapted from Carpet: NeoForged 1.0.8 (MIT).
// The immediate neighbor-shape update path is from the upstream Space Walker changes.
package neoforge_carpet.rules.redstone;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.NeighborUpdater;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Breadth-first dust update walk from Carpet. It caches wire neighbors and
 * sends consolidated updates to other blocks in distance and heading order.
 */
public final class RedstoneWireTurbo {
    private static final ThreadLocal<RedstoneWireTurbo> ACTIVE_WALK = new ThreadLocal<>();

    private final RedStoneWireBlock wire;
    private final Level level;

    // Match the order used by vanilla's direct shape updates.
    private static final Direction[] UPDATE_SHAPE_ORDER = new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.DOWN, Direction.UP};

    private List<UpdateNode> updateQueue0 = new ArrayList<>();
    private List<UpdateNode> updateQueue1 = new ArrayList<>();
    private List<UpdateNode> updateQueue2 = new ArrayList<>();

    private RedstoneWireTurbo(RedStoneWireBlock wire, Level level) {
        this.wire = wire;
        this.level = level;
    }

    private static BlockPos[] computeAllNeighbors(final BlockPos pos) {
        final int x = pos.getX();
        final int y = pos.getY();
        final int z = pos.getZ();
        final BlockPos[] n = new BlockPos[24];

        n[ 0] = new BlockPos(x-1, y  , z  );
        n[ 1] = new BlockPos(x+1, y  , z  );
        n[ 2] = new BlockPos(x  , y-1, z  );
        n[ 3] = new BlockPos(x  , y+1, z  );
        n[ 4] = new BlockPos(x  , y  , z-1);
        n[ 5] = new BlockPos(x  , y  , z+1);

        n[ 6] = new BlockPos(x-2, y  , z  );
        n[ 7] = new BlockPos(x-1, y-1, z  );
        n[ 8] = new BlockPos(x-1, y+1, z  );
        n[ 9] = new BlockPos(x-1, y  , z-1);
        n[10] = new BlockPos(x-1, y  , z+1);
        n[11] = new BlockPos(x+2, y  , z  );
        n[12] = new BlockPos(x+1, y-1, z  );
        n[13] = new BlockPos(x+1, y+1, z  );
        n[14] = new BlockPos(x+1, y  , z-1);
        n[15] = new BlockPos(x+1, y  , z+1);
        n[16] = new BlockPos(x  , y-2, z  );
        n[17] = new BlockPos(x  , y-1, z-1);
        n[18] = new BlockPos(x  , y-1, z+1);
        n[19] = new BlockPos(x  , y+2, z  );
        n[20] = new BlockPos(x  , y+1, z-1);
        n[21] = new BlockPos(x  , y+1, z+1);
        n[22] = new BlockPos(x  , y  , z-2);
        n[23] = new BlockPos(x  , y  , z+2);
        return n;
    }

    private static final boolean[] update_redstone = {
        true, true, false, false, true, true,     // 0 to 5
        false, true, true, false, false, false, // 6 to 11
        true, true, false, false, false, true,  // 12 to 17
        true, false, true, true, false, false}; // 18 to 23

    private static final int North = 0;
    private static final int East = 1;
    private static final int South = 2;
    private static final int West = 3;

    private static final char[] dirname = {'N', 'E', 'S', 'W'};

    private static final int[] forward_is_north = {2, 3, 16, 19, 0, 4, 1, 5, 7, 8, 17, 20, 12, 13, 18, 21, 6, 9, 22, 14, 11, 10, 23, 15};
    private static final int[] forward_is_east  = {2, 3, 16, 19, 4, 1, 5, 0, 17, 20, 12, 13, 18, 21, 7, 8, 22, 14, 11, 15, 23, 9, 6, 10};
    private static final int[] forward_is_south = {2, 3, 16, 19, 1, 5, 0, 4, 12, 13, 18, 21, 7, 8, 17, 20, 11, 15, 23, 10, 6, 14, 22, 9};
    private static final int[] forward_is_west =  {2, 3, 16, 19, 5, 0, 4, 1, 18, 21, 7, 8, 17, 20, 12, 13, 23, 10, 6, 9, 22, 15, 11, 14};

    private static final int[][] reordering = {forward_is_north, forward_is_east, forward_is_south, forward_is_west};

    // Reorder neighbors relative to the incoming signal. Update layers use this order.
    private static void orientNeighbors(final UpdateNode[] src, final UpdateNode[] dst, final int heading) {
        final int[] re = reordering[heading];
        for (int i=0; i<24; i++) {
            dst[i] = src[re[i]];
        }
    }

    private static class UpdateNode {
        public enum Type {
            UNKNOWN, REDSTONE, OTHER
        }

        BlockState currentState;       // Keep track of redstone wire value
        UpdateNode[] neighbor_nodes;    // References to neighbors (directed graph edges)
        BlockPos self;                  // UpdateNode's own position
        BlockPos parent;                // Which block pos spawned/updated this node
        Type type = Type.UNKNOWN;       // unknown, redstone wire, other type of block
        int layer;                      // Highest layer this node is scheduled in
        boolean visited;                // To keep track of information flow direction, visited restone wire is marked
        int xbias, zbias;               // Remembers directionality of ancestor nodes; helps eliminate directional ambiguities.
    }

    private final Map<BlockPos, UpdateNode> nodeCache = new HashMap<>();

    private void identifyNode(final Level worldIn, final UpdateNode upd1) {
        final BlockPos pos = upd1.self;
        final BlockState oldState = worldIn.getBlockState(pos);
        upd1.currentState = oldState;

        final Block block = oldState.getBlock();
        if (block != wire) {
            upd1.type = UpdateNode.Type.OTHER;

            return;
        }

        if (!oldState.canSurvive(worldIn, pos)) {
            Block.dropResources(oldState, worldIn, pos);
            worldIn.removeBlock(pos, false);

            upd1.type = UpdateNode.Type.OTHER;

            return;
        }

        upd1.type = UpdateNode.Type.REDSTONE;
    }

    static private int computeHeading(final int rx, final int rz) {
        final int code = (rx + 1) + 3*(rz + 1);
        switch (code) {
            case 0: {
                final int j = ThreadLocalRandom.current().nextInt(0, 1);
                return (j==0) ? North : West;
            }
            case 1: {
                return North;
            }
            case 2: {
                final int j = ThreadLocalRandom.current().nextInt(0, 1);
                return (j==0) ? North : East;
            }
            case 3: {
                return West;
            }
            case 4: {
                return ThreadLocalRandom.current().nextInt(0, 4);
            }
            case 5: {
                return East;
            }
            case 6: {
                final int j = ThreadLocalRandom.current().nextInt(0, 1);
                return (j==0) ? South : West;
            }
            case 7: {
                return South;
            }
            case 8: {
                final int j = ThreadLocalRandom.current().nextInt(0, 1);
                return (j==0) ? South : East;
            }
        }

        return ThreadLocalRandom.current().nextInt(0, 4);
    }

    private void updateNode(final Level worldIn, final UpdateNode upd1, final int layer) {
        BlockState oldState = worldIn.getBlockState(upd1.self);
        upd1.currentState = oldState;
        if (!oldState.is(wire)) {
            upd1.type = UpdateNode.Type.OTHER;
            return;
        }

        upd1.visited = true;
        BlockState newState = calculateCurrentChanges(worldIn, upd1);

        if (newState != oldState) {
            upd1.currentState = newState;
            upd1.type = newState.is(wire) ? UpdateNode.Type.REDSTONE : UpdateNode.Type.OTHER;

            propagateChanges(worldIn, upd1, layer);
        }
    }

    private void findNeighbors(final Level worldIn, final UpdateNode upd1) {
        final BlockPos pos = upd1.self;

        final BlockPos[] neighbors = computeAllNeighbors(pos);

        final UpdateNode[] neighbor_nodes = new UpdateNode[24];

        upd1.neighbor_nodes = new UpdateNode[24];

        for (int i=0; i<24; i++) {
            final BlockPos pos2 = neighbors[i];
            UpdateNode upd2 = nodeCache.get(pos2);
            if (upd2 == null) {
                upd2 = new UpdateNode();
                upd2.self = pos2;
                upd2.parent = pos;
                nodeCache.put(pos2, upd2);
                identifyNode(worldIn, upd2);
            }

            if (update_redstone[i] || upd2.type != UpdateNode.Type.REDSTONE) {
                neighbor_nodes[i] = upd2;
            }
        }

        // Already visited neighbors indicate the direction from which power is changing.
        final boolean fromWest = (neighbor_nodes[0].visited || neighbor_nodes[7].visited || neighbor_nodes[8].visited);
        final boolean fromEast = (neighbor_nodes[1].visited || neighbor_nodes[12].visited || neighbor_nodes[13].visited);
        final boolean fromNorth = (neighbor_nodes[4].visited || neighbor_nodes[17].visited || neighbor_nodes[20].visited);
        final boolean fromSouth = (neighbor_nodes[5].visited || neighbor_nodes[18].visited || neighbor_nodes[21].visited);

        int cx = 0, cz = 0;
        if (fromWest) cx += 1;
        if (fromEast) cx -= 1;
        if (fromNorth) cz += 1;
        if (fromSouth) cz -= 1;

        int heading;
        if (cx==0 && cz==0) {
            heading = computeHeading(upd1.xbias, upd1.zbias);

            for (int i=0; i<24; i++) {
                final UpdateNode nn = neighbor_nodes[i];
                if (nn != null) {
                    nn.xbias = upd1.xbias;
                    nn.zbias = upd1.zbias;
                }
            }
        } else {
            if (cx != 0 && cz != 0) {
                if (upd1.xbias != 0) cz = 0;
                if (upd1.zbias != 0) cx = 0;
            }
            heading = computeHeading(cx, cz);

            for (int i=0; i<24; i++) {
                final UpdateNode nn = neighbor_nodes[i];
                if (nn != null) {
                    nn.xbias = cx;
                    nn.zbias = cz;
                }
            }
        }

        orientNeighbors(neighbor_nodes, upd1.neighbor_nodes, heading);
    }

    private void propagateChanges(final Level worldIn, final UpdateNode upd1, final int layer) {
        // Let NeoForge listeners see or cancel the consolidated notification for this change.
        if (EventHooks.onNeighborNotify(worldIn, upd1.self, upd1.currentState, EnumSet.allOf(Direction.class), false)
                .isCanceled()) {
            return;
        }
        if (upd1.neighbor_nodes == null) {
            findNeighbors(worldIn, upd1);
        }

        final BlockPos pos = upd1.self;
        final int layer1 = layer + 1;

        for (int i=0; i<24; i++) {
            final UpdateNode upd2 = upd1.neighbor_nodes[i];

            if (upd2 != null && layer1 > upd2.layer) {
                upd2.layer = layer1;
                updateQueue1.add(upd2);

                upd2.parent = pos;
            }
        }

        final int layer2 = layer + 2;

        for (int i=0; i<4; i++) {
            final UpdateNode upd2 = upd1.neighbor_nodes[i];
            if (upd2 != null && layer2 > upd2.layer) {
                upd2.layer = layer2;
                updateQueue2.add(upd2);
                upd2.parent = pos;
            }
        }
    }

    private int currentWalkLayer = 0;

    private void shiftQueue() {
        final List<UpdateNode> t = updateQueue0;
        t.clear();
        updateQueue0 = updateQueue1;
        updateQueue1 = updateQueue2;
        updateQueue2 = t;
    }

    private void breadthFirstWalk(final Level worldIn) {
        shiftQueue();
        currentWalkLayer = 1;

        while (updateQueue0.size()>0 || updateQueue1.size()>0) {
            final List<UpdateNode> thisLayer = updateQueue0;
            for (UpdateNode upd : thisLayer) {
                if (upd.type == UpdateNode.Type.REDSTONE) {
                    updateNode(worldIn, upd, currentWalkLayer);
                } else {

                    // Immediate updates preserve Carpet's interleaving of wire and device updates.
                    NeighborUpdater.executeUpdate(worldIn, worldIn.getBlockState(upd.self), upd.self,
                            wire, upd.parent, false);
                }
            }

            shiftQueue();
            currentWalkLayer++;
        }

        currentWalkLayer = 0;
    }

    // A device changed the circuit during a walk. Refresh its neighbors and queue their updates.
    private void scheduleReentrantNeighborChanged(final Level worldIn, final BlockPos pos, final BlockState newState, final BlockPos source)
    {
        if (source != null) {
            UpdateNode src = nodeCache.get(source);
            if (src == null) {
                src = new UpdateNode();
                src.self = source;
                src.parent = source;
                src.visited = true;
                identifyNode(worldIn, src);
                nodeCache.put(source, src);
            }
        }

        UpdateNode upd = nodeCache.get(pos);
        if (upd == null) {
            upd = new UpdateNode();
            upd.self = pos;
            upd.parent = pos;
            upd.visited = true;
            identifyNode(worldIn, upd);
            nodeCache.put(pos, upd);
        }
        upd.currentState = newState;
        upd.type = newState.is(wire) ? UpdateNode.Type.REDSTONE : UpdateNode.Type.OTHER;

        if (upd.neighbor_nodes != null) {
            for (int i=0; i<24; i++) {
                final UpdateNode upd2 = upd.neighbor_nodes[i];
                if (upd2 == null) continue;
                upd2.type = UpdateNode.Type.UNKNOWN;
                upd2.currentState = null;
                identifyNode(worldIn, upd2);
            }
        }

        propagateChanges(worldIn, upd, currentWalkLayer);

    }

    public static void update(RedStoneWireBlock wire, Level level, BlockPos pos, BlockState state,
                              BlockPos source, int strength) {
        BlockState current = level.getBlockState(pos);
        if (current.is(wire)) {
            if (current.getValue(RedStoneWireBlock.POWER) == strength
                    || !setPower(level, pos, current.setValue(RedStoneWireBlock.POWER, strength))) {
                return;
            }
            current = level.getBlockState(pos);
        } else if (state.getValue(RedStoneWireBlock.POWER) == strength) {
            return;
        }

        RedstoneWireTurbo previous = ACTIVE_WALK.get();
        if (previous != null && previous.level == level && previous.wire == wire) {
            previous.scheduleReentrantNeighborChanged(level, pos, current, source);
            return;
        }

        RedstoneWireTurbo walk = new RedstoneWireTurbo(wire, level);
        ACTIVE_WALK.set(walk);
        try {
            walk.start(pos, current, source);
        } finally {
            if (previous == null) {
                ACTIVE_WALK.remove();
            } else {
                ACTIVE_WALK.set(previous);
            }
        }
    }

    private void start(BlockPos pos, BlockState state, BlockPos source) {
        if (source != null && !source.equals(pos)) {
            UpdateNode trigger = new UpdateNode();
            trigger.self = source;
            trigger.parent = source;
            trigger.visited = true;
            nodeCache.put(source, trigger);
            identifyNode(level, trigger);
        }

        UpdateNode root = new UpdateNode();
        root.self = pos;
        root.parent = source == null ? pos : source;
        root.currentState = state;
        root.type = state.is(wire) ? UpdateNode.Type.REDSTONE : UpdateNode.Type.OTHER;
        root.visited = true;
        nodeCache.put(pos, root);
        propagateChanges(level, root, 0);
        breadthFirstWalk(level);
    }

    private static final int[] rs_neighbors =    {4, 5, 6, 7};
    private static final int[] rs_neighbors_up = {9, 11, 13, 15};
    private static final int[] rs_neighbors_dn = {8, 10, 12, 14};

    private BlockState calculateCurrentChanges(final Level worldIn, final UpdateNode upd)
    {
        BlockState state = upd.currentState;
        int neighborPower = 0;
        final int blockPower = ((RedstoneWirePower) wire).carpet$nonWireSignal(worldIn, upd.self);

        if (blockPower < 15) {
            if (upd.neighbor_nodes == null) {
                findNeighbors(worldIn, upd);
            }

            UpdateNode center_up = upd.neighbor_nodes[1];
            if (center_up == null) return state;
            boolean centerUpConducts = center_up.currentState.isRedstoneConductor(worldIn, center_up.self);

            for (int m=0; m<4; m++) {
                int n = rs_neighbors[m];

                UpdateNode neighbor = upd.neighbor_nodes[n];
                neighborPower = getMaxCurrentStrength(neighbor, neighborPower);

                boolean neighborConducts = neighbor.currentState.isRedstoneConductor(worldIn, neighbor.self);
                if (!neighborConducts) {
                    UpdateNode neighbor_down = upd.neighbor_nodes[rs_neighbors_dn[m]];
                    neighborPower = getMaxCurrentStrength(neighbor_down, neighborPower);
                } else if (!centerUpConducts) {
                    UpdateNode neighbor_up = upd.neighbor_nodes[rs_neighbors_up[m]];
                    neighborPower = getMaxCurrentStrength(neighbor_up, neighborPower);
                }
            }
        }

        int power = Math.max(blockPower, neighborPower - 1);
        BlockState live = worldIn.getBlockState(upd.self);
        if (live.is(wire) && live.getValue(RedStoneWireBlock.POWER) != power
                && setPower(worldIn, upd.self, live.setValue(RedStoneWireBlock.POWER, power))) {
            return worldIn.getBlockState(upd.self);
        }
        return live;
    }

    private static boolean setPower(Level level, BlockPos pos, BlockState state) {
        if (!level.setBlock(pos, state, Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_CLIENTS)) {
            return false;
        }
        updateNeighborShapes(level, pos, state);
        return true;
    }

    // Emit shape updates immediately with indirect updates still using Minecraft's queue.
    private static void updateNeighborShapes(Level level, BlockPos pos, BlockState state) {
        state.updateIndirectNeighbourShapes(level, pos, Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_CLIENTS);

        for (Direction dir : UPDATE_SHAPE_ORDER) {
            BlockPos neighborPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);

            BlockState newState = neighborState.updateShape(dir.getOpposite(), state, level, neighborPos, pos);
            Block.updateOrDestroy(neighborState, newState, level, neighborPos, Block.UPDATE_CLIENTS);
        }
    }

    private static int getMaxCurrentStrength(final UpdateNode upd, final int strength) {
        if (upd.type != UpdateNode.Type.REDSTONE) return strength;
        final int i = upd.currentState.getValue(RedStoneWireBlock.POWER);
        return i > strength ? i : strength;
    }
}
