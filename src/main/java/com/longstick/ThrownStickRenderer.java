package com.longstick;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

/** Рисует брошенную палку 3D-моделью, концом по направлению полёта. */
public class ThrownStickRenderer extends EntityRenderer<ThrownStickEntity, ThrownStickRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemRenderState item = new ItemRenderState();
        public float yaw;
        public float pitch;
    }

    private final ItemModelManager models;

    public ThrownStickRenderer(EntityRendererFactory.Context context) {
        super(context);
        this.models = context.getItemModelManager();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(ThrownStickEntity entity, State state, float tickProgress) {
        super.updateRenderState(entity, state, tickProgress);
        state.yaw = entity.getLerpedYaw(tickProgress);
        state.pitch = entity.getLerpedPitch(tickProgress);
        models.clearAndUpdate(state.item, new ItemStack(LongStick.ITEM), ItemDisplayContext.NONE,
                entity.getEntityWorld(), null, entity.getId());
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f - state.pitch));
        matrices.translate(0.0f, -1.2f, 0.0f); // кончик уходит в блок, остальное торчит
        state.item.render(matrices, queue, state.light, OverlayTexture.DEFAULT_UV, state.outlineColor);
        matrices.pop();
        super.render(state, matrices, queue, camera);
    }
}
