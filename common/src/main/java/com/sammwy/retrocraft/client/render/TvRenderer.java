package com.sammwy.retrocraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sammwy.retrocraft.compat.ConsoleRenderer;
import com.sammwy.retrocraft.server.block.*;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Paints the bound console's live picture on the television glass; the cabinet itself is the baked
 * block model.
 */
public final class TvRenderer implements ConsoleRenderer<TvBlockEntity> {
    public TvRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void draw(
            TvBlockEntity tv,
            float tickDelta,
            PoseStack matrices,
            MultiBufferSource vertices,
            int light,
            int overlay) {
        var entry = ScreenTextures.get(tv.instance());
        if (entry == null) return;
        drawOnDreamDisplay(tv, entry, matrices, vertices);
        TvBlock.Size size = tv.size();
        matrices.pushPose();
        matrices.translate(.5, 0, .5);
        float rotation =
                switch (tv.getBlockState().getValue(TvBlock.FACING)) {
                    case EAST -> -90;
                    case SOUTH -> 180;
                    case WEST -> 90;
                    default -> 0;
                };
        matrices.mulPose(Axis.YP.rotationDegrees(rotation));
        DockedConsoleRenderer.drawScreen(
                entry,
                matrices,
                vertices,
                size.screenX0,
                size.screenX1,
                size.screenY0,
                size.screenY1,
                size.screenZ);
        matrices.popPose();
    }

    /** Also shows the picture on a Dream Displays screen placed near the TV. */
    private void drawOnDreamDisplay(
            TvBlockEntity tv,
            ScreenTextures.Entry entry,
            PoseStack matrices,
            MultiBufferSource vertices) {
        var pos = tv.getBlockPos();
        var area =
                DreamDisplayLink.nearest(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        if (area == null) return;
        matrices.pushPose();
        matrices.translate(area.x() - pos.getX(), area.y() - pos.getY(), area.z() - pos.getZ());
        float rotation =
                switch (area.facing()) {
                    case "EAST" -> -90;
                    case "SOUTH" -> 180;
                    case "WEST" -> 90;
                    default -> 0;
                };
        matrices.mulPose(Axis.YP.rotationDegrees(rotation));
        // Units are sixteenths of a block; the last value puts the picture just proud of the wall.
        DockedConsoleRenderer.drawScreen(
                entry,
                matrices,
                vertices,
                8 - area.width() * 8f,
                8 + area.width() * 8f,
                0,
                area.height() * 16f,
                -1.2f);
        matrices.popPose();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
