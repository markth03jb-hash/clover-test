package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Star Brand's forms (server/StarBrand.form, FxPacket shape 113), drawn as energy on the player:
 * kind 0 = Starborn (Brand V) - two fans of seven white-gold feathers of light from the shoulder blades, slowly beating,
 * a halo of eight star points over the head, and star motes drifting off; kind 1 = Brand IV's Halo (just the halo).
 * Additive glow only - no model, no vanilla particles.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class StarbornClient {
    private StarbornClient() {}

    public static final byte SHAPE = 113;
    private record Form(int kind, double until) {}
    private static final Map<Integer, Form> FORMS = new HashMap<>();   // entity id -> its form

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (p.life <= 0) FORMS.remove(p.id);
        else FORMS.put(p.id, new Form((int) p.h, mc.level.getGameTime() + p.life));
    }

    static void clear() { FORMS.clear(); }

    /** One body to draw a form on (camera-relative). */
    private record Body(Vec3 at, Vec3 fwd, Vec3 side, double h, boolean me, float fade, Vec3 left, Vec3 up, double t) {
        Vec3 root() { return at.add(0, h * 0.74, 0).subtract(fwd.scale(0.22)); }
        Vec3 head() { return at.add(0, h + 0.32 + Math.sin(t * 0.1) * 0.03, 0); }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || FORMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { FORMS.clear(); return; }
        float pt = e.getPartialTick();
        double t = mc.level.getGameTime() + pt;
        Vec3 cam = e.getCamera().getPosition();
        Vector3f lv = e.getCamera().getLeftVector(), uv = e.getCamera().getUpVector();
        Vec3 left = new Vec3(lv.x(), lv.y(), lv.z()), up = new Vec3(uv.x(), uv.y(), uv.z());
        Matrix4f m = e.getPoseStack().last().pose();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        java.util.List<Object[]> todo = new java.util.ArrayList<>();
        for (Iterator<Map.Entry<Integer, Form>> it = FORMS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Form> en = it.next();
            Entity ent = mc.level.getEntity(en.getKey());
            Form f = en.getValue();
            if (t > f.until() || ent == null || !ent.isAlive()) { it.remove(); continue; }
            Vec3 at = new Vec3(Mth.lerp(pt, ent.xo, ent.getX()), Mth.lerp(pt, ent.yo, ent.getY()), Mth.lerp(pt, ent.zo, ent.getZ())).subtract(cam);
            float yaw = ent instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : ent.getYRot();
            double yr = Math.toRadians(yaw);
            Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr)), side = new Vec3(Math.cos(yr), 0, Math.sin(yr));
            float fade = (float) Mth.clamp((f.until() - t) / 20.0, 0, 1);   // fades over its last second
            todo.add(new Object[]{f.kind(), new Body(at, fwd, side, ent.getBbHeight(), ent == mc.getCameraEntity() && firstPerson, fade, left, up, t)});
        }
        if (todo.isEmpty()) return;
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int pass = 0; pass < 2; pass++) {   // 0: the solid parts (black wing, bone), 1: the light (additive)
            if (pass == 0) RenderSystem.defaultBlendFunc();
            else RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            BufferBuilder bb = Tesselator.getInstance().getBuilder();
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Object[] o : todo) draw(bb, m, pass, (Integer) o[0], (Body) o[1]);
            BufferUploader.drawWithShader(bb.end());
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    static final float[] GOLD = {1F, 0.86F, 0.5F}, WHITE = {1F, 0.97F, 0.86F};

    /** One form, one pass. Kinds: server/StarResonance (0 Starborn, 1 Halo, 2-7 Resonance, 8-10 Kindred Light). */
    private static void draw(BufferBuilder bb, Matrix4f m, int pass, int kind, Body b) {
        double t = b.t();
        float f = b.fade();
        Vec3 root = b.root();
        double beat = Math.sin(t * 0.11) * 0.12;
        boolean glow = pass == 1;
        switch (kind) {
            case 1 -> { if (glow) halo(bb, m, b.head(), t, b.left(), b.up(), f); }
            case 2 -> {   // Asta: Anti-Star Union - his black devil wing, a star wing on the other side, horns
                if (!b.me()) {
                    devilWing(bb, m, root.add(b.side().scale(-0.12)), b.side().scale(-1), b.fwd(), beat, f, pass);
                    if (glow) wing(bb, m, root.add(b.side().scale(0.12)), b.side(), b.fwd(), beat, f, 1F, 0.86F, 0.5F, 1F, 0.97F, 0.86F, 1.0, 7);
                }
                horns(bb, m, b, pass, f);
                if (glow) motes(bb, m, b, 1F, 0.8F, 0.35F, 10);
            }
            case 3 -> {   // Yami: Moonless Dawn - black crescents fanned behind, a crescent moon over his head
                if (!b.me()) crescents(bb, m, b, pass, f);
                if (glow) moon(bb, m, b.head().add(0, 0.12, 0), b.left(), b.up(), t, f);
                if (glow) motes(bb, m, b, 0.95F, 0.95F, 1F, 8);
            }
            case 4 -> {   // Yuno: Star Gale - streaming wind wings and a crown of five stars
                if (glow && !b.me()) windWings(bb, m, b, f);
                if (glow) crown(bb, m, b, 5, f);
            }
            case 5 -> {   // Luck: Storm Star - wings of forked lightning, a crackling halo, rings at hands and feet
                if (glow && !b.me()) boltWings(bb, m, b, f);
                if (glow) { jaggedHalo(bb, m, b, f); limbRings(bb, m, b, f); }
            }
            case 6 -> {   // Mereoleona: Lion Sun - a mane of flame, flame claws, a small sun
                if (glow) { mane(bb, m, b, f); if (!b.me()) claws(bb, m, b, f); sun(bb, m, b.head().add(0, 0.35, 0), b.left(), b.up(), 0.22, t, f); }
            }
            case 7 -> {   // Zenon: Marrow Star - his bone wing, a pale star wing, a crown of bone
                if (!b.me()) {
                    boneWing(bb, m, root.add(b.side().scale(-0.12)), b.side().scale(-1), b.fwd(), beat, f, pass);
                    if (glow) wing(bb, m, root.add(b.side().scale(0.12)), b.side(), b.fwd(), beat, f, 0.9F, 0.9F, 0.84F, 1F, 1F, 0.96F, 0.85, 5);
                }
                boneCrown(bb, m, b, pass, f);
            }
            default -> {   // 0 Starborn, 8 Crowned Star, 9 Open Heaven, 10 Two Suns
                if (!glow) return;
                if (kind == 8) bigHalo(bb, m, b, f); else halo(bb, m, b.head(), t, b.left(), b.up(), f);
                if (!b.me()) {
                    double scale = kind == 9 ? 0.8 : 1.0;
                    for (int s = -1; s <= 1; s += 2) {
                        float[] c = kind == 10 ? new float[]{1F, 0.7F, 0.3F} : GOLD;
                        wing(bb, m, root.add(b.side().scale(0.12 * s)), b.side().scale(s), b.fwd(), beat, f, c[0], c[1], c[2], 1F, 0.97F, 0.86F, scale, 7);
                        if (kind == 9) wing(bb, m, root.add(b.side().scale(0.14 * s)), b.side().scale(s), b.fwd(), -beat, f, 0.6F, 0.9F, 1F, 0.95F, 1F, 1F, 1.25, 6);
                    }
                }
                if (kind == 9) for (int k = 0; k < 4; k++) ringFlat(bb, m, b.at().add(0, 0.3 + k * 0.5, 0), 1.3 + k * 0.35, t * 0.08 + k, 0.6F, 0.9F, 1F, 0.25F * f);
                if (kind == 10) {
                    double a = t * 0.06;
                    sun(bb, m, b.at().add(Math.cos(a) * 1.6, b.h() + 0.9, Math.sin(a) * 1.6), b.left(), b.up(), 0.35, t, f);
                    ringFlat(bb, m, b.at().add(0, b.h() + 0.9, 0), 1.6, 0, 1F, 0.75F, 0.4F, 0.18F * f);
                }
                motes(bb, m, b, 1F, 0.93F, 0.7F, 12);
            }
        }
    }

    private static void motes(BufferBuilder bb, Matrix4f m, Body b, float r, float g, float bl, int n) {
        double t = b.t();
        for (int k = 0; k < n; k++) {
            double ph = (t * 0.012 + k * 0.6180339) % 1.0, a = k * 2.399;
            double rr = 0.5 + ph * 1.6, y = b.h() * 0.3 + Math.sin(k * 1.7) * 0.6 + ph * 1.2;
            Vec3 c = b.at().add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            spark(bb, m, c, b.left(), b.up(), 0.05 + 0.03 * Math.sin(t * 0.3 + k), r, g, bl, 0.9F * b.fade() * (float) (1 - ph));
        }
    }

    /** A strip from a to b, w wide, turned to face the camera. */
    private static void seg(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, double w, float r, float g, float bl, float al) {
        Vec3 d = b.subtract(a), view = a.add(b).scale(0.5);
        Vec3 s = d.cross(view);
        if (s.lengthSqr() < 1e-9) return;
        s = s.normalize().scale(w * 0.5);
        v(bb, m, a.add(s), r, g, bl, al); v(bb, m, b.add(s), r, g, bl, al); v(bb, m, b.subtract(s), r, g, bl, al); v(bb, m, a.subtract(s), r, g, bl, al);
    }
    private static void tri(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, float r, float g, float bl, float al) {
        v(bb, m, a, r, g, bl, al); v(bb, m, b, r, g, bl, al); v(bb, m, c, r, g, bl, al); v(bb, m, c, r, g, bl, al);
    }

    /** Asta's devil wing: five black spars and the torn membrane between them, edged in gold light. */
    private static void devilWing(BufferBuilder bb, Matrix4f m, Vec3 root, Vec3 out, Vec3 fwd, double beat, float f, int pass) {
        double[][] tips = {{0.55, 1.5}, {1.25, 1.85}, {1.85, 1.3}, {2.05, 0.55}, {1.7, -0.35}, {1.0, -0.6}};
        Vec3[] p = new Vec3[tips.length];
        for (int i = 0; i < tips.length; i++)
            p[i] = root.add(out.scale(tips[i][0])).add(0, tips[i][1] + beat * (1 - i / 6.0) * 1.5, 0).subtract(fwd.scale(0.3 + tips[i][0] * 0.15));
        for (int i = 0; i < p.length - 1; i++) {
            Vec3 notch = p[i].lerp(p[i + 1], 0.5).lerp(root, 0.28);   // torn scallops between the spars
            if (pass == 0) { tri(bb, m, root, p[i], notch, 0.05F, 0.04F, 0.06F, 0.93F * f); tri(bb, m, root, notch, p[i + 1], 0.05F, 0.04F, 0.06F, 0.93F * f); }
            else { seg(bb, m, p[i], notch, 0.05, 1F, 0.78F, 0.3F, 0.9F * f); seg(bb, m, notch, p[i + 1], 0.05, 1F, 0.78F, 0.3F, 0.9F * f); }
        }
        for (Vec3 q : p) {
            if (pass == 0) seg(bb, m, root, q, 0.09, 0.12F, 0.1F, 0.12F, f);
            else seg(bb, m, root.lerp(q, 0.2), q, 0.025, 1F, 0.85F, 0.45F, 0.55F * f);   // gold veins
        }
    }

    private static void horns(BufferBuilder bb, Matrix4f m, Body b, int pass, float f) {
        Vec3 c = b.at().add(0, b.h() - 0.05, 0);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 base = c.add(b.side().scale(0.2 * s)), tip = base.add(b.side().scale(0.16 * s)).add(0, 0.42, 0).subtract(b.fwd().scale(0.1));
            if (pass == 0) seg(bb, m, base, tip, 0.1, 0.06F, 0.05F, 0.07F, f);
            else { seg(bb, m, base, tip, 0.03, 1F, 0.8F, 0.4F, 0.9F * f); star(bb, m, tip, b.left(), b.up(), 0.08, 1F, 0.95F, 0.8F, f); }
        }
    }

    /** Yami: black crescents fanned out behind, each with a thin white edge of star light. */
    private static void crescents(BufferBuilder bb, Matrix4f m, Body b, int pass, float f) {
        Vec3 c = b.root().subtract(b.fwd().scale(0.15));
        for (int j = 0; j < 4; j++) {
            double R = 0.9 + j * 0.38, wob = Math.sin(b.t() * 0.07 + j) * 0.06;
            for (int s = -1; s <= 1; s += 2) {
                int n = 10;
                for (int i = 0; i < n; i++) {
                    double a0 = Math.toRadians(15 + i * 70.0 / n) + wob, a1 = Math.toRadians(15 + (i + 1) * 70.0 / n) + wob;
                    Vec3 p0 = c.add(b.side().scale(s * Math.cos(a0) * R)).add(0, Math.sin(a0) * R - 0.2, 0);
                    Vec3 p1 = c.add(b.side().scale(s * Math.cos(a1) * R)).add(0, Math.sin(a1) * R - 0.2, 0);
                    double taper = Math.sin(Math.PI * (i + 0.5) / n);
                    if (pass == 0) seg(bb, m, p0, p1, 0.16 * taper + 0.02, 0.03F, 0.02F, 0.05F, 0.9F * f);
                    else seg(bb, m, p0.add(0, 0.07 * taper, 0), p1.add(0, 0.07 * taper, 0), 0.025, 1F, 0.98F, 0.9F, 0.85F * f);
                }
            }
        }
    }

    private static void moon(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double t, float f) {
        int n = 14;
        for (int i = 0; i < n; i++) {   // a crescent: the lit rim of a disc, thick in the middle
            double a0 = Math.PI * 0.15 + i * Math.PI * 1.3 / n, a1 = Math.PI * 0.15 + (i + 1) * Math.PI * 1.3 / n;
            double th = 0.03 + 0.07 * Math.sin(Math.PI * (i + 0.5) / n);
            Vec3 p0 = c.add(left.scale(Math.cos(a0) * 0.22)).add(up.scale(Math.sin(a0) * 0.22)), p1 = c.add(left.scale(Math.cos(a1) * 0.22)).add(up.scale(Math.sin(a1) * 0.22));
            seg(bb, m, p0, p1, th, 1F, 0.97F, 0.85F, 0.95F * f);
            seg(bb, m, p0, p1, th * 2.5, 1F, 0.9F, 0.7F, 0.25F * f);
        }
    }

    /** Yuno: streaming ribbons of wind, five a side, rippling back. */
    private static void windWings(BufferBuilder bb, Matrix4f m, Body b, float f) {
        double t = b.t();
        for (int s = -1; s <= 1; s += 2) {
            Vec3 r = b.root().add(b.side().scale(0.12 * s));
            for (int j = 0; j < 5; j++) {
                double ang = Math.toRadians(60 - j * 24);
                Vec3 prev = r;
                for (int k = 1; k <= 12; k++) {
                    double u = k / 12.0, L = 0.2 + u * 1.9;
                    double wave = Math.sin(t * 0.25 - u * 5 + j) * 0.12 * u;
                    Vec3 q = r.add(b.side().scale(s * Math.cos(ang) * L)).add(0, Math.sin(ang) * L * 0.85 + wave - u * u * 0.3, 0).subtract(b.fwd().scale(0.25 + u * 0.55));
                    float al = (float) (1 - u * 0.7) * f;
                    seg(bb, m, prev, q, 0.16 * (1 - u * 0.6), 0.55F, 0.95F, 0.85F, 0.3F * al);
                    seg(bb, m, prev, q, 0.035, 0.92F, 1F, 0.97F, 0.85F * al);
                    prev = q;
                }
            }
        }
    }

    private static void crown(BufferBuilder bb, Matrix4f m, Body b, int n, float f) {
        Vec3 c = b.head().add(0, -0.05, 0);
        for (int k = 0; k < n; k++) {
            double a = (k - (n - 1) / 2.0) * 0.42;
            Vec3 p = c.add(b.side().scale(Math.sin(a) * 0.34)).add(0, Math.cos(a) * 0.12, 0).add(b.fwd().scale(Math.cos(a) * 0.05));
            double tw = 0.1 + 0.02 * Math.sin(b.t() * 0.3 + k) + (k == n / 2 ? 0.04 : 0);
            star(bb, m, p, b.left(), b.up(), tw * 1.9, 1F, 0.75F, 0.3F, 0.35F * f);
            star(bb, m, p, b.left(), b.up(), tw, 1F, 0.95F, 0.7F, f);
        }
    }

    /** Luck: forked bolts for wings - they re-fork every two ticks. */
    private static void boltWings(BufferBuilder bb, Matrix4f m, Body b, float f) {
        long seed = (long) (b.t() / 2);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 r = b.root().add(b.side().scale(0.12 * s));
            for (int j = 0; j < 5; j++) {
                java.util.Random rnd = new java.util.Random(seed * 31 + j * 7 + s);
                double ang = Math.toRadians(60 - j * 25), L = 1.8 - Math.abs(j - 2) * 0.2;
                Vec3 end = r.add(b.side().scale(s * Math.cos(ang) * L)).add(0, Math.sin(ang) * L, 0).subtract(b.fwd().scale(0.35));
                bolt(bb, m, r, end, rnd, 0.1, f, 2);
            }
        }
    }

    private static void bolt(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 z, java.util.Random rnd, double w, float f, int forks) {
        Vec3 prev = a;
        int n = 7;
        for (int k = 1; k <= n; k++) {
            Vec3 q = k == n ? z : a.lerp(z, k / (double) n).add(rnd.nextGaussian() * 0.09, rnd.nextGaussian() * 0.09, rnd.nextGaussian() * 0.09);
            seg(bb, m, prev, q, w * 2.6, 1F, 0.85F, 0.2F, 0.3F * f);
            seg(bb, m, prev, q, w * 0.5, 1F, 1F, 0.85F, 0.95F * f);
            if (forks > 0 && k == 3 + rnd.nextInt(3)) bolt(bb, m, q, q.add(z.subtract(a).scale(0.35)).add(rnd.nextGaussian() * 0.3, rnd.nextGaussian() * 0.3, 0), rnd, w * 0.6, f, forks - 1);
            prev = q;
        }
    }

    private static void jaggedHalo(BufferBuilder bb, Matrix4f m, Body b, float f) {
        Vec3 c = b.head();
        java.util.Random rnd = new java.util.Random((long) (b.t() / 2));
        Vec3 prev = null, first = null;
        for (int i = 0; i <= 16; i++) {
            double a = i * Math.PI * 2 / 16, R = 0.38 + (i % 2 == 0 ? 0.05 : -0.03) + rnd.nextGaussian() * 0.02;
            Vec3 q = i == 16 ? first : c.add(Math.cos(a) * R, rnd.nextGaussian() * 0.03, Math.sin(a) * R);
            if (first == null) first = q;
            if (prev != null) { seg(bb, m, prev, q, 0.09, 1F, 0.85F, 0.2F, 0.35F * f); seg(bb, m, prev, q, 0.025, 1F, 1F, 0.8F, f); }
            prev = q;
        }
    }

    private static void limbRings(BufferBuilder bb, Matrix4f m, Body b, float f) {
        double h = b.h();
        for (int s = -1; s <= 1; s += 2) {
            ringFlat(bb, m, b.at().add(b.side().scale(0.38 * s)).add(0, h * 0.42, 0), 0.16, b.t() * 0.4, 1F, 0.9F, 0.3F, 0.9F * f);
            ringFlat(bb, m, b.at().add(b.side().scale(0.13 * s)).add(0, 0.12, 0), 0.17, -b.t() * 0.4, 1F, 0.9F, 0.3F, 0.9F * f);
        }
    }

    /** Mereoleona: a mane of flame round head and shoulders, flickering. */
    private static void mane(BufferBuilder bb, Matrix4f m, Body b, float f) {
        Vec3 c = b.at().add(0, b.h() * 0.86, 0).subtract(b.fwd().scale(0.08));
        for (int k = 0; k < 22; k++) {
            double a = Math.PI * (k / 21.0) - Math.PI;   // the back half-circle, side to side over the head
            double fl = 0.75 + 0.25 * Math.sin(b.t() * 0.5 + k * 1.3);
            Vec3 dir = b.side().scale(Math.cos(a)).add(0, -Math.sin(a), 0).subtract(b.fwd().scale(0.3)).normalize();
            Vec3 base = c.add(dir.scale(0.28)), tip = c.add(dir.scale((0.6 + (k % 3) * 0.14) * fl));
            Vec3 w = dir.cross(b.fwd()).normalize().scale(0.07);
            v(bb, m, base.add(w), 1F, 0.35F, 0.08F, 0.75F * f); v(bb, m, tip, 1F, 0.75F, 0.2F, 0.1F * f);
            v(bb, m, tip, 1F, 0.75F, 0.2F, 0.1F * f); v(bb, m, base.subtract(w), 1F, 0.35F, 0.08F, 0.75F * f);
        }
    }

    private static void claws(BufferBuilder bb, Matrix4f m, Body b, float f) {
        for (int s = -1; s <= 1; s += 2) {
            Vec3 r = b.at().add(0, b.h() * 0.6, 0).add(b.side().scale(0.4 * s)).subtract(b.fwd().scale(0.2));
            for (int j = 0; j < 3; j++) {
                double ang = Math.toRadians(30 - j * 30), fl = 0.85 + 0.15 * Math.sin(b.t() * 0.4 + j + s);
                Vec3 tip = r.add(b.side().scale(s * Math.cos(ang) * 1.5 * fl)).add(0, Math.sin(ang) * 1.5 * fl, 0).subtract(b.fwd().scale(0.3));
                Vec3 w = new Vec3(0, 0.12, 0);
                v(bb, m, r.add(w), 1F, 0.45F, 0.1F, 0.7F * f); v(bb, m, tip, 1F, 0.8F, 0.3F, 0.15F * f);
                v(bb, m, tip, 1F, 0.8F, 0.3F, 0.15F * f); v(bb, m, r.subtract(w), 1F, 0.45F, 0.1F, 0.7F * f);
                seg(bb, m, r, tip, 0.03, 1F, 0.92F, 0.6F, 0.9F * f);
            }
        }
    }

    private static void sun(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double r, double t, float f) {
        spark(bb, m, c, left, up, r * 2.4, 1F, 0.55F, 0.15F, 0.25F * f);
        spark(bb, m, c, left, up, r * 1.5, 1F, 0.75F, 0.3F, 0.5F * f);
        spark(bb, m, c, left, up, r, 1F, 0.97F, 0.8F, 0.95F * f);
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + t * 0.03;
            Vec3 d = left.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            seg(bb, m, c.add(d.scale(r * 1.1)), c.add(d.scale(r * (2.0 + 0.3 * Math.sin(t * 0.3 + k)))), r * 0.25, 1F, 0.85F, 0.4F, 0.6F * f);
        }
    }

    /** Zenon's bone wing: knuckled bone spars, solid. */
    private static void boneWing(BufferBuilder bb, Matrix4f m, Vec3 root, Vec3 out, Vec3 fwd, double beat, float f, int pass) {
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(70 - i * 18) + beat * (1 - i / 6.0), L = 2.0 - i * 0.12;
            Vec3 mid = root.add(out.scale(Math.cos(a) * L * 0.5)).add(0, Math.sin(a) * L * 0.5, 0).subtract(fwd.scale(0.2));
            Vec3 tip = root.add(out.scale(Math.cos(a - 0.15) * L)).add(0, Math.sin(a - 0.15) * L, 0).subtract(fwd.scale(0.45));
            if (pass == 0) {
                seg(bb, m, root, mid, 0.13, 0.92F, 0.89F, 0.8F, f); seg(bb, m, mid, tip, 0.1, 0.9F, 0.87F, 0.78F, f);
                seg(bb, m, mid.subtract(0, 0.06, 0), mid.add(0, 0.06, 0), 0.18, 0.85F, 0.82F, 0.72F, f);   // the knuckle
                seg(bb, m, tip.subtract(0, 0.07, 0), tip.add(0, 0.07, 0), 0.16, 0.85F, 0.82F, 0.72F, f);
            } else seg(bb, m, root.lerp(tip, 0.1), tip, 0.03, 1F, 1F, 0.95F, 0.35F * f);   // marrow glow
        }
    }

    private static void boneCrown(BufferBuilder bb, Matrix4f m, Body b, int pass, float f) {
        Vec3 c = b.head().add(0, -0.1, 0);
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5 + b.t() * 0.01;
            Vec3 base = c.add(Math.cos(a) * 0.36, 0, Math.sin(a) * 0.36), tip = base.add(Math.cos(a) * 0.05, 0.24, Math.sin(a) * 0.05);
            if (pass == 0) seg(bb, m, base, tip, 0.06, 0.92F, 0.89F, 0.8F, f);
            else if (k % 2 == 0) star(bb, m, tip.add(0, 0.05, 0), b.left(), b.up(), 0.07, 1F, 1F, 0.95F, f);
        }
    }

    /** Crowned Star: a wider halo of twelve stars, with rays. */
    private static void bigHalo(BufferBuilder bb, Matrix4f m, Body b, float f) {
        Vec3 c = b.head().add(0, 0.05, 0);
        ringFlat(bb, m, c, 0.55, 0, 1F, 0.95F, 0.75F, 0.8F * f);
        for (int k = 0; k < 12; k++) {
            double a = b.t() * 0.03 + k * Math.PI / 6;
            Vec3 p = c.add(Math.cos(a) * 0.55, 0, Math.sin(a) * 0.55);
            star(bb, m, p, b.left(), b.up(), 0.2, 1F, 0.8F, 0.4F, 0.35F * f);
            star(bb, m, p, b.left(), b.up(), 0.1, 1F, 0.97F, 0.85F, f);
            seg(bb, m, p, c.add(Math.cos(a) * 1.3, 0.25, Math.sin(a) * 1.3), 0.04, 1F, 0.9F, 0.6F, 0.25F * f);
        }
    }

    private static void ringFlat(BufferBuilder bb, Matrix4f m, Vec3 c, double R, double turn, float r, float g, float bl, float al) {
        int n = 28;
        for (int i = 0; i < n; i++) {
            double a0 = turn + i * Math.PI * 2 / n, a1 = turn + (i + 1) * Math.PI * 2 / n;
            seg(bb, m, c.add(Math.cos(a0) * R, 0, Math.sin(a0) * R), c.add(Math.cos(a1) * R, 0, Math.sin(a1) * R), 0.035, r, g, bl, al);
        }
    }

    /** One wing: feathers fanned out from the root, from up-and-out to down-and-out, swept a little back. */
    private static void wing(BufferBuilder bb, Matrix4f m, Vec3 root, Vec3 out, Vec3 fwd, double beat, float fade,
                             float gr, float gg, float gb, float cr, float cg, float cb, double scale, int n) {
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(52 - i * 105.0 / Math.max(1, n - 1) * 6 / 7) + beat * (1 - i / (double) n);
            double len = (1.65 - Math.abs(i - 2) * 0.16) * scale;
            Vec3 dir = out.scale(Math.cos(a)).add(0, Math.sin(a), 0).subtract(fwd.scale(0.35)).normalize();
            Vec3 tip = root.add(dir.scale(len));
            Vec3 w = dir.cross(fwd).normalize();   // the feather's broad side, in the wing's plane
            feather(bb, m, root.add(dir.scale(0.1)), tip, w, 0.17 * scale, gr, gg, gb, 0.32F * fade);   // soft glow
            feather(bb, m, root.add(dir.scale(0.15)), tip.subtract(dir.scale(0.05)), w, 0.08 * scale, cr, cg, cb, 0.7F * fade);   // bright core
        }
    }

    /** A long diamond: narrow at the root and tip, widest two-thirds along. */
    private static void feather(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 w, double width, float r, float g, float bl, float al) {
        Vec3 mid = a.lerp(b, 0.62), s = w.scale(width);
        v(bb, m, a, r, g, bl, al * 0.6F);
        v(bb, m, mid.add(s), r, g, bl, al);
        v(bb, m, b, r, g, bl, al * 0.2F);
        v(bb, m, mid.subtract(s), r, g, bl, al);
    }

    /** The halo: a thin ring with eight four-pointed stars on it, turning slowly. */
    private static void halo(BufferBuilder bb, Matrix4f m, Vec3 c, double t, Vec3 left, Vec3 up, float fade) {
        double R = 0.38, turn = t * 0.03;
        int seg = 32;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            for (int pass = 0; pass < 2; pass++) {
                double w = pass == 0 ? 0.06 : 0.022;
                float al = (pass == 0 ? 0.35F : 0.9F) * fade;
                Vec3 p0 = c.add(Math.cos(a0) * R, 0, Math.sin(a0) * R), p1 = c.add(Math.cos(a1) * R, 0, Math.sin(a1) * R);
                v(bb, m, p0.add(0, -w, 0), 1F, 0.95F, 0.75F, al); v(bb, m, p1.add(0, -w, 0), 1F, 0.95F, 0.75F, al);
                v(bb, m, p1.add(0, w, 0), 1F, 0.95F, 0.75F, al); v(bb, m, p0.add(0, w, 0), 1F, 0.95F, 0.75F, al);
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = turn + k * Math.PI / 4;
            Vec3 p = c.add(Math.cos(a) * R, 0, Math.sin(a) * R);
            double tw = 0.085 + 0.02 * Math.sin(t * 0.25 + k);
            star(bb, m, p, left, up, tw * 1.8, 1F, 0.8F, 0.4F, 0.35F * fade);
            star(bb, m, p, left, up, tw, 1F, 0.97F, 0.85F, 0.95F * fade);
        }
    }

    /** A four-pointed star facing the camera. */
    private static void star(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double s, float r, float g, float b, float al) {
        Vec3 l = left.scale(s), u = up.scale(s), l2 = left.scale(s * 0.22), u2 = up.scale(s * 0.22);
        v(bb, m, c.add(u), r, g, b, al); v(bb, m, c.add(l2), r, g, b, al); v(bb, m, c.subtract(u), r, g, b, al); v(bb, m, c.subtract(l2), r, g, b, al);
        v(bb, m, c.add(l), r, g, b, al); v(bb, m, c.add(u2), r, g, b, al); v(bb, m, c.subtract(l), r, g, b, al); v(bb, m, c.subtract(u2), r, g, b, al);
    }

    private static void spark(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double s, float r, float g, float b, float al) {
        Vec3 l = left.scale(s), u = up.scale(s);
        v(bb, m, c.add(l).add(u), r, g, b, al); v(bb, m, c.subtract(l).add(u), r, g, b, al);
        v(bb, m, c.subtract(l).subtract(u), r, g, b, al); v(bb, m, c.add(l).subtract(u), r, g, b, al);
    }

    private static void v(BufferBuilder bb, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).endVertex();
    }
}
