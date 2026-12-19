package com.voltworks.client;

import com.voltworks.VoltWorks;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.menu.MachineMenu;
import com.voltworks.registration.Registration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * CI-only screenshot capture. Active only when the run is started with
 * {@code -Dvoltworks.screenshots=true} (forwarded from the Gradle command by
 * {@code build.gradle}); in normal development runs the property is absent and
 * this class does nothing.
 *
 * <p>Once the client has joined a world (the screenshots workflow passes
 * {@code --quickPlaySingleplayer}), it captures the world, the inventory and
 * the machine GUIs into {@code run/screenshots/} through the vanilla
 * {@link Screenshot} helper, then stops the client so the CI step finishes.
 */
@Mod.EventBusSubscriber(modid = VoltWorks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CIScreenshotAgent {

    private static final boolean ENABLED = Boolean.getBoolean("voltworks.screenshots");
    private static final int JOIN_SETTLE_TICKS = 60;
    private static final int SCREEN_HOLD_TICKS = 20;
    private static final int OPEN_DELAY_TICKS = 15;
    private static final int SHUTDOWN_DELAY_TICKS = 40;

    private static int sinceJoin;
    private static int phaseTick;
    private static int phase;
    private static boolean finished;

    private CIScreenshotAgent() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ENABLED || finished) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            sinceJoin = 0;
            phaseTick = 0;
            phase = 0;
            return;
        }
        sinceJoin++;
        phaseTick++;
        switch (phase) {
            case 0 -> {
                if (sinceJoin >= JOIN_SETTLE_TICKS) {
                    grab(minecraft, "01-world.png");
                    advance();
                }
            }
            case 1 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    minecraft.setScreen(new InventoryScreen(minecraft.player));
                    advance();
                }
            }
            case 2 -> {
                if (phaseTick >= SCREEN_HOLD_TICKS) {
                    grab(minecraft, "02-inventory.png");
                    advance();
                }
            }
            case 3 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    openMachine(minecraft, Registration.MACERATOR.get(), "Macerator");
                    advance();
                }
            }
            case 4 -> {
                if (phaseTick >= SCREEN_HOLD_TICKS) {
                    grab(minecraft, "03-macerator-gui.png");
                    advance();
                }
            }
            case 5 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    openMachine(minecraft, Registration.GENERATOR.get(), "Solid Fuel Generator");
                    advance();
                }
            }
            case 6 -> {
                if (phaseTick >= SCREEN_HOLD_TICKS) {
                    grab(minecraft, "04-generator-gui.png");
                    advance();
                }
            }
            case 7 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    openMachine(minecraft, Registration.BATBOX.get(), "LV BatBox");
                    advance();
                }
            }
            case 8 -> {
                if (phaseTick >= SCREEN_HOLD_TICKS) {
                    grab(minecraft, "05-batbox-gui.png");
                    advance();
                }
            }
            case 9 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    minecraft.player.getInventory().add(
                            new net.minecraft.world.item.ItemStack(Registration.VOLTWORKS_MANUAL.get()));
                    minecraft.setScreen(new GuidebookScreen());
                    advance();
                }
            }
            case 10 -> {
                if (phaseTick >= SCREEN_HOLD_TICKS) {
                    grab(minecraft, "06-guidebook.png");
                    advance();
                }
            }
            case 11 -> {
                if (phaseTick >= OPEN_DELAY_TICKS) {
                    minecraft.setScreen(null);
                    advance();
                }
            }
            default -> {
                if (phaseTick >= SHUTDOWN_DELAY_TICKS) {
                    finished = true;
                    minecraft.stop();
                }
            }
        }
    }

    private static void advance() {
        phase++;
        phaseTick = 0;
    }

    private static void grab(Minecraft minecraft, String fileName) {
        Screenshot.grab(minecraft.gameDirectory, fileName, minecraft.getMainRenderTarget(), message -> {
        });
    }

    /**
     * Builds a detached block entity for the GUI: menus read type, container
     * and container data from it, none of which touch a level.
     */
    private static void openMachine(Minecraft minecraft, Block block, String title) {
        MachineBlockEntity machine = new MachineBlockEntity(BlockPos.ZERO,
                block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        machine.getVuStorage().setStoredVU(24_000);
        MachineMenu menu = new MachineMenu(0, minecraft.player.getInventory(), machine);
        minecraft.setScreen(new MachineScreen(menu, minecraft.player.getInventory(), Component.literal(title)));
    }
}
