package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.draconicarsenal.DraconicArsenal;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Share one full-bright, nearest-filtered entity batch across every part of a discharge. */
final class StormAtlas {
    static final int WIDTH = 256, HEIGHT = 1024;
    static final Vec3 UP = new Vec3(0, 1, 0);
    static final Vec3 EAST = new Vec3(1, 0, 0);
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID, "textures/effect/storm_current.png");
    static final RenderType TYPE = RenderType.entityTranslucentEmissive(TEXTURE);
    private final VertexConsumer vertices;
    private final Matrix4f matrix;
    final Vec3 eye;

    StormAtlas(MultiBufferSource buffers, Matrix4f matrix, Vec3 eye) {
        vertices = buffers.getBuffer(TYPE);
        this.matrix = matrix;
        this.eye = eye;
    }

    private void vertex(Vec3 p, double u, double v, int opacity) {
        vertices.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(255, 255, 255, opacity).uv((float) (u / WIDTH), (float) (v / HEIGHT))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    void strip(Vec3 a, Vec3 b, Vec3 left, Vec3 right, double u, double v, double w, double h, int alpha) {
        vertex(a.add(left), u, v, alpha);
        vertex(a.subtract(left), u, v + h, alpha);
        vertex(b.subtract(right), u + w, v + h, alpha);
        vertex(b.add(right), u + w, v, alpha);
    }

    void tile(Vec3 pos, Vec3 side, Vec3 up, int u, int v, int w, int h, int alpha) {
        strip(pos.subtract(side), pos.add(side), up, up, u + .025, v + .025, w - .05, h - .05, alpha);
    }

    // Ten rows of ring frames, followed by two rows of 32 x 16 muzzle currents.
    void ring(Vec3 pos, Vec3 along, Vec3 up, int frame, int alpha) {
        tile(pos, along, up, frame % 4 * 64, 352 + frame / 4 * 64, 64, 64, alpha);
    }

    void outlet(Vec3 bore, Vec3 mouth, Vec3 edge, int frame, boolean active, int alpha) {
        strip(bore, mouth, edge, edge, frame * 32 + .05, active ? 1008.05 : 992.05, 31.9, 15.9, alpha);
    }

    static Vec3 right(Vec3 normal) {
        return UP.cross(normal).lengthSqr() < .0001 ? EAST : UP.cross(normal).normalize();
    }

    void face(Vec3 center, double radius, int u, int v, int size, int alpha) {
        Vec3 normal = eye.subtract(center).normalize();
        Vec3 side = right(normal).scale(radius);
        tile(center, side, normal.cross(side), u, v, size, size, alpha);
    }

    // The longitudinal axis of each face runs from a/d to b/c.
    void facet(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int material, int variant, int alpha) {
        double u = 128.05 + (variant & 7) * 16;
        double v = 64.05 + material * 8;
        vertex(a, u, v, alpha);
        vertex(b, u + 15.9, v, alpha);
        vertex(c, u + 15.9, v + 7.9, alpha);
        vertex(d, u, v + 7.9, alpha);
    }
}
