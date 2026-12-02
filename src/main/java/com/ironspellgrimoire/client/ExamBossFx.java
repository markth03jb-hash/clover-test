package com.ironspellgrimoire.client;

import com.ironspellgrimoire.entity.ExamBoss;
import com.ironspellgrimoire.entity.ExamMark;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The Exam bosses' extras, drawn as light (entity/ExamBoss, ExamMark):
 * <ul>
 *   <li>the Gauntlet Proctor's shield of light on its left arm (bright while Shield Wall is up) and its baton-spear;</li>
 *   <li>the Archivist's six orbiting pages (parchment with lines of writing) and its quill-staff;</li>
 *   <li>the Seventh Seal's crown of seven seal rings (one goes dark as each breaks) and its twin blades of light;</li>
 *   <li>the marks: the Proctor's pillars of amber light, the Archivist's floating tomes.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class ExamBossFx {
    private ExamBossFx() {}

    static final float[] AMBER = {1F, 0.76F, 0.3F}, PARCH = {0.92F, 0.85F, 0.68F}, INK = {0.35F, 0.31F, 0.28F}, SILVER = {0.92F, 0.95F, 1F}, WHITE = {1F, 1F, 1F};

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = e.getPartialTick();
        double t = mc.level.getGameTime() + pt;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f m = e.getPoseStack().last().pose();
        java.util.List<Entity> list = new java.util.ArrayList<>();
        for (Entity en : mc.level.entitiesForRendering())
            if ((en instanceof ExamBoss || en instanceof ExamMark) && en.isAlive() && en.distanceToSqr(cam) < 64 * 64) list.add(en);
        if (list.isEmpty()) return;
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int pass = 0; pass < 2; pass++) {   // 0: glow (additive), 1: solid (pages, cores)
            if (pass == 0) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            BufferBuilder bb = Tesselator.getInstance().getBuilder();
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Entity en : list) {
                Vec3 at = new Vec3(Mth.lerp(pt, en.xo, en.getX()), Mth.lerp(pt, en.yo, en.getY()), Mth.lerp(pt, en.zo, en.getZ())).subtract(cam);
                if (en instanceof ExamBoss b) boss(bb, m, b, at, t, pt, pass);
                else if (en instanceof ExamMark mk) mark(bb, m, mk, at, t, pass);
            }
            BufferUploader.drawWithShader(bb.end());
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    static void boss(BufferBuilder bb, Matrix4f m, ExamBoss b, Vec3 at, double t, float pt, int pass) {
        double by = Math.toRadians(Mth.rotLerp(pt, b.yBodyRotO, b.yBodyRot));
        Vec3 fw = new Vec3(-Math.sin(by), 0, Math.cos(by)), rt = new Vec3(-Math.cos(by), 0, -Math.sin(by));   // forward, and its right
        double h = b.getBbHeight() * (b.kind() == 1 ? 1.0 : 1.08);
        switch (b.kind()) {
            case 0 -> {   // the Proctor: shield on the left arm, baton-spear in the right hand
                boolean up = b.extra() == 1;
                Vec3 sc = at.add(rt.scale(-0.75)).add(fw.scale(0.35)).add(0, h * 0.5, 0);
                float a = up ? 0.75F : 0.4F;
                Vec3 u = new Vec3(0, 1, 0), s = rt.scale(-1).add(fw.scale(0.25)).normalize();
                Vec3[] pts = {sc.add(u.scale(0.75)).add(fw.scale(0.42)), sc.add(u.scale(0.75)).subtract(fw.scale(0.42)), sc.add(u.scale(-0.5)).subtract(fw.scale(0.42)),
                        sc.add(u.scale(-0.95)), sc.add(u.scale(-0.5)).add(fw.scale(0.42))};
                if (pass == 0) {
                    quad(bb, m, pts[0], pts[1], pts[2], pts[4], AMBER, a * 0.45F);
                    tri(bb, m, pts[2], pts[3], pts[4], AMBER, a * 0.45F);
                    for (int i = 0; i < 5; i++) bar(bb, m, pts[i], pts[(i + 1) % 5], 0.04, AMBER, a + 0.2F);
                    if (up) for (int i = 0; i < 5; i++) bar(bb, m, pts[i], pts[(i + 1) % 5], 0.12, AMBER, 0.3F);
                } else bar(bb, m, sc.add(0, 0.55, 0), sc.add(0, -0.7, 0), 0.03, WHITE, 0.9F);
                Vec3 hand = at.add(rt.scale(0.55)).add(fw.scale(0.25)).add(0, h * 0.45, 0);
                if (pass == 1) bar(bb, m, hand.add(0, -1.1, 0), hand.add(0, 1.6, 0), 0.05, new float[]{0.78F, 0.62F, 0.38F}, 1F);
                else { bar(bb, m, hand.add(0, 1.6, 0), hand.add(0, 2.1, 0), 0.09, AMBER, 0.9F); bar(bb, m, hand.add(0, -1.1, 0), hand.add(0, 1.6, 0), 0.1, AMBER, 0.18F); }
            }
            case 1 -> {   // the Archivist: six orbiting pages, a quill-staff
                for (int i = 0; i < 6; i++) {
                    double a = t * 0.04 + i * Math.PI / 3;
                    Vec3 c = at.add(Math.cos(a) * 1.5, h * 0.62 + Math.sin(t * 0.08 + i) * 0.15, Math.sin(a) * 1.5);
                    Vec3 tang = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.22), up = new Vec3(0, 0.16, 0);
                    if (pass == 1) {
                        quad(bb, m, c.add(tang).add(up), c.subtract(tang).add(up), c.subtract(tang).subtract(up), c.add(tang).subtract(up), PARCH, 0.95F);
                        for (int l = -1; l <= 1; l++) {
                            Vec3 o = up.scale(l * 0.45).add(new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.005));
                            bar(bb, m, c.add(tang.scale(0.7)).add(o), c.subtract(tang.scale(0.7)).add(o), 0.012, INK, 0.9F);
                        }
                    } else quad(bb, m, c.add(tang.scale(1.4)).add(up.scale(1.4)), c.subtract(tang.scale(1.4)).add(up.scale(1.4)), c.subtract(tang.scale(1.4)).subtract(up.scale(1.4)), c.add(tang.scale(1.4)).subtract(up.scale(1.4)), PARCH, 0.15F);
                }
                Vec3 hand = at.add(rt.scale(0.55)).add(fw.scale(0.2)).add(0, h * 0.45, 0);
                if (pass == 1) bar(bb, m, hand.add(0, -1.0, 0), hand.add(fw.scale(0.1)).add(0, 1.5, 0), 0.035, new float[]{0.95F, 0.95F, 1F}, 1F);
                else tri(bb, m, hand.add(fw.scale(0.1)).add(0, 1.5, 0), hand.add(fw.scale(-0.25)).add(0, 2.3, 0), hand.add(fw.scale(0.3)).add(0, 1.6, 0), WHITE, 0.7F);   // the quill's vane
            }
            default -> {   // the Seventh Seal: seven seal rings over its head, twin blades
                int left = Math.max(0, Math.min(7, b.extra()));
                Vec3 crown = at.add(0, h + 0.55 + Math.sin(t * 0.07) * 0.05, 0);
                for (int i = 0; i < 7; i++) {
                    double a = t * 0.03 + i * Math.PI * 2 / 7;
                    Vec3 c = crown.add(Math.cos(a) * 0.75, Math.sin(t * 0.1 + i) * 0.05, Math.sin(a) * 0.75);
                    boolean lit = i < left;
                    if (pass == 0) ring(bb, m, c, 0.16, lit ? SILVER : new float[]{0.3F, 0.3F, 0.35F}, lit ? 0.9F : 0.25F);
                    else if (lit) ring(bb, m, c, 0.08, WHITE, 0.6F);
                }
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    Vec3 hand = at.add(rt.scale(0.55 * sgn)).add(fw.scale(0.3)).add(0, h * 0.45, 0);
                    Vec3 tip = hand.add(fw.scale(1.4)).add(rt.scale(0.25 * sgn)).add(0, 0.5, 0);
                    if (pass == 0) { bar(bb, m, hand, tip, 0.14, SILVER, 0.35F); bar(bb, m, hand, tip, 0.06, SILVER, 0.8F); }
                    else { bar(bb, m, hand, tip, 0.022, WHITE, 1F); bar(bb, m, hand.add(rt.scale(0.15)), hand.subtract(rt.scale(0.15)), 0.04, new float[]{0.66F, 0.68F, 0.72F}, 1F); }
                }
            }
        }
    }

    static void mark(BufferBuilder bb, Matrix4f m, ExamMark mk, Vec3 at, double t, int pass) {
        if (mk.kind() == ExamMark.PILLAR) {   // a pillar of amber light, with a bright core and a ring at its foot
            float k = 0.7F + 0.3F * (float) Math.sin(t * 0.2 + mk.getId());
            if (pass == 0) { bar(bb, m, at, at.add(0, 5, 0), 0.45, AMBER, 0.25F * k); bar(bb, m, at, at.add(0, 5, 0), 0.2, AMBER, 0.6F * k); ring(bb, m, at.add(0, 0.05, 0), 0.9, AMBER, 0.7F); }
            else bar(bb, m, at, at.add(0, 5, 0), 0.06, WHITE, 0.95F);
        } else {   // a floating tome: a closed book with a glowing clasp
            Vec3 c = at.add(0, 0.5, 0);
            double a = t * 0.05;
            Vec3 x = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.3), z = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.22), y = new Vec3(0, 0.1, 0);
            if (pass == 1) {
                quad(bb, m, c.add(x).add(z).add(y), c.subtract(x).add(z).add(y), c.subtract(x).subtract(z).add(y), c.add(x).subtract(z).add(y), new float[]{0.2F, 0.24F, 0.5F}, 1F);
                quad(bb, m, c.add(x).add(z).subtract(y), c.subtract(x).add(z).subtract(y), c.subtract(x).subtract(z).subtract(y), c.add(x).subtract(z).subtract(y), new float[]{0.2F, 0.24F, 0.5F}, 1F);
                quad(bb, m, c.add(x).add(z).add(y), c.add(x).subtract(z).add(y), c.add(x).subtract(z).subtract(y), c.add(x).add(z).subtract(y), PARCH, 1F);
            } else { ring(bb, m, c, 0.55, AMBER, 0.6F); bar(bb, m, c.subtract(x).add(y.scale(1.2)), c.subtract(x).subtract(y.scale(1.2)), 0.05, AMBER, 0.9F); }
        }
    }

    // ------------------------------------------------------------------ shapes
    static void quad(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] col, float al) {
        v(bb, m, a, col, al); v(bb, m, b, col, al); v(bb, m, c, col, al); v(bb, m, d, col, al);
    }
    static void tri(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, float[] col, float al) { quad(bb, m, a, b, c, c, col, al); }

    static void bar(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, double w, float[] col, float al) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        d = d.normalize();
        Vec3 s1 = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(w), s2 = d.cross(s1).normalize().scale(w);
        for (Vec3 s : new Vec3[]{s1, s2}) quad(bb, m, a.subtract(s), a.add(s), b.add(s), b.subtract(s), col, al);
    }

    static void ring(BufferBuilder bb, Matrix4f m, Vec3 c, double r, float[] col, float al) {
        Vec3 prev = null;
        for (int k = 0; k <= 16; k++) {
            double a = k * Math.PI * 2 / 16;
            Vec3 q = c.add(Math.cos(a) * r, Math.sin(a) * r * 0.25, Math.sin(a) * r);
            if (prev != null) bar(bb, m, prev, q, 0.025 + r * 0.06, col, al);
            prev = q;
        }
    }

    static void v(BufferBuilder bb, Matrix4f m, Vec3 p, float[] c, float a) { bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(c[0], c[1], c[2], a).endVertex(); }
}
