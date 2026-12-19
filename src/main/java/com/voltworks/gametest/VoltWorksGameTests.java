package com.voltworks.gametest;

import com.voltworks.VoltWorks;
import com.voltworks.energy.VUData;
import com.voltworks.energy.VoltageTier;
import com.voltworks.item.WrenchItem;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Server-side integration tests executed by runGameTestServer in a real world. */
@GameTestHolder(VoltWorks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VoltWorksGameTests {
    private VoltWorksGameTests() {
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 150)
    public static void generatorCableBatBoxAndMachine(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(0, 1, 0);
        BlockPos firstCable = new BlockPos(1, 1, 0);
        BlockPos batBoxPos = new BlockPos(2, 1, 0);
        BlockPos secondCable = new BlockPos(2, 1, 1);
        BlockPos thirdCable = new BlockPos(1, 1, 1);
        BlockPos machinePos = new BlockPos(0, 1, 1);

        placeMachine(helper, generatorPos, Registration.GENERATOR.get(), Direction.NORTH);
        placeMachine(helper, batBoxPos, Registration.BATBOX.get(), Direction.SOUTH);
        placeMachine(helper, machinePos, Registration.MACERATOR.get(), Direction.NORTH);
        helper.setBlock(firstCable, Registration.INSULATED_CABLE.get());
        helper.setBlock(secondCable, Registration.INSULATED_CABLE.get());
        helper.setBlock(thirdCable, Registration.INSULATED_CABLE.get());
        machine(helper, generatorPos).setItem(0, new ItemStack(Items.COAL, 1));

        helper.runAfterDelay(45, () -> {
            MachineBlockEntity generator = machine(helper, generatorPos);
            MachineBlockEntity batBox = machine(helper, batBoxPos);
            MachineBlockEntity macerator = machine(helper, machinePos);
            check(helper, generator.isLit(), "Coal did not light the solid fuel generator");
            check(helper, macerator.getStoredVU() > 0,
                    "VU did not travel Generator -> cables -> BatBox -> Macerator");
            check(helper, batBox.getStoredVU() + macerator.getStoredVU() > 0,
                    "The LV network lost all transferred energy");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 40)
    public static void batBoxSidePortsAndLargeContainerData(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        placeMachine(helper, pos, Registration.BATBOX.get(), Direction.NORTH);
        MachineBlockEntity batBox = machine(helper, pos);
        batBox.getVuStorage().setStoredVU(40_000);

        int high = batBox.getContainerData().get(0);
        int low = batBox.getContainerData().get(1);
        check(helper, VUData.combine(high, low) == 40_000,
                "40,000 VU did not survive high/low ContainerData encoding");
        check(helper, VUData.combine(batBox.getContainerData().get(2),
                batBox.getContainerData().get(3)) == 40_000,
                "BatBox capacity did not survive ContainerData encoding");
        check(helper, batBox.receiveVU(Direction.SOUTH, VoltageTier.LV, 32, true) == 0,
                "Full BatBox accepted energy beyond its capacity");

        batBox.getVuStorage().setStoredVU(39_968);
        check(helper, batBox.receiveVU(Direction.SOUTH, VoltageTier.LV, 32, true) == 32,
                "BatBox must accept energy on its non-output side");
        check(helper, batBox.receiveVU(Direction.NORTH, VoltageTier.LV, 32, true) == 0,
                "BatBox output face accepted an input");
        check(helper, batBox.extractVU(Direction.NORTH, VoltageTier.LV, 32, true) == 32,
                "BatBox marked front did not output");
        check(helper, batBox.extractVU(Direction.SOUTH, VoltageTier.LV, 32, true) == 0,
                "BatBox non-output side extracted energy");
        helper.succeed();
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 260)
    public static void machineRecipesProcessInWorld(GameTestHelper helper) {
        BlockPos maceratorPos = new BlockPos(0, 1, 1);
        BlockPos extractorPos = new BlockPos(1, 1, 1);
        BlockPos compressorPos = new BlockPos(2, 1, 1);
        BlockPos furnacePos = new BlockPos(1, 2, 1);
        placeMachine(helper, maceratorPos, Registration.MACERATOR.get(), Direction.NORTH);
        placeMachine(helper, extractorPos, Registration.EXTRACTOR.get(), Direction.NORTH);
        placeMachine(helper, compressorPos, Registration.COMPRESSOR.get(), Direction.NORTH);
        placeMachine(helper, furnacePos, Registration.ELECTRIC_FURNACE.get(), Direction.NORTH);

        MachineBlockEntity macerator = machine(helper, maceratorPos);
        MachineBlockEntity extractor = machine(helper, extractorPos);
        MachineBlockEntity compressor = machine(helper, compressorPos);
        MachineBlockEntity furnace = machine(helper, furnacePos);
        macerator.getVuStorage().setStoredVU(4_000);
        extractor.getVuStorage().setStoredVU(4_000);
        compressor.getVuStorage().setStoredVU(4_000);
        furnace.getVuStorage().setStoredVU(4_000);
        macerator.setItem(0, new ItemStack(Registration.TIN_ORE_ITEM.get(), 1));
        extractor.setItem(0, new ItemStack(Registration.STICKY_RESIN.get(), 1));
        compressor.setItem(0, new ItemStack(Items.IRON_INGOT, 1));
        furnace.setItem(0, new ItemStack(Items.IRON_ORE, 1));

        helper.runAfterDelay(200, () -> {
            checkOutput(helper, macerator, Registration.TIN_DUST.get(), 2, "Macerator ore -> 2 dust");
            checkOutput(helper, extractor, Registration.RUBBER.get(), 3, "Extractor resin -> 3 rubber");
            checkOutput(helper, compressor, Registration.IRON_PLATE.get(), 1, "Compressor ingot -> plate");
            checkOutput(helper, furnace, Items.IRON_INGOT, 1, "Electric Furnace smelting recipe");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 40)
    public static void wrenchRotatesAndShiftRemovesMachine(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        placeMachine(helper, pos, Registration.GENERATOR.get(), Direction.NORTH);
        Player player = helper.makeMockPlayer();
        ItemStack wrench = new ItemStack(Registration.WRENCH.get(), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos absolute = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        UseOnContext context = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, wrench, hit);

        ((WrenchItem) Registration.WRENCH.get()).useOn(context);
        check(helper, helper.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "Wrench did not rotate the machine clockwise");

        player.setShiftKeyDown(true);
        ((WrenchItem) Registration.WRENCH.get()).useOn(context);
        check(helper, helper.getBlockState(pos).is(Blocks.AIR), "Shift-wrench did not remove the machine");
        helper.assertItemEntityPresent(Registration.GENERATOR_ITEM.get(), pos, 2.0);
        helper.succeed();
    }

    private static void placeMachine(GameTestHelper helper, BlockPos pos, Block block, Direction facing) {
        helper.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    private static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        BlockEntity entity = helper.getBlockEntity(pos);
        if (!(entity instanceof MachineBlockEntity machine)) {
            throw new IllegalStateException("Missing MachineBlockEntity at " + pos);
        }
        return machine;
    }

    private static void checkOutput(GameTestHelper helper, MachineBlockEntity machine,
                                    net.minecraft.world.item.Item item, int count, String description) {
        ItemStack output = machine.getItem(1);
        check(helper, output.is(item) && output.getCount() == count,
                description + " failed; output=" + output);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }
}
