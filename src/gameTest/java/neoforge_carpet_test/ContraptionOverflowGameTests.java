package neoforge_carpet_test;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.saw.SawMovementBehaviour;
import com.simibubi.create.content.logistics.funnel.FunnelMovementBehaviour;
import neoforge_carpet.compat.CreateContraptionOverflow;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ContraptionOverflowGameTests {
    @GameTest(template = "hopper_counter", batch = "overflow_same_id")
    public static void selectiveOverflow(GameTestHelper test) throws Exception {
        if (ModList.get().isLoaded("create")) Fixture.run(test);
        test.succeed();
    }

    private static final class Fixture {
        static void run(GameTestHelper test) throws Exception {
            var level = test.getLevel();
            var rule = CarpetSettings.createContraptionOverflow;
            String old = rule.value();
            var at = test.absolutePos(new BlockPos(1, 3, 1));
            var area = new AABB(at);
            var state = Blocks.BARREL.defaultBlockState();
            var info = new StructureBlockInfo(BlockPos.ZERO, state, new CompoundTag());
            var contraption = new BearingContraption(false, Direction.UP);
            var context = new MovementContext(level, info, contraption);
            context.position = Vec3.atCenterOf(at);
            context.motion = Vec3.ZERO;
            var manager = contraption.getStorage();
            for (int n = 0; n < 2; n++) {
                var pos = at.offset(n, 3, 0);
                test.assertTrue(level.isEmptyBlock(pos), "mounted storage fixture obstructed");
                level.setBlock(pos, state, 3);
                try {
                    manager.addBlock(level, state, pos, new BlockPos(n, 0, 0), (BarrelBlockEntity) level.getBlockEntity(pos));
                } finally {
                    level.removeBlock(pos, false);
                }
            }
            manager.initialize();
            var storage = manager.getAllItems();
            var actor = new MovementBehaviour() {};
            try {
                var server = level.getServer();
                int result = server.getCommands().getDispatcher().execute("carpet create contraptionOverflow voidSameId",
                        server.createCommandSourceStack());
                test.assertTrue(result > 0 && rule.value().equals("voidSameId"), "overflow choice not registered");
                test.assertTrue(storage.getSlots() == 54, "expected two real mounted barrels, got slots " + storage.getSlots());
                for (int i = 0; i < 53; i++) storage.setStackInSlot(i, new ItemStack(Items.COBBLESTONE, 64));
                var extra = new ItemStack(Items.COBBLESTONE, 8);
                test.assertTrue(CreateContraptionOverflow.afterInsert(storage, extra, false, context) == extra,
                        "second barrel still has room");
                storage.setStackInSlot(53, new ItemStack(Items.COBBLESTONE, 61));
                actor.collectOrDropItem(context, extra.copy());
                test.assertTrue(storage.getStackInSlot(53).getCount() == 64 && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                        "partial insert must store 3 and discard only the remaining 5");
                test.assertTrue(CreateContraptionOverflow.afterInsert(storage, extra, true, context) == extra,
                        "simulation destroyed overflow");
                var named = extra.copy();
                named.set(DataComponents.CUSTOM_NAME, Component.literal("same registry ID"));
                new SawMovementBehaviour().dropItemFromCutTree(context, at, named);
                test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "saw did not use item ID");
                var logs = new ItemStack(Items.OAK_LOG, 4);
                actor.collectOrDropItem(context, logs);
                var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.OAK_LOG), "unrelated ID lost");
                var incoming = new ItemEntity(level, context.position.x, context.position.y, context.position.z, extra.copy());
                level.addFreshEntity(incoming);
                var collect = FunnelMovementBehaviour.class.getDeclaredMethod("succ", MovementContext.class, BlockPos.class);
                collect.setAccessible(true);
                collect.invoke(FunnelMovementBehaviour.andesite(), context, at);
                test.assertTrue(incoming.isRemoved() && !drops.getFirst().isRemoved(), "moving funnel ID check");
                storage.extractItem(0, 8, false);
                actor.collectOrDropItem(context, extra.copy());
                test.assertTrue(storage.getStackInSlot(0).getCount() == 64 && extra.getCount() == 8, "new space not reused");
                var bare = new BearingContraption(false, Direction.UP);
                bare.getStorage().initialize();
                test.assertTrue(CreateContraptionOverflow.afterInsert(bare.getStorage().getAllItems(), extra, false,
                        new MovementContext(level, info, bare)) == extra, "no mounted container");
                for (String mode : new String[]{"drop", "pause"}) {
                    rule.applyForSession(mode);
                    test.assertTrue(CreateContraptionOverflow.afterInsert(storage, extra, false, context) == extra,
                            "altered existing mode " + mode);
                }
            } finally {
                rule.applyForSession(old);
                for (var item : level.getEntitiesOfClass(ItemEntity.class, area)) item.discard();
            }
        }
    }
}
