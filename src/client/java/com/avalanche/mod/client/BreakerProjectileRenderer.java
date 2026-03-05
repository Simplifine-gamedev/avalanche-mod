package com.avalanche.mod.client;

import com.avalanche.mod.entity.BreakerProjectileEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class BreakerProjectileRenderer extends EntityRenderer<BreakerProjectileEntity> {

    public BreakerProjectileRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(BreakerProjectileEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();

        // Rotate based on velocity direction
        float time = (entity.age + tickDelta) * 0.5f;
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 50));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(time * 30));

        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(getTexture(entity)));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Render a glowing energy orb
        float size = 0.3f;
        float pulse = (float) (1.0 + 0.2 * Math.sin(time * 2));
        size *= pulse;

        // Core (bright yellow/white)
        renderGlowingSphere(consumer, matrix, size * 0.5f, 255, 255, 200, 255, light);
        
        // Middle layer (orange)
        renderGlowingSphere(consumer, matrix, size * 0.7f, 255, 180, 50, 200, light);
        
        // Outer layer (red glow)
        renderGlowingSphere(consumer, matrix, size, 255, 100, 50, 150, light);

        // Energy spikes
        int spikes = 6;
        for (int i = 0; i < spikes; i++) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 360f / spikes + time * 100));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45));
            
            Matrix4f spikeMatrix = matrices.peek().getPositionMatrix();
            float spikeLength = size * 1.5f * pulse;
            
            consumer.vertex(spikeMatrix, 0, 0, 0).color(255, 255, 100, 255).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
            consumer.vertex(spikeMatrix, 0.02f, spikeLength, 0).color(255, 200, 50, 100).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
            consumer.vertex(spikeMatrix, -0.02f, spikeLength, 0).color(255, 200, 50, 100).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
            consumer.vertex(spikeMatrix, 0, 0, 0).color(255, 255, 100, 255).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
            
            matrices.pop();
        }

        matrices.pop();

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    private void renderGlowingSphere(VertexConsumer consumer, Matrix4f matrix, float radius, 
                                      int r, int g, int b, int a, int light) {
        int segments = 8;
        
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);
            
            for (int j = 0; j < segments / 2; j++) {
                float phi1 = (float) (j * Math.PI / (segments / 2));
                float phi2 = (float) ((j + 1) * Math.PI / (segments / 2));
                
                float x1 = (float) (radius * Math.sin(phi1) * Math.cos(angle1));
                float y1 = (float) (radius * Math.cos(phi1));
                float z1 = (float) (radius * Math.sin(phi1) * Math.sin(angle1));
                
                float x2 = (float) (radius * Math.sin(phi1) * Math.cos(angle2));
                float y2 = (float) (radius * Math.cos(phi1));
                float z2 = (float) (radius * Math.sin(phi1) * Math.sin(angle2));
                
                float x3 = (float) (radius * Math.sin(phi2) * Math.cos(angle2));
                float y3 = (float) (radius * Math.cos(phi2));
                float z3 = (float) (radius * Math.sin(phi2) * Math.sin(angle2));
                
                float x4 = (float) (radius * Math.sin(phi2) * Math.cos(angle1));
                float y4 = (float) (radius * Math.cos(phi2));
                float z4 = (float) (radius * Math.sin(phi2) * Math.sin(angle1));
                
                consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
                consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
                consumer.vertex(matrix, x3, y3, z3).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
                consumer.vertex(matrix, x4, y4, z4).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
            }
        }
    }

    @Override
    public Identifier getTexture(BreakerProjectileEntity entity) {
        return Identifier.ofVanilla("textures/particle/glow.png");
    }
}
