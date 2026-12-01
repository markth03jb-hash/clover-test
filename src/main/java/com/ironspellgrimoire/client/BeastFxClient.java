package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The Parasite Grimoire's flesh and the Hunger Blade's hunger (server/BeastFx): shape 108 - writhing tendrils of red
 * flesh with bone hooks, ichor, bone dust and splinters, ground broken open, the Frenzy's veins and steam; shape 109 -
 * jaws of light closing, wisps of what was eaten drawn into the blade, each path's own burst (bone, crystal, shadow,
 * flame, the jaw), the blade's hunger on the hand. Drawn shapes plus a living layer of particles (client/DarkSmoke).
 */
public final class BeastFxClient {
    private BeastFxClient() {}

    private static final class L {
        final FxPacket p;
        final double born;
        L(FxPacket p, double born) { this.p = p; this.born = born; }
    }
    private static final List<L> LIVE = new ArrayList<>();
    private static long lastEmit = Long.MIN_VALUE;
    private static final double TAU = Math.PI * 2;

    static final float[] FLESH = {0.38F, 0.05F, 0.07F}, FLESH_HI = {0.85F, 0.16F, 0.16F}, BONE = {0.88F, 0.84F, 0.74F}, ICHOR = {0.42F, 0.03F, 0.05F},
            CRIMSON = {1F, 0.12F, 0.16F}, CRYSTAL = {1F, 0.55F, 0.7F}, SHADOW = {0.45F, 0.3F, 0.7F}, FLAME = {1F, 0.5F, 0.15F};

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (LIVE.size() > 400) LIVE.remove(0);
        LIVE.add(new L(p, mc.level.getGameTime()));
    }

    static void clear() { LIVE.clear(); }

    static void draw(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, double now, float pt) {
        if (LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { LIVE.clear(); return; }
        boolean emit = (long) now != lastEmit;
        if (emit) lastEmit = (long) now;
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            L l = LIVE.get(i);
            double age = now - l.born;
            if (age > l.p.life) { LIVE.remove(i); continue; }
            FxPacket p = l.p;
            if (p.shape == 108) {
                switch ((int) p.h) {
                    case 0 -> tendril(vc, m, n, cam, p.c, p.u, age + pt, p.life, p.id);
                    case 3 -> erupt(vc, m, n, cam, p, age + pt);
                    case 6 -> veins(m, cam, mc, p, age + pt, pt);
                    default -> {}
                }
                if (emit) emitParasite(mc, p, age);
            } else {
                if ((int) p.h == 1) jaws(vc, m, n, cam, p, age + pt);
                if (emit) emitHunger(mc, p, age);
            }
        }
    }

    // ================================================================== the Parasite: drawn
    /** A tendril: shoots out in three ticks, writhes, pulls back at the end. Solid flesh with a hot core and a bone hook. */
    private static void tendril(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 a, Vec3 b, double age, double life, int id) {
        Vec3 ax = b.subtract(a);
        double L = ax.length();
        if (L < 0.05) return;
        Vec3 d = ax.scale(1 / L);
        Vec3 e1 = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), e2 = d.cross(e1).normalize();
        double reach = Math.min(1, age / 3.0) * Mth.clamp((life - age) / 3.0, 0, 1);
        if (reach <= 0.02) return;
        int N = 14;
        Vec3[] pts = new Vec3[N];
        double[] w = new double[N], wc = new double[N];
        float[] al = new float[N], ac = new float[N];
        double ph = (id % 97) * 0.37;
        for (int i = 0; i < N; i++) {
            double u = i / (N - 1.0), s = u * L * reach;
            double sway = Math.sin(u * Math.PI) * Math.min(0.45, L * 0.08);
            double wob1 = Math.sin(u * 9 + age * 0.9 + ph) * sway, wob2 = Math.cos(u * 7 - age * 0.7 + ph) * sway * 0.7;
            pts[i] = a.add(d.scale(s)).add(e1.scale(wob1)).add(e2.scale(wob2));
            w[i] = 0.13 * (1 - 0.7 * u) + 0.02;
            wc[i] = w[i] * 0.35;
            al[i] = 1F;
            ac[i] = 0.7F;
        }
        VectorFxClient.sstrip(vc, m, n, cam, pts, w, al, FLESH);
        GravityFxClient.gstrip(m, cam, pts, wc, ac, FLESH_HI);
        Vec3 tip = pts[N - 1], back = pts[N - 2];
        Vec3 hd = tip.subtract(back).normalize();
        VectorFxClient.sseg(vc, m, n, cam, tip, tip.add(hd.scale(0.35)).add(e1.scale(0.12)), 0.07, 1F, 1F, BONE);   // the bone hook
    }

    /** Short tendrils and spurs breaking up out of the ground, writhing. */
    private static void erupt(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        int N = Math.max(1, Math.min(24, (int) p.a0));
        double R = Math.max(0.5, p.r);
        for (int k = 0; k < N; k++) {
            double h1 = FxBase.h2(p.id, k, 1), h2 = FxBase.h2(p.id, k, 2), h3 = FxBase.h2(p.id, k, 3);
            double a = h1 * TAU, rr = R * Math.sqrt(h2);
            Vec3 base = p.c.add(Math.cos(a) * rr, 0.02, Math.sin(a) * rr);
            double born = h3 * 4;
            if (age < born) continue;
            double t = age - born, grow = Math.min(1, t / 3.0) * Mth.clamp((p.life - age) / 4.0, 0, 1);
            if (grow <= 0.02) continue;
            double hgt = (0.8 + 1.2 * h3) * grow;
            Vec3 lean = new Vec3(Math.cos(a + 1.3) * 0.3, 1, Math.sin(a + 1.3) * 0.3).normalize();
            Vec3 top = base.add(lean.scale(hgt)).add(Math.sin(age * 0.6 + k) * 0.12, 0, Math.cos(age * 0.5 + k) * 0.12);
            tendril(vc, m, n, cam, base, top, 3 + t, 1000, p.id + k);
        }
    }

    /** The Frenzy: veins of red light crawling over the body. */
    private static void veins(Matrix4f m, Vec3 cam, Minecraft mc, FxPacket p, double age, float pt) {
        Entity e = mc.level.getEntity((int) p.v.x);
        if (e == null || e == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        Vec3 base = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        float pulse = (float) (0.45 + 0.35 * Math.sin(age * 0.8));
        double h = e.getBbHeight(), r = e.getBbWidth() * 0.55;
        for (int k = 0; k < 6; k++) {
            double a0 = k * TAU / 6 + Math.sin(age * 0.05 + k) * 0.3;
            Vec3 prev = null;
            for (int s = 0; s <= 6; s++) {
                double u = s / 6.0, a = a0 + Math.sin(u * 5 + k) * 0.35;
                Vec3 q = base.add(Math.cos(a) * r, 0.15 + u * h * 0.85, Math.sin(a) * r);
                if (prev != null) GravityFxClient.gseg(m, cam, prev, q, 0.03, pulse, pulse * 0.8F, CRIMSON);
                prev = q;
            }
        }
    }

    // ================================================================== the Parasite: the living layer
    private static Vec3 rnd(ThreadLocalRandom r) { return new Vec3(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)).normalize(); }
    private static void ichor(Vec3 at, Vec3 vel, ThreadLocalRandom r, int life) { DarkSmoke.beadTinted(at, vel, (float) r.nextDouble(0.04, 0.08), life, ICHOR[0], ICHOR[1], ICHOR[2]); }
    private static void boneChip(Vec3 at, Vec3 vel, ThreadLocalRandom r) { DarkSmoke.chip(at, vel, (float) r.nextDouble(0.05, 0.1), r.nextInt(14, 24), BONE[0], BONE[1], BONE[2]); }
    private static void chalk(Vec3 at, Vec3 vel, float size, int life) { DarkSmoke.greySmoke(at, vel, size, life, 0.85F); }

    private static void emitParasite(Minecraft mc, FxPacket p, double age) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean first = age < 1;
        double R = Math.max(0.3, p.r);
        switch ((int) p.h) {
            case 0 -> {   // a tendril: ichor flicked off it as it lashes
                if (age > 4) return;
                Vec3 d = p.u.subtract(p.c);
                for (int i = 0; i < 2; i++) ichor(p.c.add(d.scale(r.nextDouble())), rnd(r).scale(0.08).add(0, 0.05, 0), r, r.nextInt(10, 16));
            }
            case 1 -> {   // torn open: ichor sprayed out, bone flecks, a puff of dark
                if (!first) return;
                for (int i = 0; i < (int) (10 + 10 * R); i++) ichor(p.c, rnd(r).scale(r.nextDouble(0.1, 0.3) * Math.sqrt(R)).add(0, 0.12, 0), r, r.nextInt(12, 22));
                for (int i = 0; i < (int) (3 + 3 * R); i++) boneChip(p.c, rnd(r).scale(0.2).add(0, 0.2, 0), r);
                DarkSmoke.smoke(p.c, new Vec3(0, 0.02, 0), (float) (0.4 * R), 16);
            }
            case 2 -> {   // a spine in flight: chalky bone dust behind it; splinters where it lands
                Vec3 ax = p.u.subtract(p.c);
                double fly = Math.max(1, p.life - 2), k = Math.min(1, age / fly);
                Vec3 head = p.c.add(ax.scale(k));
                if (k < 1) { chalk(head, ax.normalize().scale(-0.02), 0.2F, 12); return; }
                if (age > fly + 1) return;
                Vec3 d = ax.lengthSqr() > 1e-4 ? ax.normalize() : Vec3.ZERO;
                for (int i = 0; i < 8; i++) boneChip(head, rnd(r).scale(0.15).subtract(d.scale(0.12)).add(0, 0.12, 0), r);
                chalk(head, Vec3.ZERO, 0.4F, 16);
            }
            case 3 -> {   // the ground breaking open: dust in a ring, grit thrown up
                if (!first) return;
                for (int i = 0; i < 16; i++) {
                    double a = i * TAU / 16;
                    Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a));
                    DarkSmoke.dust(p.c.add(o.scale(R * r.nextDouble(0.3, 1))).add(0, 0.15, 0), o.scale(0.1 + R * 0.04).add(0, 0.05, 0), (float) (0.5 + R * 0.1), r.nextInt(20, 34));
                }
                for (int i = 0; i < (int) (6 + R * 3); i++) DarkSmoke.chip(p.c.add(rnd(r).multiply(R, 0, R)), new Vec3(r.nextDouble(-0.15, 0.15), r.nextDouble(0.3, 0.55), r.nextDouble(-0.15, 0.15)), 0.1F, 22, 0.3F, 0.26F, 0.22F);
                for (int i = 0; i < (int) (4 + R * 2); i++) ichor(p.c.add(rnd(r).multiply(R, 0, R)).add(0, 0.2, 0), new Vec3(0, r.nextDouble(0.15, 0.3), 0), r, 16);
            }
            case 4 -> {   // a cut: red streaks across it, a fleck of ichor
                if (!first || p.d == null) return;
                Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : new Vec3(0, 0, 1), side = d.cross(new Vec3(0, 1, 0));
                if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
                side = side.normalize();
                for (int i = 0; i < 10; i++) {
                    double u = r.nextDouble(-1, 1);
                    Vec3 at = p.c.add(side.scale(u * R)).add(0, -u * R * 0.5, 0);
                    DarkSmoke.streakTinted(at, side.scale(0.35).add(d.scale(0.2)), 0.05F, r.nextInt(5, 8), 1F, 0.2F, 0.2F);
                }
                for (int i = 0; i < 8; i++) ichor(p.c, rnd(r).scale(0.15).add(d.scale(0.12)).add(0, 0.08, 0), r, 14);
            }
            case 5 -> {   // a crushing blow: dust thrown out in a ring, stone chips, smoke rolling out low
                if (!first) return;
                int N = (int) Math.min(36, 12 + R * 5);
                for (int i = 0; i < N; i++) {
                    double a = i * TAU / N;
                    Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a));
                    DarkSmoke.dust(p.c.add(o.scale(0.4)).add(0, 0.15, 0), o.scale(0.2 + R * 0.05).add(0, 0.03, 0), (float) (0.6 + R * 0.08), r.nextInt(20, 32));
                    if (i % 3 == 0) DarkSmoke.greySmoke(p.c.add(o.scale(R * 0.5)).add(0, 0.2, 0), o.scale(0.08).add(0, 0.02, 0), 0.7F, 30, 0.45F);
                }
                for (int i = 0; i < (int) (8 + R * 3); i++) DarkSmoke.chip(p.c.add(rnd(r).multiply(1, 0, 1).scale(R * 0.4)).add(0, 0.2, 0), new Vec3(r.nextDouble(-0.25, 0.25), r.nextDouble(0.3, 0.65), r.nextDouble(-0.25, 0.25)), 0.11F, 24, 0.3F, 0.27F, 0.23F);
            }
            case 6 -> {   // the Frenzy: steam off the body, ichor dripping
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null) return;
                Vec3 c = e.position();
                double h = e.getBbHeight();
                if (r.nextInt(2) == 0) DarkSmoke.greySmoke(c.add(r.nextDouble(-0.3, 0.3), r.nextDouble(0.4, h), r.nextDouble(-0.3, 0.3)), new Vec3(0, 0.05, 0), 0.3F, 18, 0.95F);
                if (r.nextInt(3) == 0) ichor(c.add(r.nextDouble(-0.3, 0.3), r.nextDouble(0.3, h * 0.8), r.nextDouble(-0.3, 0.3)), new Vec3(0, -0.02, 0), r, 14);
            }
            case 7 -> {   // the Spine Launcher firing: bone dust out of the barrel
                if (!first) return;
                Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : Vec3.ZERO;
                for (int i = 0; i < 4; i++) chalk(p.c.add(d.scale(0.2)), d.scale(r.nextDouble(0.05, 0.12)).add(rnd(r).scale(0.02)), 0.18F, 12);
                for (int i = 0; i < 3; i++) boneChip(p.c, d.scale(0.2).add(rnd(r).scale(0.08)), r);
            }
            case 8 -> {   // the Bulwark struck: sparks and bone flecks
                if (!first) return;
                for (int i = 0; i < 10; i++) DarkSmoke.spark(p.c, rnd(r).scale(r.nextDouble(0.15, 0.35)), 0.04F, r.nextInt(5, 9));
                for (int i = 0; i < 4; i++) boneChip(p.c, rnd(r).scale(0.15).add(0, 0.15, 0), r);
            }
            default -> {}
        }
    }

    // ================================================================== the Hunger Blade
    private static float[] col(int path) { return switch (path) { case 1 -> BONE; case 2 -> CRYSTAL; case 3 -> SHADOW; case 4 -> FLAME; default -> CRIMSON; }; }

    /** A bite: two jaws of light - teeth and all - snapping shut on c in four ticks, then fading. */
    private static void jaws(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        if (p.d == null) return;
        Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : new Vec3(0, 0, 1);
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        side = side.normalize();
        double R = Math.max(0.4, p.r), close = Math.min(1, age / 4.0);
        float a = (float) Mth.clamp((p.life - age) / 4.0, 0, 1);
        float[] c = col((int) p.a0);
        for (int jaw = -1; jaw <= 1; jaw += 2) {
            double gap = (1 - close) * R * 0.7 + 0.05;
            Vec3 prev = null;
            int N = 12;
            for (int i = 0; i <= N; i++) {
                double u = i / (double) N, s = (u - 0.5) * 2;
                double curve = (1 - s * s) * R * 0.35;
                Vec3 q = p.c.add(side.scale(s * R)).add(0, jaw * (gap + curve), 0).subtract(d.scale((1 - s * s) * R * 0.3));
                if (prev != null) {
                    GravityFxClient.gseg(m, cam, prev, q, 0.09, a * 0.9F, a * 0.9F, c);
                    VectorFxClient.sseg(vc, m, n, cam, prev, q, 0.04, a, a, ICHOR);
                }
                if (i % 2 == 1 && i < N) {   // a tooth
                    Vec3 tip = q.add(0, -jaw * R * 0.28, 0).add(d.scale(0.05));
                    VectorFxClient.sseg(vc, m, n, cam, q, tip, 0.05, a, a * 0.6F, BONE);
                }
                prev = q;
            }
        }
    }

    private static void emitHunger(Minecraft mc, FxPacket p, double age) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean first = age < 1;
        int path = (int) p.a0;
        switch ((int) p.h) {
            case 0 -> {   // the blade drawn (or sheathed): smoke out of the book, embers, the path's own stuff spiralling into the hand
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null || age > p.life - 2) return;
                Vec3 hand = hand(e), d = e.getLookAngle();
                double k = p.r;
                if (r.nextInt(2) == 0) DarkSmoke.smoke(hand.add(rnd(r).scale(0.2)), new Vec3(0, 0.03, 0), (float) (0.35 * k), 16);
                for (int i = 0; i < 2; i++) {
                    double q = age * 0.9 + i * Math.PI;
                    Vec3 at = hand.add(Math.cos(q) * 0.45 * (1 - age / p.life), Math.sin(q) * 0.45 * (1 - age / p.life), 0).add(d.scale(0.1));
                    pathMote(at, hand.subtract(at).scale(0.15), path, r);
                }
            }
            case 1 -> {   // a bite: ichor and the path's own stuff sprayed out of it
                if (!first) return;
                Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : Vec3.ZERO;
                double R = Math.max(0.4, p.r);
                for (int i = 0; i < (int) (10 + 10 * R); i++) DarkSmoke.beadTinted(p.c, rnd(r).scale(r.nextDouble(0.1, 0.3)).add(d.scale(0.15)).add(0, 0.1, 0), 0.06F, r.nextInt(10, 18), ICHOR[0] + 0.3F, ICHOR[1], ICHOR[2]);
                for (int i = 0; i < 6; i++) pathMote(p.c.add(rnd(r).scale(0.3 * R)), rnd(r).scale(0.12), path, r);
            }
            case 2 -> {   // what was eaten, drawn into the blade
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null) return;
                Vec3 to = hand(e);
                double k = Math.min(1, age / p.life);
                for (int i = 0; i < 2; i++) {
                    Vec3 at = p.c.lerp(to, k * r.nextDouble(0.6, 1)).add(rnd(r).scale(0.2 * (1 - k)));
                    float[] c = col(path);
                    DarkSmoke.streakTinted(at, to.subtract(at).normalize().scale(0.25), 0.05F, 6, c[0], c[1], c[2]);
                }
            }
            case 3 -> {   // a burst in the path's own stuff
                if (!first) return;
                double R = Math.max(0.5, p.r);
                Vec3 d = p.d != null && p.d.lengthSqr() > 1e-4 ? p.d.normalize() : Vec3.ZERO;
                int N = (int) (12 + R * 8);
                for (int i = 0; i < N; i++) {
                    Vec3 v = rnd(r).scale(r.nextDouble(0.1, 0.3) * Math.sqrt(R)).add(d.scale(0.1)).add(0, 0.08, 0);
                    switch (path) {
                        case 1 -> boneChip(p.c, v.add(0, 0.15, 0), r);
                        case 2 -> DarkSmoke.streakTinted(p.c, v.scale(1.6), 0.05F, r.nextInt(6, 10), CRYSTAL[0], CRYSTAL[1], CRYSTAL[2]);
                        case 3 -> { if (i % 2 == 0) DarkSmoke.smoke(p.c.add(v.scale(3)), v.scale(0.3), (float) (0.4 + R * 0.15), r.nextInt(20, 30)); }
                        case 4 -> { if (i % 2 == 0) DarkSmoke.flame(p.c.add(v.scale(2)), v.scale(0.4).add(0, 0.04, 0), (float) (0.3 + R * 0.1), r.nextInt(14, 22)); else DarkSmoke.emberSpark(p.c, v.scale(1.5), 0.05F, r.nextInt(12, 22)); }
                        default -> DarkSmoke.beadTinted(p.c, v, 0.06F, r.nextInt(10, 18), 0.72F, 0.04F, 0.08F);
                    }
                }
            }
            case 4 -> {   // the blade's hunger on the hand: starved it drips, hungry it twitches and hazes, fed it rests
                Entity e = mc.level.getEntity((int) p.v.x);
                if (!(e instanceof LivingEntity le) || le.getMainHandItem().isEmpty()) return;
                if (e == mc.player && mc.options.getCameraType().isFirstPerson()) return;
                Vec3 h = hand(e).add(0, 0.25, 0);
                switch (path) {
                    case 0 -> { if (r.nextInt(3) == 0) DarkSmoke.beadTinted(h.add(rnd(r).scale(0.2)), new Vec3(0, -0.02, 0), 0.05F, 14, 0.6F, 0.03F, 0.06F); }
                    case 1 -> {
                        if (r.nextInt(3) == 0) DarkSmoke.spark(h.add(rnd(r).scale(0.25)), rnd(r).scale(0.06), 0.03F, 4);
                        if (r.nextInt(4) == 0) DarkSmoke.streakTinted(h.add(rnd(r).scale(0.3)), new Vec3(0, 0.03, 0), 0.04F, 10, 0.9F, 0.15F, 0.2F);
                    }
                    default -> { if (r.nextInt(6) == 0) pathMote(h.add(rnd(r).scale(0.3)), new Vec3(0, 0.02, 0), (int) p.r, r); }
                }
            }
            case 5 -> {   // a thrown blade: dark wisps behind it
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null) return;
                Vec3 v = e.getDeltaMovement();
                DarkSmoke.smoke(e.position().add(0, 0.2, 0), v.scale(-0.1), 0.25F, 12);
                pathMote(e.position().add(rnd(r).scale(0.2)), v.scale(-0.1), path, r);
            }
            default -> {}
        }
    }

    /** A mote of the path's own stuff. */
    private static void pathMote(Vec3 at, Vec3 vel, int path, ThreadLocalRandom r) {
        switch (path) {
            case 1 -> DarkSmoke.chip(at, vel, 0.05F, 12, BONE[0], BONE[1], BONE[2]);
            case 2 -> DarkSmoke.streakTinted(at, vel.add(0, 0.01, 0), 0.04F, 8, CRYSTAL[0], CRYSTAL[1], CRYSTAL[2]);
            case 3 -> DarkSmoke.mote(at, vel, 0.06F, 18);
            case 4 -> DarkSmoke.emberSpark(at, vel, 0.04F, r.nextInt(10, 18));
            default -> DarkSmoke.beadTinted(at, vel, 0.05F, 12, 0.85F, 0.08F, 0.12F);
        }
    }

    /** Where a living thing's sword hand is, near enough. */
    private static Vec3 hand(Entity e) {
        float yaw = (e instanceof LivingEntity le ? le.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), rt = new Vec3(-fwd.z, 0, fwd.x);
        return e.position().add(0, e.getBbHeight() * 0.45, 0).add(rt.scale(-0.38)).add(fwd.scale(0.4));
    }
}
