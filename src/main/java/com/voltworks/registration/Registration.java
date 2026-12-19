package com.voltworks.registration;

import com.voltworks.VoltWorks;
import com.voltworks.block.CableBlock;
import com.voltworks.block.GelwoodSaplingBlock;
import com.voltworks.block.MachineBlock;
import com.voltworks.item.BatteryItem;
import com.voltworks.item.TreeTapItem;
import com.voltworks.item.VoltBlockItem;
import com.voltworks.item.WrenchItem;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.machine.MachineType;
import com.voltworks.menu.MachineMenu;
import com.voltworks.network.CableBlockEntity;
import com.voltworks.recipe.MachineRecipe;
import com.voltworks.recipe.MachineRecipeSerializer;
import com.voltworks.world.GelwoodTreeFeature;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public final class Registration {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VoltWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VoltWorks.MOD_ID);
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

    public static final RegistryObject<Block> GENERATOR = machine("solid_fuel_generator", MachineType.GENERATOR);
    public static final RegistryObject<Block> BATBOX = machine("batbox", MachineType.BATBOX);
    public static final RegistryObject<Block> ELECTRIC_FURNACE = machine("electric_furnace", MachineType.ELECTRIC_FURNACE);
    public static final RegistryObject<Block> MACERATOR = machine("macerator", MachineType.MACERATOR);
    public static final RegistryObject<Block> EXTRACTOR = machine("extractor", MachineType.EXTRACTOR);
    public static final RegistryObject<Block> COMPRESSOR = machine("compressor", MachineType.COMPRESSOR);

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
    public static final RegistryObject<Item> GENERATOR_ITEM = blockItem("solid_fuel_generator", GENERATOR);
    public static final RegistryObject<Item> BATBOX_ITEM = blockItem("batbox", BATBOX);
    public static final RegistryObject<Item> ELECTRIC_FURNACE_ITEM = blockItem("electric_furnace", ELECTRIC_FURNACE);
    public static final RegistryObject<Item> MACERATOR_ITEM = blockItem("macerator", MACERATOR);
    public static final RegistryObject<Item> EXTRACTOR_ITEM = blockItem("extractor", EXTRACTOR);
    public static final RegistryObject<Item> COMPRESSOR_ITEM = blockItem("compressor", COMPRESSOR);

    public static final RegistryObject<BlockEntityType<MachineBlockEntity>> MACHINE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    GENERATOR.get(), BATBOX.get(), ELECTRIC_FURNACE.get(), MACERATOR.get(), EXTRACTOR.get(),
                    COMPRESSOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<CableBlockEntity>> CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("cable", () -> BlockEntityType.Builder.of(CableBlockEntity::new,
                    COPPER_CABLE.get(), INSULATED_CABLE.get()).build(null));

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

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> GELWOOD_TREE_FEATURE = FEATURES.register("gelwood_tree",
            () -> new GelwoodTreeFeature(NoneFeatureConfiguration.CODEC));

    private Registration() {
    }

    public static void buildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            for (RegistryObject<Item> entry : java.util.List.of(TIN_ORE_ITEM, DEEPSLATE_TIN_ORE_ITEM, TIN_BLOCK_ITEM,
                    BRONZE_BLOCK_ITEM, COAL_BLOCK_ITEM, BASIC_MACHINE_CASING_ITEM, GELWOOD_LOG_ITEM, GELWOOD_LEAVES_ITEM,
                    GELWOOD_SAPLING_ITEM, COPPER_CABLE_ITEM, INSULATED_CABLE_ITEM, GENERATOR_ITEM, BATBOX_ITEM,
                    ELECTRIC_FURNACE_ITEM, MACERATOR_ITEM, EXTRACTOR_ITEM, COMPRESSOR_ITEM)) {
                event.accept(entry);
            }
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            for (RegistryObject<Item> entry : java.util.List.of(RAW_TIN, TIN_INGOT, BRONZE_INGOT, RUBBER, STICKY_RESIN,
                    COPPER_DUST, TIN_DUST, IRON_DUST, GOLD_DUST, BRONZE_DUST, COAL_DUST, IRON_PLATE, COPPER_PLATE,
                    TIN_PLATE, BRONZE_PLATE, ELECTRONIC_CIRCUIT, RE_BATTERY)) {
                event.accept(entry);
            }
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(WRENCH);
            event.accept(TREE_TAP);
        }
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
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
        return block(name, () -> new MachineBlock(type, machineProperties()));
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
