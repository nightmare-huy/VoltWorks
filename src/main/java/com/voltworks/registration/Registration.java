package com.voltworks.registration;

import com.voltworks.VoltWorks;
import com.voltworks.block.CableBlock;
import com.voltworks.energy.VoltageTier;
import com.voltworks.block.GeothermalGeneratorBlock;
import com.voltworks.block.GeothermalGeneratorBlockEntity;
import com.voltworks.block.SolarPanelBlock;
import com.voltworks.block.SolarPanelBlockEntity;
import com.voltworks.block.TransformerBlock;
import com.voltworks.block.TransformerBlockEntity;
import com.voltworks.block.GelwoodSaplingBlock;
import com.voltworks.block.MachineBlock;
import com.voltworks.block.MultiblockControllerBlock;
import com.voltworks.block.MultiblockHatch;
import com.voltworks.item.BatPackItem;
import com.voltworks.item.BatteryItem;
import com.voltworks.item.ElectricChainsawItem;
import com.voltworks.item.GuideBookItem;
import com.voltworks.item.JetpackItem;
import com.voltworks.item.LappackItem;
import com.voltworks.item.MiningDrillItem;
import com.voltworks.item.MiningLaserItem;
import com.voltworks.item.NanoArmorItem;
import com.voltworks.item.MultiToolItem;
import com.voltworks.item.OreScannerItem;
import com.voltworks.item.SoftMalletItem;
import com.voltworks.item.TreeTapItem;
import com.voltworks.item.UpgradeItem;
import com.voltworks.item.VoltBlockItem;
import com.voltworks.item.WireCuttersItem;
import com.voltworks.item.WrenchItem;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.machine.MachineType;
import com.voltworks.machine.MultiblockControllerBlockEntity;
import com.voltworks.machine.MultiblockHatchBlockEntity;
import com.voltworks.menu.MachineMenu;
import com.voltworks.network.CableBlockEntity;
import com.voltworks.recipe.MachineRecipe;
import com.voltworks.recipe.MachineRecipeSerializer;
import com.voltworks.world.GelwoodTreeFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public final class Registration {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VoltWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VoltWorks.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VoltWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, VoltWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, VoltWorks.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, VoltWorks.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, VoltWorks.MOD_ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, VoltWorks.MOD_ID);

    public static final RegistryObject<Block> TIN_ORE = block("tin_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_ORE)));
    public static final RegistryObject<Block> DEEPSLATE_TIN_ORE = block("deepslate_tin_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_IRON_ORE)));
    public static final RegistryObject<Block> TIN_BLOCK = block("tin_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
    public static final RegistryObject<Block> BRONZE_BLOCK = block("bronze_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
    public static final RegistryObject<Block> COAL_BLOCK = block("coal_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.COAL_BLOCK)));
    public static final RegistryObject<Block> BASIC_MACHINE_CASING = block("basic_machine_casing",
            () -> new Block(machineProperties()));

    public static final RegistryObject<Block> GELWOOD_SAPLING = block("gelwood_sapling",
            () -> new GelwoodSaplingBlock(BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING)));
    public static final RegistryObject<Block> GELWOOD_LOG = block("gelwood_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LOG)));
    public static final RegistryObject<Block> GELWOOD_LEAVES = block("gelwood_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES)));

    public static final RegistryObject<Block> COPPER_CABLE = block("copper_cable",
            () -> new CableBlock(false, cableProperties()));
    public static final RegistryObject<Block> INSULATED_CABLE = block("insulated_cable",
            () -> new CableBlock(true, cableProperties()));
    public static final RegistryObject<Block> GOLD_CABLE = block("gold_cable",
            () -> new CableBlock(false, VoltageTier.MV, cableProperties()));
    public static final RegistryObject<Block> INSULATED_GOLD_CABLE = block("insulated_gold_cable",
            () -> new CableBlock(true, VoltageTier.MV, cableProperties()));
    public static final RegistryObject<Block> TRANSFORMER = block("transformer",
            () -> new TransformerBlock(machineProperties()));

    public static final RegistryObject<Block> GENERATOR = machine("solid_fuel_generator", MachineType.GENERATOR);
    public static final RegistryObject<Block> BATBOX = machine("batbox", MachineType.BATBOX);
    public static final RegistryObject<Block> MFE = machine("mfe", MachineType.MFE);

    // MV generators: lava-fired geothermal and the daytime solar panel.
    public static final RegistryObject<Block> GEOTHERMAL_GENERATOR = block("geothermal_generator",
            () -> new GeothermalGeneratorBlock(machineProperties()));
    public static final RegistryObject<Block> SOLAR_PANEL = block("solar_panel",
            () -> new SolarPanelBlock(machineProperties()));
    public static final RegistryObject<Block> ELECTRIC_FURNACE = machine("electric_furnace", MachineType.ELECTRIC_FURNACE);
    public static final RegistryObject<Block> MACERATOR = machine("macerator", MachineType.MACERATOR);
    public static final RegistryObject<Block> EXTRACTOR = machine("extractor", MachineType.EXTRACTOR);
    public static final RegistryObject<Block> COMPRESSOR = machine("compressor", MachineType.COMPRESSOR);

    // MV processing line: four times the LV speed, four upgrade slots.
    public static final RegistryObject<Block> MV_MACERATOR = machine("mv_macerator", MachineType.MV_MACERATOR);
    public static final RegistryObject<Block> MV_COMPRESSOR = machine("mv_compressor", MachineType.MV_COMPRESSOR);
    public static final RegistryObject<Block> MV_EXTRACTOR = machine("mv_extractor", MachineType.MV_EXTRACTOR);
    public static final RegistryObject<Block> MV_ELECTRIC_FURNACE = machine("mv_electric_furnace", MachineType.MV_ELECTRIC_FURNACE);
    public static final RegistryObject<Block> ELECTRIC_BLAST_FURNACE = machine("electric_blast_furnace", MachineType.ELECTRIC_BLAST_FURNACE);
    public static final RegistryObject<Block> METAL_FORMER = machine("metal_former", MachineType.METAL_FORMER);
    public static final RegistryObject<Block> BRONZE_BOILER = machine("bronze_boiler", MachineType.BRONZE_BOILER);
    public static final RegistryObject<Block> STEEL_BOILER = machine("steel_boiler", MachineType.STEEL_BOILER);
    public static final RegistryObject<Block> ELECTROLYZER = machine("electrolyzer", MachineType.ELECTROLYZER);
    public static final RegistryObject<Block> CENTRIFUGE = machine("centrifuge", MachineType.CENTRIFUGE);
    public static final RegistryObject<Block> INDUSTRIAL_BLAST_FURNACE =
            machine("industrial_blast_furnace", MachineType.INDUSTRIAL_BLAST_FURNACE);
    public static final RegistryObject<Block> ORE_GRINDER = machine("ore_grinder", MachineType.ORE_GRINDER);
    public static final RegistryObject<Block> STEEL_TANK = machine("steel_tank", MachineType.STEEL_TANK);
    public static final RegistryObject<Block> LARGE_STEAM_TURBINE =
            machine("large_steam_turbine", MachineType.LARGE_STEAM_TURBINE);
    public static final RegistryObject<Block> MULTIBLOCK_HATCH = block("multiblock_hatch",
            () -> new MultiblockHatch(machineProperties()));

    // Liquid rubber fluid block: the only VoltWorks fluid that exists in the world.
    public static final RegistryObject<LiquidBlock> LIQUID_RUBBER_BLOCK = BLOCKS.register("liquid_rubber",
            () -> new LiquidBlock(
                    () -> (net.minecraft.world.level.material.FlowingFluid)
                            com.voltworks.fluid.VoltFluids.LIQUID_RUBBER_FLOWING.get(),
                    BlockBehaviour.Properties.copy(Blocks.WATER)));

    // MV materials: ores, alloy blocks, steel casing and the blast-furnace coil column.
    public static final RegistryObject<Block> NICKEL_ORE = block("nickel_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_ORE)));
    public static final RegistryObject<Block> DEEPSLATE_NICKEL_ORE = block("deepslate_nickel_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_IRON_ORE)));
    public static final RegistryObject<Block> ALUMINUM_ORE = block("aluminum_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_ORE)));
    public static final RegistryObject<Block> STEEL_BLOCK = block("steel_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
    public static final RegistryObject<Block> ALUMINUM_BLOCK = block("aluminum_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
    public static final RegistryObject<Block> MV_MACHINE_CASING = block("mv_machine_casing",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
    public static final RegistryObject<Block> CUPRONICKEL_HEATING_COIL = block("cupronickel_heating_coil",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));

    public static final RegistryObject<Item> RAW_TIN = item("raw_tin", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIN_INGOT = item("tin_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_INGOT = item("bronze_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RUBBER = item("rubber", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STICKY_RESIN = item("sticky_resin", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_DUST = item("copper_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIN_DUST = item("tin_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IRON_DUST = item("iron_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_DUST = item("gold_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_DUST = item("bronze_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COAL_DUST = item("coal_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IRON_PLATE = item("iron_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_PLATE = item("copper_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIN_PLATE = item("tin_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_PLATE = item("bronze_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ELECTRONIC_CIRCUIT = item("electronic_circuit",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RE_BATTERY = item("re_battery", () -> new BatteryItem(new Item.Properties()));
    public static final RegistryObject<Item> WRENCH = item("wrench",
            () -> new WrenchItem(new Item.Properties().durability(250)));
    public static final RegistryObject<Item> TREE_TAP = item("tree_tap",
            () -> new TreeTapItem(new Item.Properties().durability(180)));

    // Guidebook, electric tools, BatPack, scanner and upgrade modules.
    public static final RegistryObject<Item> VOLTWORKS_MANUAL = item("voltworks_manual",
            () -> new GuideBookItem(new Item.Properties()));
    public static final RegistryObject<Item> MINING_DRILL = item("mining_drill",
            () -> new MiningDrillItem(new Item.Properties(), 10_000, false));
    public static final RegistryObject<Item> DIAMOND_DRILL = item("diamond_drill",
            () -> new MiningDrillItem(new Item.Properties(), 10_000, true));
    public static final RegistryObject<Item> CHAINSAW = item("chainsaw",
            () -> new ElectricChainsawItem(new Item.Properties(), 10_000));
    public static final RegistryObject<Item> WIRE_CUTTERS = item("wire_cutters",
            () -> new WireCuttersItem(new Item.Properties()));
    public static final RegistryObject<Item> SOFT_MALLET = item("soft_mallet",
            () -> new SoftMalletItem(new Item.Properties()));
    public static final RegistryObject<Item> MULTI_TOOL = item("multi_tool",
            () -> new MultiToolItem(new Item.Properties(), 10_000));
    public static final RegistryObject<Item> BATPACK = item("batpack",
            () -> new BatPackItem(new Item.Properties()));

    public static final RegistryObject<Item> MINING_LASER = item("mining_laser",
            () -> new MiningLaserItem(new Item.Properties(), 20_000));
    public static final RegistryObject<Item> JETPACK = item("jetpack",
            () -> new JetpackItem(new Item.Properties()));
    public static final RegistryObject<Item> LAPPACK = item("lappack",
            () -> new LappackItem(new Item.Properties()));
    public static final RegistryObject<Item> NANO_HELMET = item("nano_helmet",
            () -> new NanoArmorItem(net.minecraft.world.item.ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> NANO_CHESTPLATE = item("nano_chestplate",
            () -> new NanoArmorItem(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> NANO_LEGGINGS = item("nano_leggings",
            () -> new NanoArmorItem(net.minecraft.world.item.ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> NANO_BOOTS = item("nano_boots",
            () -> new NanoArmorItem(net.minecraft.world.item.ArmorItem.Type.BOOTS, new Item.Properties()));
    public static final RegistryObject<Item> ORE_SCANNER = item("ore_scanner",
            () -> new OreScannerItem(new Item.Properties(), 10_000));
    public static final RegistryObject<Item> OVERCLOCKER_UPGRADE = item("overclocker_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.OVERCLOCKER, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> ENERGY_UPGRADE = item("energy_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.ENERGY, new Item.Properties().stacksTo(16)));

    // MV raw materials and alloys.
    public static final RegistryObject<Item> RAW_NICKEL = item("raw_nickel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RAW_ALUMINUM = item("raw_aluminum", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> NICKEL_DUST = item("nickel_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> NICKEL_INGOT = item("nickel_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> NICKEL_PLATE = item("nickel_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_DUST = item("steel_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_INGOT = item("steel_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_PLATE = item("steel_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> INVAR_DUST = item("invar_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> INVAR_INGOT = item("invar_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> INVAR_PLATE = item("invar_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_DUST = item("aluminum_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_INGOT = item("aluminum_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_PLATE = item("aluminum_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_DUST = item("titanium_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_INGOT = item("titanium_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_PLATE = item("titanium_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CARBON_FIBER = item("carbon_fiber", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CARBON_MESH = item("carbon_mesh", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CARBON_PLATE = item("carbon_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_WIRE = item("gold_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_WIRE = item("copper_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IRON_WIRE = item("iron_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_WIRE = item("aluminum_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_WIRE = item("steel_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IRON_ROD = item("iron_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_ROD = item("copper_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_ROD = item("steel_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_ROD = item("aluminum_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_ROD = item("titanium_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> LIQUID_RUBBER_BUCKET = item("liquid_rubber_bucket",
            () -> new BucketItem(com.voltworks.fluid.VoltFluids.LIQUID_RUBBER,
                    new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final RegistryObject<Item> ADVANCED_CIRCUIT = item("advanced_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STEEL_TURBINE_ROTOR = item("steel_turbine_rotor",
            () -> new Item(new Item.Properties().durability(16_000)));
    public static final RegistryObject<Item> TITANIUM_CARBON_TURBINE_ROTOR = item("titanium_carbon_turbine_rotor",
            () -> new Item(new Item.Properties().durability(64_000)));

    public static final RegistryObject<Item> NICKEL_ORE_ITEM = blockItem("nickel_ore", NICKEL_ORE);
    public static final RegistryObject<Item> DEEPSLATE_NICKEL_ORE_ITEM = blockItem("deepslate_nickel_ore", DEEPSLATE_NICKEL_ORE);
    public static final RegistryObject<Item> ALUMINUM_ORE_ITEM = blockItem("aluminum_ore", ALUMINUM_ORE);
    public static final RegistryObject<Item> STEEL_BLOCK_ITEM = blockItem("steel_block", STEEL_BLOCK);
    public static final RegistryObject<Item> ALUMINUM_BLOCK_ITEM = blockItem("aluminum_block", ALUMINUM_BLOCK);
    public static final RegistryObject<Item> MV_MACHINE_CASING_ITEM = blockItem("mv_machine_casing", MV_MACHINE_CASING);
    public static final RegistryObject<Item> CUPRONICKEL_HEATING_COIL_ITEM = blockItem("cupronickel_heating_coil", CUPRONICKEL_HEATING_COIL);

    public static final RegistryObject<Item> TIN_ORE_ITEM = blockItem("tin_ore", TIN_ORE);
    public static final RegistryObject<Item> DEEPSLATE_TIN_ORE_ITEM = blockItem("deepslate_tin_ore", DEEPSLATE_TIN_ORE);
    public static final RegistryObject<Item> TIN_BLOCK_ITEM = blockItem("tin_block", TIN_BLOCK);
    public static final RegistryObject<Item> BRONZE_BLOCK_ITEM = blockItem("bronze_block", BRONZE_BLOCK);
    public static final RegistryObject<Item> COAL_BLOCK_ITEM = blockItem("coal_block", COAL_BLOCK);
    public static final RegistryObject<Item> BASIC_MACHINE_CASING_ITEM = blockItem("basic_machine_casing", BASIC_MACHINE_CASING);
    public static final RegistryObject<Item> GELWOOD_SAPLING_ITEM = blockItem("gelwood_sapling", GELWOOD_SAPLING);
    public static final RegistryObject<Item> GELWOOD_LOG_ITEM = blockItem("gelwood_log", GELWOOD_LOG);
    public static final RegistryObject<Item> GELWOOD_LEAVES_ITEM = blockItem("gelwood_leaves", GELWOOD_LEAVES);
    public static final RegistryObject<Item> COPPER_CABLE_ITEM = blockItem("copper_cable", COPPER_CABLE);
    public static final RegistryObject<Item> INSULATED_CABLE_ITEM = blockItem("insulated_cable", INSULATED_CABLE);
    public static final RegistryObject<Item> GOLD_CABLE_ITEM = blockItem("gold_cable", GOLD_CABLE);
    public static final RegistryObject<Item> INSULATED_GOLD_CABLE_ITEM = blockItem("insulated_gold_cable", INSULATED_GOLD_CABLE);
    public static final RegistryObject<Item> TRANSFORMER_ITEM = blockItem("transformer", TRANSFORMER);
    public static final RegistryObject<Item> GENERATOR_ITEM = blockItem("solid_fuel_generator", GENERATOR);
    public static final RegistryObject<Item> BATBOX_ITEM = blockItem("batbox", BATBOX);
    public static final RegistryObject<Item> MFE_ITEM = blockItem("mfe", MFE);
    public static final RegistryObject<Item> GEOTHERMAL_GENERATOR_ITEM = blockItem("geothermal_generator", GEOTHERMAL_GENERATOR);
    public static final RegistryObject<Item> SOLAR_PANEL_ITEM = blockItem("solar_panel", SOLAR_PANEL);
    public static final RegistryObject<Item> ELECTRIC_FURNACE_ITEM = blockItem("electric_furnace", ELECTRIC_FURNACE);
    public static final RegistryObject<Item> MACERATOR_ITEM = blockItem("macerator", MACERATOR);
    public static final RegistryObject<Item> EXTRACTOR_ITEM = blockItem("extractor", EXTRACTOR);
    public static final RegistryObject<Item> COMPRESSOR_ITEM = blockItem("compressor", COMPRESSOR);
    public static final RegistryObject<Item> MV_MACERATOR_ITEM = blockItem("mv_macerator", MV_MACERATOR);
    public static final RegistryObject<Item> MV_COMPRESSOR_ITEM = blockItem("mv_compressor", MV_COMPRESSOR);
    public static final RegistryObject<Item> MV_EXTRACTOR_ITEM = blockItem("mv_extractor", MV_EXTRACTOR);
    public static final RegistryObject<Item> MV_ELECTRIC_FURNACE_ITEM = blockItem("mv_electric_furnace", MV_ELECTRIC_FURNACE);
    public static final RegistryObject<Item> ELECTRIC_BLAST_FURNACE_ITEM = blockItem("electric_blast_furnace", ELECTRIC_BLAST_FURNACE);
    public static final RegistryObject<Item> METAL_FORMER_ITEM = blockItem("metal_former", METAL_FORMER);
    public static final RegistryObject<Item> BRONZE_BOILER_ITEM = blockItem("bronze_boiler", BRONZE_BOILER);
    public static final RegistryObject<Item> STEEL_BOILER_ITEM = blockItem("steel_boiler", STEEL_BOILER);
    public static final RegistryObject<Item> ELECTROLYZER_ITEM = blockItem("electrolyzer", ELECTROLYZER);
    public static final RegistryObject<Item> CENTRIFUGE_ITEM = blockItem("centrifuge", CENTRIFUGE);
    public static final RegistryObject<Item> INDUSTRIAL_BLAST_FURNACE_ITEM =
            blockItem("industrial_blast_furnace", INDUSTRIAL_BLAST_FURNACE);
    public static final RegistryObject<Item> ORE_GRINDER_ITEM = blockItem("ore_grinder", ORE_GRINDER);
    public static final RegistryObject<Item> STEEL_TANK_ITEM = blockItem("steel_tank", STEEL_TANK);
    public static final RegistryObject<Item> LARGE_STEAM_TURBINE_ITEM =
            blockItem("large_steam_turbine", LARGE_STEAM_TURBINE);
    public static final RegistryObject<Item> MULTIBLOCK_HATCH_ITEM = blockItem("multiblock_hatch", MULTIBLOCK_HATCH);

    public static final RegistryObject<BlockEntityType<MachineBlockEntity>> MACHINE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    GENERATOR.get(), BATBOX.get(), MFE.get(),
                    ELECTRIC_FURNACE.get(), MACERATOR.get(), EXTRACTOR.get(), COMPRESSOR.get(),
                    MV_MACERATOR.get(), MV_COMPRESSOR.get(), MV_EXTRACTOR.get(),
                    MV_ELECTRIC_FURNACE.get(), ELECTRIC_BLAST_FURNACE.get(), METAL_FORMER.get(),
                    BRONZE_BOILER.get(), STEEL_BOILER.get(), ELECTROLYZER.get(),
                    CENTRIFUGE.get()).build(null));
    public static final RegistryObject<BlockEntityType<MultiblockControllerBlockEntity>> MULTIBLOCK_CONTROLLER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("multiblock_controller", () -> BlockEntityType.Builder
                    .of(MultiblockControllerBlockEntity::new,
                            INDUSTRIAL_BLAST_FURNACE.get(), ORE_GRINDER.get(),
                            STEEL_TANK.get(), LARGE_STEAM_TURBINE.get())
                    .build(null));
    public static final RegistryObject<BlockEntityType<MultiblockHatchBlockEntity>> MULTIBLOCK_HATCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("multiblock_hatch", () -> BlockEntityType.Builder
                    .of(MultiblockHatchBlockEntity::new, MULTIBLOCK_HATCH.get())
                    .build(null));
    public static final RegistryObject<BlockEntityType<CableBlockEntity>> CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("cable", () -> BlockEntityType.Builder.of(CableBlockEntity::new,
                    COPPER_CABLE.get(), INSULATED_CABLE.get(), GOLD_CABLE.get(),
                    INSULATED_GOLD_CABLE.get()).build(null));
    public static final RegistryObject<BlockEntityType<TransformerBlockEntity>> TRANSFORMER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("transformer", () -> BlockEntityType.Builder.of(TransformerBlockEntity::new,
                    TRANSFORMER.get()).build(null));
    public static final RegistryObject<BlockEntityType<GeothermalGeneratorBlockEntity>> GEOTHERMAL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("geothermal_generator", () -> BlockEntityType.Builder
                    .of(GeothermalGeneratorBlockEntity::new, GEOTHERMAL_GENERATOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<SolarPanelBlockEntity>> SOLAR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder
                    .of(SolarPanelBlockEntity::new, SOLAR_PANEL.get()).build(null));

    public static final RegistryObject<MenuType<MachineMenu>> MACHINE_MENU = MENUS.register("machine",
            () -> IForgeMenuType.create(MachineMenu::createClient));

    public static final RegistryObject<RecipeType<?>> MACERATOR_RECIPE_TYPE = RECIPE_TYPES.register("macerator",
            () -> machineRecipeType("voltworks:macerator"));
    public static final RegistryObject<RecipeType<?>> EXTRACTOR_RECIPE_TYPE = RECIPE_TYPES.register("extractor",
            () -> machineRecipeType("voltworks:extractor"));
    public static final RegistryObject<RecipeType<?>> COMPRESSOR_RECIPE_TYPE = RECIPE_TYPES.register("compressor",
            () -> machineRecipeType("voltworks:compressor"));

    public static final RegistryObject<RecipeSerializer<?>> MACERATOR_SERIALIZER = RECIPE_SERIALIZERS.register("macerator",
            () -> machineSerializer(MACERATOR_RECIPE_TYPE));
    public static final RegistryObject<RecipeSerializer<?>> EXTRACTOR_SERIALIZER = RECIPE_SERIALIZERS.register("extractor",
            () -> machineSerializer(EXTRACTOR_RECIPE_TYPE));
    public static final RegistryObject<RecipeSerializer<?>> COMPRESSOR_SERIALIZER = RECIPE_SERIALIZERS.register("compressor",
            () -> machineSerializer(COMPRESSOR_RECIPE_TYPE));
    public static final RegistryObject<RecipeType<?>> BLAST_FURNACE_RECIPE_TYPE = RECIPE_TYPES.register("blast_furnace",
            () -> machineRecipeType("voltworks:blast_furnace"));
    public static final RegistryObject<RecipeSerializer<?>> BLAST_FURNACE_SERIALIZER = RECIPE_SERIALIZERS.register("blast_furnace",
            () -> machineSerializer(BLAST_FURNACE_RECIPE_TYPE));
    public static final RegistryObject<RecipeType<?>> ORE_GRINDER_RECIPE_TYPE = RECIPE_TYPES.register("ore_grinder",
            () -> machineRecipeType("voltworks:ore_grinder"));
    public static final RegistryObject<RecipeType<?>> CENTRIFUGE_RECIPE_TYPE = RECIPE_TYPES.register("centrifuge",
            () -> machineRecipeType("voltworks:centrifuge"));
    public static final RegistryObject<RecipeType<?>> METAL_FORMER_RECIPE_TYPE = RECIPE_TYPES.register("metal_former",
            () -> machineRecipeType("voltworks:metal_former"));
    public static final RegistryObject<RecipeSerializer<?>> ORE_GRINDER_SERIALIZER = RECIPE_SERIALIZERS.register("ore_grinder",
            () -> machineSerializer(ORE_GRINDER_RECIPE_TYPE));
    public static final RegistryObject<RecipeSerializer<?>> CENTRIFUGE_SERIALIZER = RECIPE_SERIALIZERS.register("centrifuge",
            () -> machineSerializer(CENTRIFUGE_RECIPE_TYPE));
    public static final RegistryObject<RecipeSerializer<?>> METAL_FORMER_SERIALIZER = RECIPE_SERIALIZERS.register("metal_former",
            () -> machineSerializer(METAL_FORMER_RECIPE_TYPE));

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> GELWOOD_TREE_FEATURE = FEATURES.register("gelwood_tree",
            () -> new GelwoodTreeFeature(NoneFeatureConfiguration.CODEC));

    /**
     * The single VoltWorks creative tab. Order: manual -> ores/materials ->
     * components -> cables -> generators/batteries -> machines -> upgrades ->
     * tools and armor.
     */
    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("tab",
            () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 7)
                    .title(Component.translatable("itemGroup.voltworks.tab"))
                    .icon(() -> new ItemStack(BASIC_MACHINE_CASING.get()))
                    .displayItems((parameters, output) -> {
                        for (RegistryObject<Item> entry : tabOrder()) {
                            output.accept(entry.get());
                        }
                    })
                    .build());

    private static Iterable<RegistryObject<Item>> tabOrder() {
        return java.util.List.of(
                VOLTWORKS_MANUAL,
                TIN_ORE_ITEM, DEEPSLATE_TIN_ORE_ITEM, RAW_TIN, TIN_INGOT, BRONZE_INGOT,
                TIN_BLOCK_ITEM, BRONZE_BLOCK_ITEM, COAL_BLOCK_ITEM,
                GELWOOD_LOG_ITEM, GELWOOD_LEAVES_ITEM, GELWOOD_SAPLING_ITEM,
                RUBBER, STICKY_RESIN, LIQUID_RUBBER_BUCKET,
                BASIC_MACHINE_CASING_ITEM,
                COPPER_DUST, TIN_DUST, IRON_DUST, GOLD_DUST, BRONZE_DUST, COAL_DUST,
                IRON_PLATE, COPPER_PLATE, TIN_PLATE, BRONZE_PLATE,
                ELECTRONIC_CIRCUIT, RE_BATTERY,
                COPPER_CABLE_ITEM, INSULATED_CABLE_ITEM, GOLD_CABLE_ITEM, INSULATED_GOLD_CABLE_ITEM, TRANSFORMER_ITEM,
                GENERATOR_ITEM, BATBOX_ITEM, MFE_ITEM, GEOTHERMAL_GENERATOR_ITEM, SOLAR_PANEL_ITEM, BRONZE_BOILER_ITEM,
                ELECTRIC_FURNACE_ITEM, MACERATOR_ITEM, EXTRACTOR_ITEM, COMPRESSOR_ITEM,
                MV_MACERATOR_ITEM, MV_COMPRESSOR_ITEM, MV_EXTRACTOR_ITEM, MV_ELECTRIC_FURNACE_ITEM,
                ELECTRIC_BLAST_FURNACE_ITEM, METAL_FORMER_ITEM, STEEL_BOILER_ITEM, ELECTROLYZER_ITEM, CENTRIFUGE_ITEM,
                INDUSTRIAL_BLAST_FURNACE_ITEM, ORE_GRINDER_ITEM, STEEL_TANK_ITEM, LARGE_STEAM_TURBINE_ITEM,
                MULTIBLOCK_HATCH_ITEM,
                OVERCLOCKER_UPGRADE, ENERGY_UPGRADE,
                NICKEL_ORE_ITEM, DEEPSLATE_NICKEL_ORE_ITEM, ALUMINUM_ORE_ITEM, RAW_NICKEL, RAW_ALUMINUM,
                NICKEL_DUST, NICKEL_INGOT, NICKEL_PLATE, STEEL_DUST, STEEL_INGOT, STEEL_PLATE,
                INVAR_DUST, INVAR_INGOT, INVAR_PLATE, ALUMINUM_DUST, ALUMINUM_INGOT, ALUMINUM_PLATE,
                TITANIUM_DUST, TITANIUM_INGOT, TITANIUM_PLATE,
                IRON_ROD, COPPER_ROD, STEEL_ROD, ALUMINUM_ROD, TITANIUM_ROD,
                STEEL_BLOCK_ITEM, ALUMINUM_BLOCK_ITEM, MV_MACHINE_CASING_ITEM, CUPRONICKEL_HEATING_COIL_ITEM,
                CARBON_FIBER, CARBON_MESH, CARBON_PLATE, GOLD_WIRE,
                COPPER_WIRE, IRON_WIRE, ALUMINUM_WIRE, STEEL_WIRE, ADVANCED_CIRCUIT,
                STEEL_TURBINE_ROTOR, TITANIUM_CARBON_TURBINE_ROTOR,
                WRENCH, TREE_TAP, WIRE_CUTTERS, SOFT_MALLET,
                MINING_DRILL, DIAMOND_DRILL, CHAINSAW, MULTI_TOOL,
                MINING_LASER, JETPACK, LAPPACK,
                NANO_HELMET, NANO_CHESTPLATE, NANO_LEGGINGS, NANO_BOOTS,
                ORE_SCANNER, BATPACK);
    }

    private Registration() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        com.voltworks.fluid.VoltFluids.FLUID_TYPES.register(bus);
        com.voltworks.fluid.VoltFluids.FLUIDS.register(bus);
        CREATIVE_TABS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        FEATURES.register(bus);
    }

    private static RegistryObject<Block> block(String name, Supplier<? extends Block> supplier) {
        return BLOCKS.register(name, supplier);
    }

    private static RegistryObject<Block> machine(String name, MachineType type) {
        return block(name, () -> type.isMultiblock()
                ? new MultiblockControllerBlock(type, machineProperties())
                : new MachineBlock(type, machineProperties()));
    }

    private static RegistryObject<Item> item(String name, Supplier<? extends Item> supplier) {
        return ITEMS.register(name, supplier);
    }

    private static RegistryObject<Item> blockItem(String name, RegistryObject<? extends Block> block) {
        return ITEMS.register(name, () -> new VoltBlockItem(block.get(), new Item.Properties()));
    }

    private static BlockBehaviour.Properties machineProperties() {
        return BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(3.5F)
                .requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties cableProperties() {
        return BlockBehaviour.Properties.of().strength(0.4F).sound(SoundType.METAL).noCollission();
    }

    private static RecipeType<MachineRecipe> machineRecipeType(String name) {
        return new RecipeType<>() {
            @Override
            public String toString() {
                return name;
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static MachineRecipeSerializer machineSerializer(RegistryObject<RecipeType<?>> type) {
        return new MachineRecipeSerializer(() -> (RecipeType<MachineRecipe>) type.get());
    }
}
