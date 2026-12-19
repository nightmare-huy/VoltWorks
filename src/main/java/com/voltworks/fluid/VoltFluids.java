package com.voltworks.fluid;

import com.voltworks.VoltWorks;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * VoltWorks fluids: steam, oxygen, hydrogen (tank/pipe media) and liquid
 * rubber (a placeable fluid with a bucket). Fluid types carry their client
 * textures through {@code initializeClient} — the same common-code pattern
 * Forge uses for water and lava.
 */
public final class VoltFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, VoltWorks.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.Keys.FLUIDS, VoltWorks.MOD_ID);

    public static final RegistryObject<FluidType> STEAM_TYPE = FLUID_TYPES.register("steam",
            () -> new FluidType(FluidType.Properties.create()
                    .canSwim(false)
                    .canDrown(false)
                    .canConvertToSource(false)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .viscosity(2000)
                    .temperature(400))
            {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(textured("steam", 0xFFF2F4F5));
                }
            });

    public static final RegistryObject<FluidType> OXYGEN_TYPE = FLUID_TYPES.register("oxygen",
            () -> new FluidType(FluidType.Properties.create()
                    .canSwim(false)
                    .canDrown(false)
                    .canConvertToSource(false)
                    .viscosity(500)
                    .temperature(100))
            {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(textured("oxygen", 0xFFBFE3F5));
                }
            });

    public static final RegistryObject<FluidType> HYDROGEN_TYPE = FLUID_TYPES.register("hydrogen",
            () -> new FluidType(FluidType.Properties.create()
                    .canSwim(false)
                    .canDrown(false)
                    .canConvertToSource(false)
                    .viscosity(400)
                    .temperature(100))
            {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(textured("hydrogen", 0xFFD8F2EC));
                }
            });

    public static final RegistryObject<FluidType> LIQUID_RUBBER_TYPE = FLUID_TYPES.register("liquid_rubber",
            () -> new FluidType(FluidType.Properties.create()
                    .canSwim(false)
                    .canDrown(true)
                    .canConvertToSource(false)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .viscosity(5000)
                    .temperature(300))
            {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(textured("liquid_rubber", 0xFF6B4A2F));
                }
            });

    public static final RegistryObject<Fluid> STEAM = FLUIDS.register("steam",
            () -> new ForgeFlowingFluid.Source(steamPair()));
    public static final RegistryObject<Fluid> STEAM_FLOWING = FLUIDS.register("flowing_steam",
            () -> new ForgeFlowingFluid.Flowing(steamPair()));

    public static final RegistryObject<Fluid> OXYGEN = FLUIDS.register("oxygen",
            () -> new ForgeFlowingFluid.Source(oxygenPair()));
    public static final RegistryObject<Fluid> OXYGEN_FLOWING = FLUIDS.register("flowing_oxygen",
            () -> new ForgeFlowingFluid.Flowing(oxygenPair()));

    public static final RegistryObject<Fluid> HYDROGEN = FLUIDS.register("hydrogen",
            () -> new ForgeFlowingFluid.Source(hydrogenPair()));
    public static final RegistryObject<Fluid> HYDROGEN_FLOWING = FLUIDS.register("flowing_hydrogen",
            () -> new ForgeFlowingFluid.Flowing(hydrogenPair()));

    /** Liquid rubber is the only fluid with a world block and a bucket. */
    public static final RegistryObject<Fluid> LIQUID_RUBBER = FLUIDS.register("liquid_rubber",
            () -> new ForgeFlowingFluid.Source(rubberPair()));
    public static final RegistryObject<Fluid> LIQUID_RUBBER_FLOWING = FLUIDS.register("flowing_liquid_rubber",
            () -> new ForgeFlowingFluid.Flowing(rubberPair()));

    private VoltFluids() {
    }

    // The pair helpers live in methods: javac forbids a field's simple name
    // inside its own initializer, while a method body may reference any field
    // because the supplier runs long after class initialisation.
    private static ForgeFlowingFluid.Properties steamPair() {
        return pair(STEAM_TYPE, STEAM, STEAM_FLOWING);
    }

    private static ForgeFlowingFluid.Properties oxygenPair() {
        return pair(OXYGEN_TYPE, OXYGEN, OXYGEN_FLOWING);
    }

    private static ForgeFlowingFluid.Properties hydrogenPair() {
        return pair(HYDROGEN_TYPE, HYDROGEN, HYDROGEN_FLOWING);
    }

    /** Shared properties for a tank-only fluid pair (no world block). */
    private static ForgeFlowingFluid.Properties pair(RegistryObject<FluidType> type,
                                                     Supplier<Fluid> still, Supplier<Fluid> flowing) {
        return new ForgeFlowingFluid.Properties(type, still, flowing)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .tickRate(4);
    }

    /** Liquid rubber spreads in the world and can be bottled in a bucket. */
    private static ForgeFlowingFluid.Properties rubberPair() {
        return new ForgeFlowingFluid.Properties(LIQUID_RUBBER_TYPE, LIQUID_RUBBER, LIQUID_RUBBER_FLOWING)
                .block(Registration.LIQUID_RUBBER_BLOCK)
                .bucket(Registration.LIQUID_RUBBER_BUCKET)
                .slopeFindDistance(3)
                .levelDecreasePerBlock(2)
                .tickRate(5);
    }

    /** Client textures: procedural still/flowing sheets plus an ARGB tint. */
    private static IClientFluidTypeExtensions textured(String name, int tint) {
        ResourceLocation still = new ResourceLocation(VoltWorks.MOD_ID, "block/" + name + "_still");
        ResourceLocation flowing = new ResourceLocation(VoltWorks.MOD_ID, "block/" + name + "_flow");
        return new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return flowing;
            }

            @Override
            public int getTintColor() {
                return tint;
            }

            @Nullable
            @Override
            public ResourceLocation getOverlayTexture() {
                return null;
            }

            @Override
            public int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
                return tint;
            }
        };
    }
}
