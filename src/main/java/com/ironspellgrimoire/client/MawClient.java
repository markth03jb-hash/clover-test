package com.ironspellgrimoire.client;

import com.ironspellgrimoire.entity.Reacher;
import com.ironspellgrimoire.entity.StarlessMaw;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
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
 * The Starless Maw and its Reachers, drawn as energy (they have no model - NoopRenderer): the Maw a ring of void-glass
 * teeth round a lightless mouth with eaten stars spiralling in and two reaching arms; a Reacher a lightless arm out of a
 * void ring, a stolen white light in its palm. Solid dark parts first, then the additive light.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class MawClient {
    private MawClient() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        List<Entity> todo = new ArrayList<>();
        for (Entity en : mc.level.entitiesForRendering())
            if ((en instanceof StarlessMaw || en instanceof Reacher) && en.distanceToSqr(cam) < 128 * 128) todo.add(en);
        if (todo.isEmpty()) return;
        float pt = e.getPartialTick();
        double t = mc.level.getGameTime() + pt;
        Matrix4f m = e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) RenderSystem.defaultBlendFunc();
            else RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            BufferBuilder bb = Tesselator.getInstance().getBuilder();
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Entity en : todo) {
                Vec3 at = new Vec3(Mth.lerp(pt, en.xo, en.getX()), Mth.lerp(pt, en.yo, en.getY()), Mth.lerp(pt, en.zo, en.getZ())).subtract(cam);
                if (en instanceof StarlessMaw b) maw(bb, m, pass, b, at, t);
                else if (en instanceof Reacher r) reacher(bb, m, pass, r, at, t, pt, cam);
            }
            BufferUploader.drawWithShader(bb.end());
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------ the Maw
    static void maw(BufferBuilder bb, Matrix4f m, int pass, StarlessMaw b, Vec3 at, double t) {
        double yr = Math.toRadians(b.getYRot());
        Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr)), side = new Vec3(Math.cos(yr), 0, Math.sin(yr)), up = new Vec3(0, 1, 0);
        Vec3 c = at.add(0, b.getBbHeight() * 0.5, 0);
        float life = b.deathTime > 0 ? Math.max(0F, 1F - b.deathTime / 60F) : 1F;
        int pose = b.pose();
        double since = b.tickCount - b.poseAt();
        double open = pose == 1 ? 1 + Math.min(1, since / 40.0) * 0.3 : pose == 2 ? 1.3 - Math.min(1, since / 4.0) * 0.45 : 1.0;
        double S = 1.0 * life + 0.001;
        int n = 22;
        if (pass == 0) {
            // the body of dark round the teeth, the mouth black inside it
            disc(bb, m, c.subtract(fwd.scale(0.3)), side, up, 4.0 * S, 0.07F, 0.03F, 0.12F, 0.92F);
            disc(bb, m, c.add(fwd.scale(0.05)), side, up, 2.1 * S * open, 0F, 0F, 0F, 1F);
            for (int i = 0; i < n; i++) {   // void-glass teeth, pointing out and a little forward
                double a = i * Math.PI * 2 / n + Math.sin(t * 0.02) * 0.05;
                double len = (3.4 + 0.5 * new Random(i * 31L).nextDouble()) * S;
                Vec3 base0 = ringPt(c, side, up, 2.1 * S * open, a - 0.13), base1 = ringPt(c, side, up, 2.1 * S * open, a + 0.13);
                Vec3 tip = ringPt(c, side, up, len * (pose == 2 ? 0.85 : 1), a).add(fwd.scale(0.6 * open));
                tri(bb, m, base0, base1, tip, 0.13F, 0.11F, 0.18F, 0.97F);
                Vec3 in = ringPt(c, side, up, 2.1 * S * open - 0.1, a).add(fwd.scale(0.2));
                Vec3 inTip = ringPt(c, side, up, 1.3 * S * open, a + 0.06).add(fwd.scale(0.5));   // a second row, inside the mouth
                if (i % 2 == 0) tri(bb, m, in.add(side.scale(0.15)), in.subtract(side.scale(0.15)), inTip, 0.1F, 0.08F, 0.14F, 0.97F);
            }
            for (int s = -1; s <= 1; s += 2) arm(bb, m, c, side.scale(s), fwd, t, S, 0, s);
        } else {
            for (int k = 0; k < 3; k++) ring(bb, m, c.subtract(fwd.scale(0.35)), side, up, (4.1 + k * 0.35) * S, 0.05 + k * 0.06, 0.45F, 0.3F, 0.95F, (0.35F - k * 0.1F) * life);
            for (int i = 0; i < n; i++) {   // faint violet edges on the teeth
                double a = i * Math.PI * 2 / n + Math.sin(t * 0.02) * 0.05;
                double len = (3.4 + 0.5 * new Random(i * 31L).nextDouble()) * S;
                Vec3 tip = ringPt(c, side, up, len * (pose == 2 ? 0.85 : 1), a).add(fwd.scale(0.6 * open));
                seg(bb, m, ringPt(c, side, up, 2.1 * S * open, a), tip, 0.04, 0.6F, 0.5F, 1F, 0.45F * life);
            }
            for (int k = 0; k < 34; k++) {   // the stars it has eaten, spiralling in to the core
                double ph = (t * 0.006 + k * 0.6180339) % 1.0, a = k * 2.399 + ph * 9;
                double r = 2.0 * (1 - ph) * open;
                Vec3 p = c.add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)).add(fwd.scale(0.1 + 0.4 * ph));
                spark(bb, m, p, side, up, 0.05 + 0.04 * (1 - ph), 1F, 0.96F, 0.85F, 0.95F * (float) (0.3 + ph * 0.7) * life);
            }
            double pulse = 0.25 + 0.06 * Math.sin(t * 0.3);
            spark(bb, m, c.add(fwd.scale(0.2)), side, up, pulse * 2.5 * S, 0.8F, 0.75F, 1F, 0.3F * life);   // the white core: its weak point
            spark(bb, m, c.add(fwd.scale(0.25)), side, up, pulse * S, 1F, 1F, 1F, life);
            for (int s = -1; s <= 1; s += 2) arm(bb, m, c, side.scale(s), fwd, t, S, 1, s);
        }
    }

    /** A reaching arm: from the side of the ring out and down, jointed, sweeping slowly; dark, with a violet core. */
    static void arm(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 out, Vec3 fwd, double t, double S, int pass, int s) {
        Vec3 prev = c.add(out.scale(3.3 * S)).add(0, -0.8 * S, 0);
        double sway = Math.sin(t * 0.03 + s) * 0.4;
        for (int k = 1; k <= 9; k++) {
            double u = k / 9.0;
            Vec3 q = c.add(out.scale((3.3 + u * 5.5) * S)).add(0, (-0.8 - Math.sin(u * Math.PI) * 1.2 - u * 2.2 + sway * u) * S, 0).add(fwd.scale((u * 3 + Math.sin(t * 0.05 + k) * 0.2) * S));
            if (pass == 0) seg(bb, m, prev, q, (0.75 - u * 0.45) * S, 0.08F, 0.05F, 0.13F, 0.96F);
            else seg(bb, m, prev, q, 0.06 * S, 0.55F, 0.45F, 1F, 0.7F);
            prev = q;
        }
        if (pass == 0) for (int f = 0; f < 4; f++) {   // the claws
            double a = -0.6 + f * 0.4;
            seg(bb, m, prev, prev.add(out.scale(Math.cos(a) * 1.1 * S)).add(fwd.scale(0.8 * S)).add(0, Math.sin(a) * 1.1 * S, 0), 0.16 * S, 0.08F, 0.05F, 0.13F, 0.96F);
        }
    }

    // ------------------------------------------------------------------ a Reacher
    static void reacher(BufferBuilder bb, Matrix4f m, int pass, Reacher r, Vec3 at, double t, float pt, Vec3 cam) {
        float life = r.deathTime > 0 ? Math.max(0F, 1F - r.deathTime / 20F) : 1F;
        double rise = Math.min(1, (r.tickCount + pt) / 20.0) * life;   // it rises out of the ground
        Vec3 target = null;
        if (r.holding() >= 0) {
            Entity h = r.level().getEntity(r.holding());
            if (h != null) target = new Vec3(Mth.lerp(pt, h.xo, h.getX()), Mth.lerp(pt, h.yo, h.getY()) + 1.1, Mth.lerp(pt, h.zo, h.getZ())).subtract(cam);
        }
        Random rnd = new Random(r.getId() * 7L);
        Vec3 prev = at;
        Vec3 top = at.add(Math.sin(t * 0.05 + r.getId()) * 0.25, 2.8 * rise, Math.cos(t * 0.04 + r.getId()) * 0.25);
        if (target != null) top = top.lerp(target, 0.55);
        int n = 10;
        for (int k = 1; k <= n; k++) {
            double u = k / (double) n;
            Vec3 q = at.lerp(top, u).add((rnd.nextDouble() - 0.5) * 0.25 * Math.sin(u * Math.PI), 0, (rnd.nextDouble() - 0.5) * 0.25 * Math.sin(u * Math.PI));
            if (k == n) q = top;
            if (pass == 0) seg(bb, m, prev, q, 0.32 - u * 0.12, 0.07F, 0.05F, 0.12F, 0.97F * life);
            else seg(bb, m, prev, q, 0.04, 0.6F, 0.5F, 1F, 0.75F * life);
            prev = q;
        }
        Vec3 dir = target != null ? target.subtract(top).normalize() : new Vec3(0, 1, 0);
        Vec3 sideV = dir.cross(new Vec3(0.3, 0.1, 1)).normalize();
        for (int f = 0; f < 4; f++) {   // the fingers, curling
            double a = -0.75 + f * 0.5, curl = 0.5 + 0.2 * Math.sin(t * 0.2 + f);
            Vec3 mid = top.add(dir.scale(0.35)).add(sideV.scale(Math.sin(a) * 0.3));
            Vec3 tip = mid.add(dir.scale(0.35 * curl)).add(sideV.scale(Math.sin(a) * 0.15)).subtract(dir.cross(sideV).scale(0.25 * curl));
            if (pass == 0) { seg(bb, m, top, mid, 0.1, 0.07F, 0.05F, 0.12F, 0.97F * life); seg(bb, m, mid, tip, 0.07, 0.07F, 0.05F, 0.12F, 0.97F * life); }
        }
        if (pass == 1) {
            Vec3 left = new Vec3(1, 0, 0), upv = new Vec3(0, 1, 0);
            spark(bb, m, top.add(dir.scale(0.2)), sideV, dir.cross(sideV).normalize(), 0.25, 0.8F, 0.75F, 1F, 0.35F * life);   // the stolen light
            spark(bb, m, top.add(dir.scale(0.2)), sideV, dir.cross(sideV).normalize(), 0.1, 1F, 1F, 0.95F, life);
            ringFlat(bb, m, at.add(0, 0.05, 0), 0.9, t * 0.05, 0.5F, 0.35F, 0.95F, 0.6F * life);
            ringFlat(bb, m, at.add(0, 0.05, 0), 0.55, -t * 0.08, 0.5F, 0.35F, 0.95F, 0.35F * life);
        }
    }

    // ------------------------------------------------------------------ primitives
    static Vec3 ringPt(Vec3 c, Vec3 side, Vec3 up, double r, double a) { return c.add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)); }

    static void disc(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 side, Vec3 up, double r, float cr, float cg, float cb, float al) {
        int n = 32;
        for (int i = 0; i < n; i++) {
            Vec3 a = ringPt(c, side, up, r, i * Math.PI * 2 / n), b = ringPt(c, side, up, r, (i + 1) * Math.PI * 2 / n);
            v(bb, m, c, cr, cg, cb, al); v(bb, m, a, cr, cg, cb, al * 0.9F); v(bb, m, b, cr, cg, cb, al * 0.9F); v(bb, m, c, cr, cg, cb, al);
        }
    }

    static void ring(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 side, Vec3 up, double r, double w, float cr, float cg, float cb, float al) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            v(bb, m, ringPt(c, side, up, r - w, a0), cr, cg, cb, al); v(bb, m, ringPt(c, side, up, r + w, a0), cr, cg, cb, 0F);
            v(bb, m, ringPt(c, side, up, r + w, a1), cr, cg, cb, 0F); v(bb, m, ringPt(c, side, up, r - w, a1), cr, cg, cb, al);
        }
    }

    static void ringFlat(BufferBuilder bb, Matrix4f m, Vec3 c, double R, double turn, float r, float g, float b, float al) {
        int n = 24;
        for (int i = 0; i < n; i++) {
            double a0 = turn + i * Math.PI * 2 / n, a1 = turn + (i + 1) * Math.PI * 2 / n;
            seg(bb, m, c.add(Math.cos(a0) * R, 0, Math.sin(a0) * R), c.add(Math.cos(a1) * R, 0, Math.sin(a1) * R), 0.06, r, g, b, al);
        }
    }

    static void seg(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, double w, float r, float g, float bl, float al) {
        Vec3 d = b.subtract(a), view = a.add(b).scale(0.5);
        Vec3 s = d.cross(view);
        if (s.lengthSqr() < 1e-9) return;
        s = s.normalize().scale(w * 0.5);
        v(bb, m, a.add(s), r, g, bl, al); v(bb, m, b.add(s), r, g, bl, al); v(bb, m, b.subtract(s), r, g, bl, al); v(bb, m, a.subtract(s), r, g, bl, al);
    }

    static void tri(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, float r, float g, float bl, float al) {
        v(bb, m, a, r, g, bl, al); v(bb, m, b, r, g, bl, al); v(bb, m, c, r, g, bl, al); v(bb, m, c, r, g, bl, al);
    }

    static void spark(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 l, Vec3 u, double s, float r, float g, float b, float al) {
        Vec3 L = l.scale(s), U = u.scale(s);
        v(bb, m, c.add(L).add(U), r, g, b, al); v(bb, m, c.subtract(L).add(U), r, g, b, al);
        v(bb, m, c.subtract(L).subtract(U), r, g, b, al); v(bb, m, c.add(L).subtract(U), r, g, b, al);
    }

    static void v(BufferBuilder bb, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).endVertex();
    }
}
