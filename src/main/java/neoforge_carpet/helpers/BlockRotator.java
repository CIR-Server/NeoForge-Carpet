// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Adaptation: Carpet's `impendingFillSkipUpdates` rule is not part of this port, so the write in
// flipBlock() keeps a fixed "no neighbour update" flag instead of toggling that rule. The
// rotatorBlock dispenser behaviour is now ported on top of the same rotation helpers.
package neoforge_carpet.helpers;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Carpet's block rotator: the player-held cactus flip ({@code flippinCactus}) and the
 * dispenser-held cactus rotation ({@code rotatorBlock}).
 *
 * <p>Both features share {@link #flipBlock} / {@link #dispenserRotate} and the same per-block
 * rotation rules as upstream. The dispenser variant does not consume the cactus, exactly like
 * upstream.</p>
 */
public final class BlockRotator {
    private BlockRotator() {
    }

    public static boolean flipBlockWithCactus(BlockState state, Level world, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild || !CarpetSettings.flippinCactus.value()
                || !playerHoldsCactusMainhand(player)) {
            return false;
        }
        return flipBlock(state, world, player, hand, hit);
    }

    /**
     * rotatorBlock: rotates the block in front of the dispenser by one step.
     *
     * <p>Ported from upstream {@code BlockRotator#dispenserRotate}. Upstream asked
     * {@code PistonBlockInterface#publicShouldExtend} (a mixin around vanilla's protected
     * {@code PistonBaseBlock#getNeighborSignal}). This port has no such interface and 1.21.1 made
     * that method private, so the same neighbour/quasi-connectivity signal check is re-implemented
     * in {@link #pistonWouldExtend} instead of adding an accessor mixin.</p>
     */
    public static ItemStack dispenserRotate(BlockSource source, ItemStack stack) {
        Direction sourceFace = source.state().getValue(DispenserBlock.FACING);
        Level world = source.level();
        BlockPos blockpos = source.pos().relative(sourceFace);
        BlockState blockstate = world.getBlockState(blockpos);
        Block block = blockstate.getBlock();

        // Blocks that can be placed in all 6 or 4 rotations.
        if (block instanceof DirectionalBlock || block instanceof DispenserBlock) {
            Direction face = blockstate.getValue(DirectionalBlock.FACING);
            if (block instanceof PistonBaseBlock && (blockstate.getValue(PistonBaseBlock.EXTENDED)
                    || (pistonWouldExtend(world, blockpos, face)
                        && new PistonStructureResolver(world, blockpos, face, true).resolve()))) {
                // Do not rotate a piston that is extended or would extend right now.
                return stack;
            }
            Direction rotatedFace = face.getClockWise(sourceFace.getAxis());
            if (sourceFace.get3DDataValue() % 2 == 0 || rotatedFace == face) {
                // Flip to make blocks always rotate clockwise relative to the dispenser when the
                // dispenser index is even (the dispenser then faces the opposite direction).
                rotatedFace = rotatedFace.getOpposite();
            }
            world.setBlock(blockpos, blockstate.setValue(DirectionalBlock.FACING, rotatedFace),
                    Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS);
        } else if (block instanceof HorizontalDirectionalBlock) {
            // Blocks that can be placed in only 4 horizontal rotations.
            if (block instanceof BedBlock) {
                return stack;
            }
            Direction face = blockstate.getValue(HorizontalDirectionalBlock.FACING).getClockWise(Direction.Axis.Y);
            if (sourceFace == Direction.DOWN) {
                face = face.getOpposite();
            }
            world.setBlock(blockpos, blockstate.setValue(HorizontalDirectionalBlock.FACING, face),
                    Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS);
        } else if (block == Blocks.HOPPER) {
            Direction face = blockstate.getValue(HopperBlock.FACING);
            if (face != Direction.DOWN) {
                face = face.getClockWise(Direction.Axis.Y);
                world.setBlock(blockpos, blockstate.setValue(HopperBlock.FACING, face),
                        Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS);
            }
        }

        // Send a block update to the block that has just been rotated.
        world.neighborChanged(blockpos, block, source.pos());
        return stack;
    }

    /**
     * Equivalent of vanilla 1.21.1 {@code PistonBaseBlock#getNeighborSignal} (checked against the
     * compiled class with javap): direct neighbour signals ignoring the piston's own facing, a
     * signal on the block itself, then the quasi-connectivity check one block above.
     */
    private static boolean pistonWouldExtend(Level world, BlockPos pos, Direction facing) {
        for (Direction direction : Direction.values()) {
            if (direction != facing && world.hasSignal(pos.relative(direction), direction)) {
                return true;
            }
        }
        if (world.hasSignal(pos, Direction.DOWN)) {
            return true;
        }
        BlockPos above = pos.above();
        for (Direction direction : Direction.values()) {
            if (direction != Direction.DOWN && world.hasSignal(above.relative(direction), direction)) {
                return true;
            }
        }
        return false;
    }

    public static boolean flipBlock(BlockState state, Level world, Player player, InteractionHand hand,
                                    BlockHitResult hit) {
        Block block = state.getBlock();
        BlockPos pos = hit.getBlockPos();
        Vec3 hitVec = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction facing = hit.getDirection();
        BlockState newState = null;
        if ((block instanceof HorizontalDirectionalBlock || block instanceof BaseRailBlock) && !(block instanceof BedBlock)) {
            newState = state.rotate(Rotation.CLOCKWISE_90);
        } else if (block instanceof ObserverBlock || block instanceof EndRodBlock) {
            newState = state.setValue(DirectionalBlock.FACING, state.getValue(DirectionalBlock.FACING).getOpposite());
        } else if (block instanceof DispenserBlock) {
            newState = state.setValue(DispenserBlock.FACING, state.getValue(DispenserBlock.FACING).getOpposite());
        } else if (block instanceof PistonBaseBlock) {
            if (!state.getValue(PistonBaseBlock.EXTENDED)) {
                newState = state.setValue(DirectionalBlock.FACING, state.getValue(DirectionalBlock.FACING).getOpposite());
            }
        } else if (block instanceof SlabBlock) {
            if (state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE) {
                newState = state.setValue(SlabBlock.TYPE,
                        state.getValue(SlabBlock.TYPE) == SlabType.TOP ? SlabType.BOTTOM : SlabType.TOP);
            }
        } else if (block instanceof HopperBlock) {
            if (state.getValue(HopperBlock.FACING) != Direction.DOWN) {
                newState = state.setValue(HopperBlock.FACING, state.getValue(HopperBlock.FACING).getClockWise());
            }
        } else if (block instanceof StairBlock) {
            if ((facing == Direction.UP && hitVec.y == 1.0f) || (facing == Direction.DOWN && hitVec.y == 0.0f)) {
                newState = state.setValue(StairBlock.HALF,
                        state.getValue(StairBlock.HALF) == Half.TOP ? Half.BOTTOM : Half.TOP);
            } else {
                boolean turnCounterClockwise = switch (facing) {
                    case NORTH -> hitVec.x <= 0.5;
                    case SOUTH -> !(hitVec.x <= 0.5);
                    case EAST -> hitVec.z <= 0.5;
                    case WEST -> !(hitVec.z <= 0.5);
                    default -> false;
                };
                newState = state.rotate(turnCounterClockwise ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90);
            }
        } else if (block instanceof RotatedPillarBlock) {
            newState = state.setValue(RotatedPillarBlock.AXIS, switch (state.getValue(RotatedPillarBlock.AXIS)) {
                case X -> Direction.Axis.Z;
                case Y -> Direction.Axis.X;
                case Z -> Direction.Axis.Y;
            });
        }
        if (newState != null) {
            // 1024 is the same "no neighbour update" flag upstream uses for this flip.
            world.setBlock(pos, newState, Block.UPDATE_CLIENTS | 1024);
            world.setBlocksDirty(pos, state, newState);
            return true;
        }
        return false;
    }

    private static boolean playerHoldsCactusMainhand(Player player) {
        return player.getMainHandItem().getItem() == Items.CACTUS;
    }

    /** True when a player is holding a cactus in the offhand, i.e. placement should be flipped. */
    public static boolean flippinEligibility(Entity entity) {
        return CarpetSettings.flippinCactus.value()
                && entity instanceof Player player
                && player.getOffhandItem().getItem() == Items.CACTUS;
    }

    /**
     * rotatorBlock: vanilla has no dispense behaviour for cactus, so a cactus in a dispenser drops
     * the item. This behaviour is injected as the cactus behaviour instead; it only rotates while
     * the rule is on and falls back to vanilla's default dispensing when it is off.
     */
    public static class CactusDispenserBehaviour extends OptionalDispenseItemBehavior {
        @Override
        protected ItemStack execute(BlockSource source, ItemStack stack) {
            if (CarpetSettings.rotatorBlock.value()) {
                return BlockRotator.dispenserRotate(source, stack);
            }
            return super.execute(source, stack);
        }
    }
}
