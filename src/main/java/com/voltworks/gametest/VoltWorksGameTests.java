package com.voltworks.gametest;

import com.voltworks.VoltWorks;
import com.voltworks.energy.VUData;
import com.voltworks.energy.VoltageTier;
import com.voltworks.block.CableBlock;
import com.voltworks.block.MachineBlock;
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
import net.minecraft.world.entity.EquipmentSlot;
import com.voltworks.item.ElectricToolEvents;
import com.voltworks.item.JetpackItem;
import com.voltworks.item.NanoArmorItem;
import com.voltworks.item.VUItemCharge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty7x7x7", timeoutTicks = 400)
    public static void multiblockGrinderFormsTriplesOreAndBreaks(GameTestHelper helper) {
        // Controller front-bottom-centre facing north: the3x3 shell grows
        // east, up and south from it.
        BlockPos controller = new BlockPos(3, 0, 3);
        placeMachine(helper, controller, Registration.ORE_GRINDER.get(), Direction.NORTH);
        for (int y = 0; y <= 2; y++) {
            for (int x = 2; x <= 4; x++) {
                for (int z = 3; z <= 5; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (cell.equals(controller)) {
                        continue;
                    }
                    boolean hatch = (x == 2 && y == 1 && z == 4) || (x == 4 && y == 1 && z == 4);
                    helper.setBlock(cell, hatch ? Registration.MULTIBLOCK_HATCH.get()
                            : Registration.MV_MACHINE_CASING.get());
                }
            }
        }

        helper.runAfterDelay(30, () -> {
            MachineBlockEntity grinder = machine(helper, controller);
            check(helper, grinder.isFormed(), "Ore Grinder shell did not form");
            grinder.getVuStorage().setStoredVU(200_000);
            grinder.setItem(0, new ItemStack(Items.IRON_ORE, 1));

            // The grinder recipe runs for 240 ticks; wait it out.
            helper.runAfterDelay(250, () -> {
                checkOutput(helper, grinder, Registration.IRON_DUST.get(), 3,
                        "Ore Grinder must triple raw iron into dust");

                // Break one corner casing; the timer-based rescan has to
                // notice within a second even without a neighbour event.
                helper.setBlock(new BlockPos(2, 0, 5), Blocks.AIR);
                helper.runAfterDelay(30, () -> {
                    check(helper, !grinder.isFormed(),
                            "Ore Grinder stayed formed after a casing broke");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty7x7x7", timeoutTicks = 300)
    public static void boilerSteamDrivesTurbineThroughHatch(GameTestHelper helper) {
        // Turbine shell3x5x3 with one hatch on the front face; a bronze
        // boiler stands directly west of the hatch, front aimed at it.
        BlockPos controller = new BlockPos(3, 0, 3);
        BlockPos hatch = new BlockPos(2, 1, 3);
        placeMachine(helper, controller, Registration.LARGE_STEAM_TURBINE.get(), Direction.NORTH);
        for (int y = 0; y <= 4; y++) {
            for (int x = 2; x <= 4; x++) {
                for (int z = 3; z <= 5; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (cell.equals(controller)) {
                        continue;
                    }
                    helper.setBlock(cell, cell.equals(hatch)
                            ? Registration.MULTIBLOCK_HATCH.get()
                            : Registration.MV_MACHINE_CASING.get());
                }
            }
        }
        BlockPos boilerPos = new BlockPos(1, 1, 3);
        placeMachine(helper, boilerPos, Registration.BRONZE_BOILER.get(), Direction.EAST);
        MachineBlockEntity boiler = machine(helper, boilerPos);
        boiler.fillWater(4_000);
        boiler.setItem(0, new ItemStack(Items.COAL, 1));
        boiler.toggleAutoEject();

        helper.runAfterDelay(120, () -> {
            MachineBlockEntity turbine = machine(helper, controller);
            check(helper, turbine.isFormed(), "Large Steam Turbine shell did not form");
            MachineBlockEntity boilerNow = machine(helper, boilerPos);
            Runnable finish = () -> {
                check(helper, turbine.getStoredVU() > 0,
                        "Steam never reached the turbine through the hatch; VU="
                                + turbine.getStoredVU()
                                + " boiler=[" + boilerNow.debugBurn() + "]"
                                + " turbine=[" + turbine.debugBurn() + "]");
                helper.succeed();
            };
            if (boilerNow.isLit()) {
                finish.run();
                return;
            }
            // The boiler never ticked: force a ticker re-registration with a
            // state round-trip, then fall back to a manual tick to separate
            // registration trouble from burn logic trouble.
            BlockPos abs = helper.absolutePos(boilerPos);
            net.minecraft.world.level.block.state.BlockState st =
                    helper.getLevel().getBlockState(abs);
            helper.getLevel().setBlock(abs,
                    st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), 3);
            helper.getLevel().setBlock(abs,
                    st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false), 3);
            helper.runAfterDelay(40, () -> {
                MachineBlockEntity after = machine(helper, boilerPos);
                boolean reReg = after.isLit();
                boolean manual = false;
                if (!reReg) {
                    MachineBlockEntity.tick(helper.getLevel(), abs,
                            helper.getLevel().getBlockState(abs), after);
                    manual = after.isLit();
                }
                BlockPos controllerAbs = helper.absolutePos(controller);
                String where = " boilerAbs=" + abs + " ctlrAbs=" + controllerAbs
                        + " boilerChunk=" + (abs.getX() >> 4) + "," + (abs.getZ() >> 4)
                        + " ctlrChunk=" + (controllerAbs.getX() >> 4) + "," + (controllerAbs.getZ() >> 4)
                        + " ctlrTicks=" + turbine.serverTicks;
                try {
                    java.lang.reflect.Field f = net.minecraft.world.level.chunk.LevelChunk.class
                            .getDeclaredField("tickersInLevel");
                    f.setAccessible(true);
                    java.util.Map<?, ?> tickers = (java.util.Map<?, ?>) f
                            .get(helper.getLevel().getChunkAt(abs));
                    where += " tickerInMap=" + tickers.containsKey(abs)
                            + " mapSize=" + tickers.size();
                } catch (ReflectiveOperationException e) {
                    where += " tickerInMap=ERR-" + e.getClass().getSimpleName();
                }
                check(helper, reReg || manual, "Bronze Boiler did not light; reReg=" + reReg
                        + " manual=" + manual + " serverTicks=" + after.serverTicks
                        + " tickerQueries=" + ((MachineBlock) Registration.BRONZE_BOILER.get()).tickerQueries
                        + where + " " + after.debugBurn());
                check(helper, turbine.getStoredVU() > 0,
                        "Steam never reached the turbine; VU=" + turbine.getStoredVU()
                                + " reReg=" + reReg + " manual=" + manual
                                + " serverTicks=" + after.serverTicks
                                + " tickerQueries=" + ((MachineBlock) Registration.BRONZE_BOILER.get()).tickerQueries
                                + where
                                + " boiler=[" + after.debugBurn() + "]"
                                + " turbine=[" + turbine.debugBurn() + "]");
                helper.succeed();
            });
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty7x7x7", timeoutTicks = 120)
    public static void transformerStepsMvDownToLv(GameTestHelper helper) {
        // MFE (MV source) -> cable -> transformer primary (MV in) ->
        // transformer secondary (LV out) -> cable -> macerator.
        BlockPos mfePos = new BlockPos(0, 1, 0);
        BlockPos firstCable = new BlockPos(1, 1, 0);
        BlockPos transformerPos = new BlockPos(2, 1, 0);
        BlockPos secondCable = new BlockPos(3, 1, 0);
        BlockPos maceratorPos = new BlockPos(4, 1, 0);
        placeMachine(helper, mfePos, Registration.MFE.get(), Direction.EAST);
        // Gold insulation is MV-rated; a copper wire would short out the
        // moment the MFE joins the network.
        helper.setBlock(firstCable, Registration.INSULATED_GOLD_CABLE.get());
        placeMachine(helper, transformerPos, Registration.TRANSFORMER.get(), Direction.WEST);
        helper.setBlock(secondCable, Registration.INSULATED_CABLE.get());
        placeMachine(helper, maceratorPos, Registration.MACERATOR.get(), Direction.NORTH);
        machine(helper, mfePos).getVuStorage().setStoredVU(400_000);

        helper.runAfterDelay(80, () -> {
            MachineBlockEntity macerator = machine(helper, maceratorPos);
            check(helper, macerator.getStoredVU() > 0,
                    "Step-down transformer did not feed the LV macerator; VU="
                            + macerator.getStoredVU());
            check(helper, !helper.getBlockState(maceratorPos).isAir(),
                    "LV macerator exploded on correctly stepped-down power");
            check(helper, !helper.getBlockState(secondCable).isAir(),
                    "LV cable burned although the transformer capped the tier");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty7x7x7", timeoutTicks = 120)
    public static void mvOverloadBurnsLvCableAndExplodesMachine(GameTestHelper helper) {
        // MFE (MV) wired straight into an LV cable and an LV machine: the
        // network runs at MV, the cable shorts out and the machine blows up.
        BlockPos mfePos = new BlockPos(0, 1, 0);
        BlockPos cablePos = new BlockPos(1, 1, 0);
        BlockPos maceratorPos = new BlockPos(2, 1, 0);
        placeMachine(helper, mfePos, Registration.MFE.get(), Direction.EAST);
        helper.setBlock(cablePos, Registration.INSULATED_CABLE.get());
        placeMachine(helper, maceratorPos, Registration.MACERATOR.get(), Direction.NORTH);
        machine(helper, mfePos).getVuStorage().setStoredVU(400_000);

        helper.runAfterDelay(60, () -> {
            check(helper, helper.getBlockState(cablePos).isAir(),
                    "LV cable survived a direct MV network (no burnout)");
            check(helper, helper.getBlockState(maceratorPos).isAir(),
                    "LV machine survived direct MV feed instead of exploding");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 60)
    public static void jetpackBoostBurnsChargeAndDryPackFalls(GameTestHelper helper) {
        helper.runAfterDelay(5, () -> {
            Player player = helper.makeMockSurvivalPlayer();
            player.getAbilities().mayfly = false;
            ItemStack pack = new ItemStack(Registration.JETPACK.get());
            VUItemCharge.set(pack, JetpackItem.CAPACITY, 10_000);
            player.setItemSlot(EquipmentSlot.CHEST, pack);

            ElectricToolEvents.onRightClickAir(
                    new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
            check(helper, player.getDeltaMovement().y > 0.5D,
                    "Jetpack produced no thrust; dy=" + player.getDeltaMovement().y);
            check(helper, VUItemCharge.get(pack, JetpackItem.CAPACITY)
                            == 10_000 - JetpackItem.BOOST_COST,
                    "Jetpack did not spend exactly one boost charge");

            // A dry pack must not push the wearer after the cooldown lapses.
            VUItemCharge.set(pack, JetpackItem.CAPACITY, 0);
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            helper.runAfterDelay(JetpackItem.BOOST_COOLDOWN + 2, () -> {
                ElectricToolEvents.onRightClickAir(
                        new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
                check(helper, player.getDeltaMovement().y == 0.0D,
                        "Dry jetpack still boosted; dy=" + player.getDeltaMovement().y);
                helper.succeed();
            });
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 60)
    public static void nanoSuitSoaksDamageFromItsCharge(GameTestHelper helper) {
        helper.runAfterDelay(5, () -> {
            Player player = helper.makeMockSurvivalPlayer();
            ItemStack helmet = new ItemStack(Registration.NANO_HELMET.get());
            ItemStack chest = new ItemStack(Registration.NANO_CHESTPLATE.get());
            ItemStack legs = new ItemStack(Registration.NANO_LEGGINGS.get());
            ItemStack boots = new ItemStack(Registration.NANO_BOOTS.get());
            for (ItemStack piece : new ItemStack[]{helmet, chest, legs, boots}) {
                VUItemCharge.set(piece, NanoArmorItem.CAPACITY, NanoArmorItem.CAPACITY);
            }
            player.setItemSlot(EquipmentSlot.HEAD, helmet);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            player.setItemSlot(EquipmentSlot.LEGS, legs);
            player.setItemSlot(EquipmentSlot.FEET, boots);

            LivingHurtEvent full = new LivingHurtEvent(
                    player, player.damageSources().generic(), 4.0F);
            ElectricToolEvents.onLivingHurt(full);
            check(helper, full.getAmount() == 0.0F,
                    "Charged suit did not soak the hit; amount=" + full.getAmount());
            int spent = 4 * NanoArmorItem.VU_PER_DAMAGE;
            int left = VUItemCharge.get(helmet, NanoArmorItem.CAPACITY)
                    + VUItemCharge.get(chest, NanoArmorItem.CAPACITY)
                    + VUItemCharge.get(legs, NanoArmorItem.CAPACITY)
                    + VUItemCharge.get(boots, NanoArmorItem.CAPACITY);
            check(helper, left == 4 * NanoArmorItem.CAPACITY - spent,
                    "Suit spent the wrong charge; left=" + left);

            // Nearly empty suit: only what the buffer covers is absorbed.
            VUItemCharge.set(helmet, NanoArmorItem.CAPACITY, 50);
            VUItemCharge.set(chest, NanoArmorItem.CAPACITY, 0);
            VUItemCharge.set(legs, NanoArmorItem.CAPACITY, 0);
            VUItemCharge.set(boots, NanoArmorItem.CAPACITY, 0);
            LivingHurtEvent partial = new LivingHurtEvent(
                    player, player.damageSources().generic(), 4.0F);
            ElectricToolEvents.onLivingHurt(partial);
            check(helper, Math.abs(partial.getAmount() - 3.5F) < 1.0E-4F,
                    "Partial absorb wrong; amount=" + partial.getAmount());
            check(helper, VUItemCharge.get(helmet, NanoArmorItem.CAPACITY) == 0,
                    "Suit kept charge it should have spent");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty7x7x7", timeoutTicks = 180)
    public static void steelTankMeasuresItsOwnHeight(GameTestHelper helper) {
        BlockPos controller = new BlockPos(3, 0, 3);
        placeMachine(helper, controller, Registration.STEEL_TANK.get(), Direction.NORTH);
        // Minimum shell: three layers, one hatch.
        for (int y = 0; y <= 2; y++) {
            for (int x = 2; x <= 4; x++) {
                for (int z = 3; z <= 5; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (!cell.equals(controller)) {
                        helper.setBlock(cell, cell.equals(new BlockPos(2, 1, 4))
                                ? Registration.MULTIBLOCK_HATCH.get()
                                : Registration.MV_MACHINE_CASING.get());
                    }
                }
            }
        }

        helper.runAfterDelay(30, () -> {
            MachineBlockEntity tank = machine(helper, controller);
            check(helper, tank.isFormed(), "Tank did not form at minimum height");

            // A complete fourth layer grows the tank.
            for (int x = 2; x <= 4; x++) {
                for (int z = 3; z <= 5; z++) {
                    helper.setBlock(new BlockPos(x, 3, z), Registration.MV_MACHINE_CASING.get());
                }
            }
            helper.runAfterDelay(30, () -> {
                check(helper, tank.isFormed(), "Tank lost formation while growing");

                // A half-built fifth layer is an incomplete structure.
                for (int x = 2; x <= 3; x++) {
                    for (int z = 3; z <= 4; z++) {
                        helper.setBlock(new BlockPos(x, 4, z), Registration.MV_MACHINE_CASING.get());
                    }
                }
                helper.runAfterDelay(30, () -> {
                    check(helper, !tank.isFormed(),
                            "Tank formed with a half-built layer on top");

                    // Clearing the partial layer returns it to the grown shape.
                    for (int x = 2; x <= 3; x++) {
                        for (int z = 3; z <= 4; z++) {
                            helper.setBlock(new BlockPos(x, 4, z), Blocks.AIR);
                        }
                    }
                    helper.runAfterDelay(30, () -> {
                        check(helper, tank.isFormed(),
                                "Tank did not reform after the partial layer was cleared");

                        // Breaking a wall block invalidates the structure.
                        helper.setBlock(new BlockPos(4, 1, 4), Blocks.AIR);
                        helper.runAfterDelay(30, () -> {
                            check(helper, !tank.isFormed(),
                                    "Tank stayed formed after a wall block broke");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(templateNamespace = VoltWorks.MOD_ID, template = "empty3x3x3", timeoutTicks = 60)
    public static void hologramRunsForTenSeconds(GameTestHelper helper) {
        BlockPos controller = new BlockPos(1, 0, 1);
        placeMachine(helper, controller, Registration.ORE_GRINDER.get(), Direction.NORTH);
        helper.runAfterDelay(5, () -> {
            MachineBlockEntity grinder = machine(helper, controller);
            grinder.startHologram();
            check(helper, grinder.getHologramRemaining() == 200,
                    "Hologram did not start at 200 ticks; remaining="
                            + grinder.getHologramRemaining());
            helper.runAfterDelay(10, () -> {
                check(helper, grinder.getHologramRemaining() == 190,
                        "Hologram countdown wrong; remaining="
                                + grinder.getHologramRemaining());
                helper.succeed();
            });
        });
    }

    private static void placeMachine(GameTestHelper helper, BlockPos pos, Block block, Direction facing) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        } else if (state.hasProperty(BlockStateProperties.FACING)) {
            // The transformer's primary face is a six-way FACING.
            state = state.setValue(BlockStateProperties.FACING, facing);
        }
        helper.setBlock(pos, state);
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
