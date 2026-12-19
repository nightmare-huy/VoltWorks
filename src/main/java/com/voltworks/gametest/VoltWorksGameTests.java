package com.voltworks.gametest;

import com.voltworks.VoltWorks;
import com.voltworks.energy.VUData;
import com.voltworks.energy.VoltageTier;
import com.voltworks.block.CableBlock;
import com.voltworks.energy.VUCapability;
import com.voltworks.item.WrenchItem;
import com.voltworks.network.CableBlockEntity;
import com.voltworks.network.VoltNetworkManager;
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

import java.util.List;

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

        helper.runAfterDelay(120, () -> {
            MachineBlockEntity generator = machine(helper, generatorPos);
            MachineBlockEntity batBox = machine(helper, batBoxPos);
            MachineBlockEntity macerator = machine(helper, machinePos);
            check(helper, generator.isLit(), "Coal did not light the solid fuel generator");
            if (macerator.getStoredVU() <= 0) {
                StringBuilder diag = new StringBuilder();
                for (BlockPos cable : List.of(firstCable, secondCable, thirdCable)) {
                    diag.append(cable).append('{');
                    for (Direction dir : Direction.values()) {
                        diag.append(dir.getSerializedName().charAt(0))
                                .append(CableBlock.conductsTowards(helper.getLevel(), cable, dir) ? '+' : '-');
                    }
                    diag.append(helper.getBlockEntity(cable) instanceof CableBlockEntity ? "}be " : "}NOBE ");
                }
                diag.append(VoltNetworkManager.debugSummary(helper.getLevel()));
                diag.append(" genCap=").append(generator
                        .getCapability(VUCapability.VU_STORAGE, Direction.EAST).isPresent());
                check(helper, false,
                        "VU did not travel Generator -> cables -> BatBox -> Macerator"
                                + " [gen=" + generator.getStoredVU()
                                + " batbox=" + batBox.getStoredVU()
                                + " macerator=" + macerator.getStoredVU()
                                + "] " + diag);
            }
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

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 60)
    public static void wrenchCyclesSidesAndMovesBatBoxOutput(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(0, 1, 1);
        BlockPos batBoxPos = new BlockPos(2, 1, 1);
        placeMachine(helper, generatorPos, Registration.GENERATOR.get(), Direction.NORTH);
        placeMachine(helper, batBoxPos, Registration.BATBOX.get(), Direction.NORTH);
        MachineBlockEntity generator = machine(helper, generatorPos);
        MachineBlockEntity batBox = machine(helper, batBoxPos);
        Player player = helper.makeMockPlayer();
        ItemStack wrench = new ItemStack(Registration.WRENCH.get(), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);

        BlockPos absoluteGenerator = helper.absolutePos(generatorPos);
        BlockHitResult generatorHit = new BlockHitResult(Vec3.atCenterOf(absoluteGenerator),
                Direction.NORTH, absoluteGenerator, false);
        UseOnContext generatorContext = new UseOnContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, wrench, generatorHit);
        WrenchItem wrenchItem = (WrenchItem) Registration.WRENCH.get();

        // Generator sides default to Output; the cycle is Output -> Disabled -> Input.
        wrenchItem.useOn(generatorContext);
        check(helper, generator.getSideMode(Direction.NORTH) == com.voltworks.energy.SideMode.DISABLED,
                "Wrench did not cycle the generator side to Disabled");
        check(helper, !generator.canExtract(Direction.NORTH),
                "Disabled generator side still extracts energy");
        wrenchItem.useOn(generatorContext);
        check(helper, generator.getSideMode(Direction.NORTH) == com.voltworks.energy.SideMode.INPUT,
                "Wrench did not cycle the generator side to Input");

        // BatBox: clicking a face moves the single output port there.
        BlockPos absoluteBatBox = helper.absolutePos(batBoxPos);
        BlockHitResult batBoxHit = new BlockHitResult(Vec3.atCenterOf(absoluteBatBox),
                Direction.SOUTH, absoluteBatBox, false);
        UseOnContext batBoxContext = new UseOnContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, wrench, batBoxHit);
        wrenchItem.useOn(batBoxContext);
        check(helper, batBox.getOutputFace() == Direction.SOUTH,
                "BatBox output port did not move to the clicked face");
        batBox.getVuStorage().setStoredVU(1_000);
        check(helper, batBox.extractVU(Direction.SOUTH, VoltageTier.LV, 32, true) == 32,
                "BatBox moved output face does not extract");
        check(helper, batBox.extractVU(Direction.NORTH, VoltageTier.LV, 32, true) == 0,
                "BatBox old output face still extracts after the move");
        check(helper, batBox.receiveVU(Direction.NORTH, VoltageTier.LV, 32, true) == 32,
                "BatBox old output face did not become an input");

        // Shift+RMB toggles auto-eject.
        player.setShiftKeyDown(true);
        wrenchItem.useOn(generatorContext);
        check(helper, generator.isAutoEject(), "Shift+wrench did not enable auto-eject");
        wrenchItem.useOn(generatorContext);
        check(helper, !generator.isAutoEject(), "Second shift+wrench did not disable auto-eject");
        helper.succeed();
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 120)
    public static void upgradeSlotsExtendCapacityAndAutoEject(GameTestHelper helper) {
        BlockPos machinePos = new BlockPos(0, 1, 1);
        BlockPos chestPos = new BlockPos(1, 1, 1);
        placeMachine(helper, machinePos, Registration.MACERATOR.get(), Direction.NORTH);
        helper.setBlock(chestPos, Blocks.CHEST.defaultBlockState());
        MachineBlockEntity macerator = machine(helper, machinePos);
        check(helper, macerator.getMaxVU() == 4_000, "Base machine capacity changed");

        macerator.setItem(MachineBlockEntity.UPGRADE_SLOT_1, new ItemStack(Registration.ENERGY_UPGRADE.get()));
        macerator.setItem(MachineBlockEntity.UPGRADE_SLOT_2, new ItemStack(Registration.ENERGY_UPGRADE.get()));
        check(helper, macerator.getMaxVU() == 24_000,
                "Energy upgrades did not add10,000 VU each");
        macerator.setItem(MachineBlockEntity.UPGRADE_SLOT_1, ItemStack.EMPTY);
        check(helper, macerator.getMaxVU() == 14_000,
                "Removing an Energy upgrade did not restore capacity");

        macerator.setItem(1, new ItemStack(Registration.TIN_DUST.get(), 4));
        macerator.toggleAutoEject();
        helper.runAfterDelay(10, () -> {
            BlockEntity chestEntity = helper.getBlockEntity(chestPos);
            check(helper, chestEntity instanceof net.minecraft.world.Container container,
                    "Adjacent chest has no container");
            net.minecraft.world.Container container = (net.minecraft.world.Container) chestEntity;
            boolean moved = false;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (container.getItem(slot).is(Registration.TIN_DUST.get())) {
                    moved = true;
                    break;
                }
            }
            check(helper, moved, "Auto-eject did not move output into the adjacent chest");
            check(helper, macerator.getItem(1).isEmpty(), "Auto-eject left output behind");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 300)
    public static void furnaceBatchSmeltsEightPerCycle(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        placeMachine(helper, pos, Registration.ELECTRIC_FURNACE.get(), Direction.NORTH);
        MachineBlockEntity furnace = machine(helper, pos);
        furnace.getVuStorage().setStoredVU(4_000);
        furnace.setItem(0, new ItemStack(Items.IRON_ORE, 16));
        furnace.cycleBatchMode();
        check(helper, furnace.getBatchMode() == 1, "Batch toggle did not select size8");

        helper.runAfterDelay(150, () -> {
            ItemStack output = furnace.getItem(1);
            check(helper, output.is(Items.IRON_INGOT) && output.getCount() == 8,
                    "Batch cycle did not smelt exactly8 iron ingots; output=" + output);
            check(helper, furnace.getItem(0).getCount() == 8,
                    "Batch cycle consumed the wrong number of inputs");
            helper.succeed();
        });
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
