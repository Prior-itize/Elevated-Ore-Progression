package io.github.prioritize.oredeposits.scanner.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;

/** Collects coloured triangles and draws them in one go. */
public final class Shapes {
    private final Matrix4f pose;
    private final BufferBuilder buf;
    private boolean empty = true;

    public Shapes(Matrix4f pose) {
        this.pose = pose;
        this.buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    }

    void vertex(float x, float y, int rgb, float a) {
        buf.addVertex(pose, x, y, 0).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, (int) (Mth.clamp(a, 0, 1) * 255));
        empty = false;
    }

    public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int rgb, float a) {
        vertex(x0, y0, rgb, a);
        vertex(x1, y1, rgb, a);
        vertex(x2, y2, rgb, a);
    }

    public void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int rgb, float a) {
        triangle(x0, y0, x1, y1, x2, y2, rgb, a);
        triangle(x0, y0, x2, y2, x3, y3, rgb, a);
    }

    public void quadLine(float x0, float y0, float x1, float y1, float w, int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1e-3f)
            return;
        float nx = -dy / len * w / 2, ny = dx / len * w / 2;
        quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, rgb, a);
    }

    public void ring(float cx, float cy, float r, float w, int rgb, float a) {
        int seg = Math.max(32, (int) r);
        for (int i = 0; i < seg; i++) {
            float t0 = Mth.TWO_PI * i / seg, t1 = Mth.TWO_PI * (i + 1) / seg;
            float ri = r - w / 2, ro = r + w / 2;
            quad(cx + ri * Mth.cos(t0), cy + ri * Mth.sin(t0), cx + ro * Mth.cos(t0), cy + ro * Mth.sin(t0),
                    cx + ro * Mth.cos(t1), cy + ro * Mth.sin(t1), cx + ri * Mth.cos(t1), cy + ri * Mth.sin(t1), rgb, a);
        }
    }

    /** Pie slice between two angles in degrees, clockwise from straight up. */
    public void sector(float cx, float cy, float r, float a0, float a1, int rgb, float a) {
        int seg = 3;
        for (int i = 0; i < seg; i++) {
            float t0 = (a0 + (a1 - a0) * i / seg) * Mth.DEG_TO_RAD, t1 = (a0 + (a1 - a0) * (i + 1) / seg) * Mth.DEG_TO_RAD;
            triangle(cx, cy, cx + r * Mth.sin(t0), cy - r * Mth.cos(t0), cx + r * Mth.sin(t1), cy - r * Mth.cos(t1), rgb, a);
        }
    }

    public void disc(float cx, float cy, float r, int rgb, float a) {
        int seg = 16;
        for (int i = 0; i < seg; i++) {
            float t0 = Mth.TWO_PI * i / seg, t1 = Mth.TWO_PI * (i + 1) / seg;
            triangle(cx, cy, cx + r * Mth.cos(t1), cy + r * Mth.sin(t1), cx + r * Mth.cos(t0), cy + r * Mth.sin(t0), rgb, a);
        }
    }

    public void draw() {
        MeshData mesh = buf.build();
        if (mesh == null || empty)
            return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
