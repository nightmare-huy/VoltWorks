package com.voltworks.client;

import com.voltworks.machine.MultiblockControllerBlockEntity;
import com.voltworks.registration.Registration;
import com.voltworks.block.MultiblockHatch;
import com.voltworks.machine.MachineBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Ten-second structure preview: wireframes every shell cell, green where the
 * casing or hatch already stands, red where it is missing.
 */
public final class MultiblockHologramRenderer implements BlockEntityRenderer<MultiblockControllerBlockEntity> {
    public MultiblockHologramRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MultiblockControllerBlockEntity controller, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (!controller.isHologramActive()) {
            return;
        }
        Level level = controller.getLevel();
        if (level == null) {
            return;
        }
        BlockPos origin = controller.getBlockPos();
        for (BlockPos cell : controller.structureCellPositions()) {
            BlockState state = level.getBlockState(cell);
            boolean present = state.getBlock() == Registration.MV_MACHINE_CASING.get()
                    || state.getBlock() instanceof MultiblockHatch;
            float red = present ? 0.25F : 0.95F;
            float green = present ? 0.90F : 0.30F;
            float blue = present ? 0.35F : 0.25F;
            BlockPos rel = cell.subtract(origin);
            pose.pushPose();
            pose.translate(rel.getX(), rel.getY(), rel.getZ());
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines()),
                    0.003, 0.003, 0.003, 0.997, 0.997, 0.997, red, green, blue, 0.9F);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(MultiblockControllerBlockEntity controller) {
        // The preview may extend well past the controller's chunk view.
        return true;
    }

    @Override
    public boolean rendersInLabel(MultiblockControllerBlockEntity controller) {
        return false;
    }
}
