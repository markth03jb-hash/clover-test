package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The Slash Grimoire (server/SlashFx, FxPacket shape 110): green edge with a white-hot core. A line hangs in the air for
 * a heartbeat and then splits - its two halves drifting apart and fading, with green sparks and a fine red mist along
 * it. Crescents with ghost arcs behind them, an X that opens on a foe, a ball of countless cuts, a giant X drawn and torn,
 * glowing scars that burst, the Carnival's flickering cuts and afterimages, and darts of afterimage between foes.
 */
public final class SlashFxClient {
    private SlashFxClient() {}

    private static final class L {
        final FxPacket p;
        final double born;
        L(FxPacket p, double born) { this.p = p; this.born = born; }
    }
    private static final List<L> LIVE = new ArrayList<>();
    private static long lastEmit = Long.MIN_VALUE;
    private static final double TAU = Math.PI * 2;
    static final float[] GREEN = {0.4F, 1F, 0.55F}, PALE = {0.85F, 1F, 0.88F}, WHITE = {1F, 1F, 1F}, BLOOD = {0.95F, 0.1F, 0.14F};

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
            double a = age + pt;
            switch ((int) p.h) {
                case 0 -> edge(m, cam, p.c, p.u, p.sweep, a, p.life, Math.max(0.3, p.r));
                case 1 -> crescent(m, cam, p, a);
                case 2 -> cross(m, cam, p, a);
                case 3 -> sphere(m, cam, p, a, now);
                case 4 -> bigCross(m, cam, p, a);
                case 5 -> scar(m, cam, mc, p, a, pt);
                case 6 -> carnival(m, cam, mc, p, a, now, pt);
                case 7 -> dart(m, cam, p, a);
                default -> {}
            }
            if (emit) emit(mc, p, age);
        }
    }

    // ================================================================== drawn
    /** A line of edge: it hangs (a white core in green, flickering brighter), then splits - the halves drift apart and fade. */
    static void edge(Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, double hold, double age, double life, double w) {
        Vec3 ax = b.subtract(a);
        if (ax.lengthSqr() < 1e-6) return;
        if (age < hold) {
            double grow = Math.min(1, age / 1.5);
            Vec3 e = a.add(ax.scale(grow));
            float f = (float) (0.55 + 0.35 * Math.sin(age * 3));
            GravityFxClient.gseg(m, cam, a, e, 0.06 * w, f * 0.8F, f * 0.8F, GREEN);
            GravityFxClient.gseg(m, cam, a, e, 0.015 * w, 1F, 1F, WHITE);
            return;
        }
        double k = Math.min(1, (age - hold) / (life - hold));
        float al = (float) Math.pow(1 - k, 1.4);
        Vec3 side = ax.cross(cam.subtract(a.add(ax.scale(0.5))));
        if (side.lengthSqr() < 1e-8) side = new Vec3(0, 1, 0);
        side = side.normalize().scale(0.05 + 0.35 * k);
        double flare = age - hold < 1.5 ? 1.8 : 1;
        GravityFxClient.gseg(m, cam, a.add(side), b.add(side), 0.08 * w * flare, al, al * 0.6F, GREEN);
        GravityFxClient.gseg(m, cam, a.subtract(side), b.subtract(side), 0.08 * w * flare, al * 0.6F, al, GREEN);
        GravityFxClient.gseg(m, cam, a.add(side.scale(0.5)), b.add(side.scale(0.5)), 0.02 * w, al, al, WHITE);
        GravityFxClient.gseg(m, cam, a.subtract(side.scale(0.5)), b.subtract(side.scale(0.5)), 0.02 * w, al, al, WHITE);
    }

    /** A crescent flying: a bright arc of edge and three ghost arcs behind it. */
    private static void crescent(Matrix4f m, Vec3 cam, FxPacket p, double age) {
        Vec3 d = p.d.normalize(), rt = p.u.lengthSqr() > 1e-4 ? p.u.normalize() : new Vec3(1, 0, 0);
        double R = Math.max(0.5, p.r);
        float fade = (float) Mth.clamp((p.life - age) / 3.0, 0, 1);
        for (int g = 0; g < 4; g++) {
            double back = g * 0.9;
            Vec3 c = p.c.add(d.scale(Math.max(0, age * p.speed - back)));
            float al = fade * (g == 0 ? 1F : 0.45F / g);
            Vec3 prev = null;
            int N = 14;
            for (int i = 0; i <= N; i++) {
                double s = (i / (double) N - 0.5) * 2;
                Vec3 q = c.add(rt.scale(s * R)).subtract(d.scale((1 - s * s) * R * -0.45 + R * 0.2));
                if (prev != null) {
                    double taper = 1 - Math.abs(s) * 0.85;
                    GravityFxClient.gseg(m, cam, prev, q, 0.22 * taper, al, al, GREEN);
                    if (g == 0) GravityFxClient.gseg(m, cam, prev, q, 0.05 * taper, al, al, WHITE);
                }
                prev = q;
            }
        }
    }

    /** An X on a foe: faint while it waits, then it opens - bright, wide, and gone. */
    private static void cross(Matrix4f m, Vec3 cam, FxPacket p, double age) {
        Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : new Vec3(0, 0, 1);
        Vec3 rt = new Vec3(-d.z, 0, d.x).normalize(), up = new Vec3(0, 1, 0);
        double R = Math.max(0.4, p.r);
        Vec3 a1 = rt.add(up).normalize().scale(R), a2 = rt.subtract(up).normalize().scale(R);
        Vec3 c = p.c.subtract(d.scale(0.4));
        if (age < p.sweep) {
            float f = (float) (0.25 + 0.15 * Math.sin(age * 4));
            GravityFxClient.gseg(m, cam, c.subtract(a1), c.add(a1), 0.04, f, f, GREEN);
            GravityFxClient.gseg(m, cam, c.subtract(a2), c.add(a2), 0.04, f, f, GREEN);
            return;
        }
        edge(m, cam, c.subtract(a1), c.add(a1), 0, age - p.sweep, p.life - p.sweep, 2.2);
        edge(m, cam, c.subtract(a2), c.add(a2), 0, age - p.sweep, p.life - p.sweep, 2.2);
    }

    /** A ball of countless cuts: new chords through it every two ticks, each splitting as it goes. */
    private static void sphere(Matrix4f m, Vec3 cam, FxPacket p, double age, double now) {
        double R = Math.max(0.5, p.r);
        float fade = (float) Mth.clamp((p.life - age) / 4.0, 0, 1);
        long tick = (long) age;
        for (long g = Math.max(0, tick - 2); g <= tick; g++) {
            double ga = age - g;
            for (int k = 0; k < 7; k++) {
                double h1 = FxBase.h2(p.id + (int) g, k, 1), h2 = FxBase.h2(p.id + (int) g, k, 2), h3 = FxBase.h2(p.id + (int) g, k, 3), h4 = FxBase.h2(p.id + (int) g, k, 4);
                Vec3 u = dir(h1, h2), v = dir(h3, h4);
                Vec3 a = p.c.add(u.scale(R * 0.95)), b = p.c.add(v.scale(R * 0.95));
                edge(m, cam, a, b, 0.5, ga, 3, 0.9 * fade);
            }
        }
        GravityFxClient.gglow(m, cam, p.c, R * 0.8, 0.12F * fade, GREEN);
    }

    private static Vec3 dir(double h1, double h2) {
        double th = h1 * TAU, ph = Math.acos(2 * h2 - 1);
        return new Vec3(Math.sin(ph) * Math.cos(th), Math.cos(ph), Math.sin(ph) * Math.sin(th));
    }

    /** A giant X drawn in the air: the first stroke, then the second, slowly - then it tears outward. */
    private static void bigCross(Matrix4f m, Vec3 cam, FxPacket p, double age) {
        Vec3 d = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : new Vec3(0, 0, 1);
        Vec3 rt = new Vec3(-d.z, 0, d.x).normalize(), up = new Vec3(0, 1, 0);
        double R = Math.max(1, p.r), ch = Math.max(1, p.sweep);
        Vec3 a1 = rt.add(up).normalize().scale(R), a2 = rt.scale(-1).add(up).normalize().scale(R);
        if (age < ch) {
            double k1 = Mth.clamp(age / (ch * 0.5), 0, 1), k2 = Mth.clamp((age - ch * 0.5) / (ch * 0.5), 0, 1);
            Vec3 s1 = p.c.subtract(a1), s2 = p.c.subtract(a2);
            GravityFxClient.gseg(m, cam, s1, s1.add(a1.scale(2 * k1)), 0.12, 0.9F, 0.9F, GREEN);
            GravityFxClient.gseg(m, cam, s1, s1.add(a1.scale(2 * k1)), 0.03, 1F, 1F, WHITE);
            if (k2 > 0) {
                GravityFxClient.gseg(m, cam, s2, s2.add(a2.scale(2 * k2)), 0.12, 0.9F, 0.9F, GREEN);
                GravityFxClient.gseg(m, cam, s2, s2.add(a2.scale(2 * k2)), 0.03, 1F, 1F, WHITE);
            }
            return;
        }
        double t = age - ch, k = t / (p.life - ch);
        Vec3 push = d.scale(t * 1.1);
        edge(m, cam, p.c.subtract(a1.scale(1 + k)).add(push), p.c.add(a1.scale(1 + k)).add(push), 0, t, p.life - ch, 4);
        edge(m, cam, p.c.subtract(a2.scale(1 + k)).add(push), p.c.add(a2.scale(1 + k)).add(push), 0, t, p.life - ch, 4);
        float al = (float) Math.pow(1 - k, 1.5);
        GravityFxClient.ring(m, cam, p.c.add(push), d, R * (0.6 + 1.4 * k), 0.12, GREEN, al * 0.7F);
    }

    /** A scar on a foe: a thin glowing line across it that pulses faster and faster, then bursts open. */
    private static void scar(Matrix4f m, Vec3 cam, Minecraft mc, FxPacket p, double age, float pt) {
        Entity e = mc.level.getEntity((int) p.v.x);
        if (e == null) return;
        Vec3 base = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        double h = Math.max(0.6, p.r), w = e.getBbWidth() * 0.7;
        Vec3 c = base.add(0, h * 0.55, 0);
        Vec3 face = cam.subtract(c).multiply(1, 0, 1);
        face = face.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : face.normalize();
        Vec3 rt = new Vec3(-face.z, 0, face.x);
        Vec3 a = c.add(rt.scale(-w)).add(0, h * 0.18, 0).add(face.scale(w * 0.6)), b = c.add(rt.scale(w)).add(0, -h * 0.18, 0).add(face.scale(w * 0.6));
        if (age < p.sweep) {
            double rate = 0.25 + 0.9 * age / p.sweep;
            float f = (float) (0.4 + 0.45 * Math.max(0, Math.sin(age * rate * 3)));
            GravityFxClient.gseg(m, cam, a, b, 0.07, f, f, BLOOD);
            GravityFxClient.gseg(m, cam, a, b, 0.018, f, f, PALE);
            return;
        }
        edge(m, cam, a, b, 0, age - p.sweep, p.life - p.sweep, 2.0);
    }

    /** The Carnival: hair-thin cuts flickering round the player, a few new ones every few ticks. */
    private static void carnival(Matrix4f m, Vec3 cam, Minecraft mc, FxPacket p, double age, double now, float pt) {
        Entity e = mc.level.getEntity((int) p.v.x);
        if (e == null || e == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        Vec3 base = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ())).add(0, 1, 0);
        long slot = (long) (age / 3);
        for (long g = Math.max(0, slot - 1); g <= slot; g++) {
            double ga = age - g * 3;
            for (int k = 0; k < 3; k++) {
                double h1 = FxBase.h2(p.id + (int) g, k, 5), h2 = FxBase.h2(p.id + (int) g, k, 6), h3 = FxBase.h2(p.id + (int) g, k, 7);
                double q = h1 * TAU, rr = 1.2 + h2 * 0.8;
                Vec3 c = base.add(Math.cos(q) * rr, (h3 - 0.5) * 1.6, Math.sin(q) * rr);
                Vec3 along = new Vec3(Math.cos(q + 1.4), h2 - 0.5, Math.sin(q + 1.4)).normalize().scale(0.7);
                edge(m, cam, c.subtract(along), c.add(along), 1, ga, 6, 0.7);
            }
        }
    }

    /** A dart: a long smear of afterimage between two places, fading from the start. */
    private static void dart(Matrix4f m, Vec3 cam, FxPacket p, double age) {
        float al = (float) Mth.clamp(1 - age / p.life, 0, 1);
        GravityFxClient.gseg(m, cam, p.c, p.u, 0.35, al * 0.15F, al * 0.5F, GREEN);
        GravityFxClient.gseg(m, cam, p.c, p.u, 0.06, al * 0.3F, al, PALE);
    }

    // ================================================================== the living layer: green sparks, red mist, afterimages
    private static Vec3 rnd(ThreadLocalRandom r) { return new Vec3(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)).normalize(); }
    private static void spark(Vec3 at, Vec3 vel, ThreadLocalRandom r) { DarkSmoke.streakTinted(at, vel, 0.035F, r.nextInt(4, 8), GREEN[0], GREEN[1], GREEN[2]); }
    private static void mist(Vec3 at, Vec3 vel, ThreadLocalRandom r) { DarkSmoke.beadTinted(at, vel, (float) r.nextDouble(0.03, 0.06), r.nextInt(10, 18), 0.8F, 0.06F, 0.1F); }

    /** Where a line splits: sparks thrown off it, a fine red mist along it. */
    private static void split(Vec3 a, Vec3 b, double w, ThreadLocalRandom r) {
        Vec3 ax = b.subtract(a);
        int N = (int) Math.min(30, 4 + ax.length() * 1.5 * w);
        for (int i = 0; i < N; i++) {
            Vec3 at = a.add(ax.scale(r.nextDouble()));
            spark(at, rnd(r).scale(r.nextDouble(0.1, 0.3)), r);
            if (i % 2 == 0) mist(at, rnd(r).scale(0.06).add(0, 0.04, 0), r);
        }
    }

    private static void emit(Minecraft mc, FxPacket p, double age) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        long t = (long) age;
        switch ((int) p.h) {
            case 0 -> { if (t == p.sweep && p.u != null) split(p.c, p.u, Math.max(0.3, p.r), r); }
            case 1 -> {   // a crescent: sparks off its tips
                Vec3 d = p.d.normalize(), rt = p.u.lengthSqr() > 1e-4 ? p.u.normalize() : new Vec3(1, 0, 0);
                Vec3 c = p.c.add(d.scale(age * p.speed));
                for (int s = -1; s <= 1; s += 2) spark(c.add(rt.scale(s * p.r)).subtract(d.scale(p.r * 0.2)), d.scale(-0.2).add(rnd(r).scale(0.08)), r);
                if (r.nextInt(2) == 0) DarkSmoke.dust(new Vec3(c.x, c.y - 1.2, c.z), d.scale(0.1).add(0, 0.03, 0), 0.4F, 14);
            }
            case 2 -> {   // an X opening
                if (t != p.sweep) return;
                for (int i = 0; i < 18; i++) { spark(p.c, rnd(r).scale(r.nextDouble(0.15, 0.4)), r); mist(p.c, rnd(r).scale(0.12).add(0, 0.06, 0), r); }
            }
            case 3 -> {   // the ball of cuts: sparks out of it all the while
                for (int i = 0; i < 4; i++) spark(p.c.add(rnd(r).scale(p.r * r.nextDouble(0.3, 1))), rnd(r).scale(0.2), r);
                if (r.nextInt(2) == 0) mist(p.c.add(rnd(r).scale(p.r * 0.6)), rnd(r).scale(0.05), r);
            }
            case 4 -> {   // the giant X tearing: sparks, mist and dust thrown forward
                if (t != p.sweep) return;
                Vec3 d = p.d.normalize();
                for (int i = 0; i < 50; i++) {
                    Vec3 at = p.c.add(rnd(r).scale(p.r * r.nextDouble()));
                    spark(at, d.scale(r.nextDouble(0.3, 0.8)).add(rnd(r).scale(0.15)), r);
                    if (i % 3 == 0) mist(at, d.scale(0.2).add(rnd(r).scale(0.1)), r);
                }
                for (int i = 0; i < 12; i++) { Vec3 o = rnd(r).multiply(1, 0, 1); DarkSmoke.dust(p.c.add(0, -1.3, 0).add(o.scale(p.r)), d.scale(0.25).add(o.scale(0.1)).add(0, 0.04, 0), 0.8F, r.nextInt(18, 28)); }
            }
            case 5 -> {   // a scar bursting
                if (t != p.sweep) return;
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null) return;
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
                for (int i = 0; i < 22; i++) mist(c, rnd(r).scale(r.nextDouble(0.1, 0.3)).add(0, 0.1, 0), r);
                for (int i = 0; i < 10; i++) spark(c, rnd(r).scale(0.3), r);
            }
            case 6 -> {   // the Carnival: green afterimage streaks behind you as you move
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null) return;
                Vec3 v = e.getDeltaMovement().multiply(1, 0, 1);
                if (v.lengthSqr() > 0.004) for (int i = 0; i < 3; i++) DarkSmoke.streakTinted(e.position().add(0, r.nextDouble(0.2, 1.8), 0).add(rnd(r).scale(0.25)), v.scale(-0.5), 0.05F, 8, PALE[0], PALE[1], PALE[2]);
            }
            case 7 -> {   // a dart: dust kicked at both ends, sparks along it
                if (age >= 1 || p.u == null) return;
                Vec3 ax = p.u.subtract(p.c);
                for (int i = 0; i < 10; i++) spark(p.c.add(ax.scale(r.nextDouble())), ax.normalize().scale(0.3).add(rnd(r).scale(0.05)), r);
                for (int i = 0; i < 6; i++) { Vec3 o = rnd(r).multiply(1, 0, 1); DarkSmoke.dust(p.c.add(0, -0.9, 0).add(o.scale(0.3)), o.scale(0.12).add(0, 0.03, 0), 0.5F, 16); }
            }
            default -> {}
        }
    }
}
