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
 * The living layer of the two oldest grimoires (server/EdgeTrees.fx, FxPacket shape 106): particles with their own
 * motion, like the Wind Grimoire's, and for the Dark Grimoire a tear in the air that seals itself shut.
 * <ul>
 *   <li>Black Grimoire: 0 flakes of anti-magic - black, torn, a red glint - peeling off what was cut; 1 a heavy slam -
 *       stone, dust and black flakes thrown up in a ring; 2 a dash's trail of black flakes and dust; 3 magic burning
 *       away to grey ash; 4 a line of black flakes where a blade passed.</li>
 *   <li>Dark Grimoire: 10 a tear in the air - a black split, violet at its lips, smoke curling off it - that seals
 *       itself shut; 11 black smoke wrapped round a body, dripping; 12 a burst of the void - dark grit and violet
 *       streaks; 13 the dark pressing down - black flakes falling, dust pushed out along the ground; 14 a pull inward -
 *       streaks and smoke spiralling into a point.</li>
 * </ul>
 * c = where, u = a second point (or a direction), r = size, v.x = a body it follows (or -1).
 */
public final class EdgeParticles {
    private EdgeParticles() {}

    private static final double TAU = Math.PI * 2;
    static final float[] VOIDC = {0.01F, 0.0F, 0.03F}, VIOLET = {0.55F, 0.2F, 0.95F}, LIP = {0.85F, 0.7F, 1.0F};

    private static final class L {
        FxPacket p;
        double born;
        L(FxPacket p, double born) { this.p = p; this.born = born; }
    }

    private static final List<L> LIVE = new ArrayList<>();
    private static long lastEmit = Long.MIN_VALUE;

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (LIVE.size() > 200) LIVE.remove(0);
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
            if ((int) l.p.h == 10) tear(vc, m, n, cam, l.p, age);
            if ((int) l.p.h == 20) storm(m, cam, l.p, age + pt);
            if (emit) emit(mc, l.p, age);
        }
    }

    /** A tear in the air: opens in a tick, gapes, and seals itself shut from the ends inward. */
    private static void tear(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        Vec3 a = p.c, b = p.u, ab = b.subtract(a);
        double len = ab.length();
        if (len < 1e-3) return;
        Vec3 f = ab.scale(1 / len), view = a.add(ab.scale(0.5)).subtract(cam).normalize(), side = f.cross(view).normalize();
        double open = Math.min(1, age / 2), shut = Mth.clamp((p.life - age) / (p.life * 0.6), 0, 1);
        int N = 14;
        Vec3 pl = null, pr = null;
        double s = a.x * 3.1 + a.z * 1.7;
        for (int i = 0; i <= N; i++) {
            double u = i / (double) N;
            double w = Math.sin(Math.PI * u) * 0.22 * p.r * open * shut * (0.8 + 0.4 * hash(s + i));
            Vec3 c = a.add(ab.scale(u)).add(side.scale((hash(s + i * 3) - 0.5) * 0.08));
            Vec3 L = c.add(side.scale(w)), R = c.subtract(side.scale(w));
            if (pl != null) {
                FxBase.quad(vc, m, n, cam, pl, L, R, pr, VOIDC, 0.95F, 0.95F, 0.95F, 0.95F);
                FxBase.quad(vc, m, n, cam, pr, R, L, pl, VOIDC, 0.95F, 0.95F, 0.95F, 0.95F);
                float al = (float) (shut * 0.9);
                GravityFxClient.gseg(m, cam, pl, L, 0.03, al, al, VIOLET);
                GravityFxClient.gseg(m, cam, pr, R, 0.03, al, al, VIOLET);
                GravityFxClient.gseg(m, cam, pl, L, 0.01, al, al, LIP);
                GravityFxClient.gseg(m, cam, pr, R, 0.01, al, al, LIP);
            }
            pl = L; pr = R;
        }
    }

    static final float[] GALE = {0.82F, 0.97F, 0.92F}, GALE_DEEP = {0.35F, 0.85F, 0.75F}, WHITE = {1F, 1F, 1F};

    /** The Wind Grimoire's Spirit Storm (server/WindFx): one great storm driven straight out of the hands - streams of
     *  wind spiralling round a core of light, widening as they go, its head boring forward; then it spins in place. */
    private static void storm(Matrix4f m, Vec3 cam, FxPacket p, double age) {
        Vec3 o = p.c, ax = p.u.subtract(p.c);
        double L = ax.length();
        if (L < 1e-3) return;
        Vec3 d = ax.scale(1 / L);
        Vec3 e1 = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), e2 = d.cross(e1).normalize();
        double reach = Math.max(1, p.a0), front = Math.min(L, L * age / reach), R = p.r;
        float fade = (float) Mth.clamp((p.life - age) / 8, 0, 1);
        // the core: a bright shaft of wind and light
        GravityFxClient.gseg(m, cam, o, o.add(d.scale(front)), R * 0.35, fade * 0.35F, fade * 0.5F, GALE_DEEP);
        GravityFxClient.gseg(m, cam, o, o.add(d.scale(front)), R * 0.12, fade * 0.7F, fade * 0.9F, WHITE);
        // the spiral: six streams wound round it, turning
        int K = 6, N = 30;
        for (int k = 0; k < K; k++) {
            Vec3[] pts = new Vec3[N];
            double[] w = new double[N];
            float[] al = new float[N];
            for (int i = 0; i < N; i++) {
                double u = i / (N - 1.0), sAlong = u * front, rr = R * (0.45 + 0.55 * sAlong / L) * (0.85 + 0.15 * Math.sin(age * 0.5 + k));
                double ang = k * Math.PI * 2 / K + sAlong * 0.9 - age * 0.75;
                pts[i] = o.add(d.scale(sAlong)).add(e1.scale(Math.cos(ang) * rr)).add(e2.scale(Math.sin(ang) * rr));
                w[i] = 0.12 + 0.18 * u;
                al[i] = fade * (float) (0.25 + 0.55 * u) * (k % 2 == 0 ? 1F : 0.7F);
            }
            GravityFxClient.gstrip(m, cam, pts, w, al, k % 2 == 0 ? GALE : WHITE);
        }
        // the head: a ring of wind boring forward
        Vec3 head = o.add(d.scale(front));
        GravityFxClient.ring(m, cam, head, d, R * 1.05, 0.25, GALE, fade * 0.8F);
        GravityFxClient.ring(m, cam, head.subtract(d.scale(0.8)), d, R * 0.8, 0.18, WHITE, fade * 0.6F);
        GravityFxClient.gglow(m, cam, head, R * 0.6, fade * 0.5F, GALE);
    }

    private static double hash(double x) { double s = Math.sin(x * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); }

    private static Vec3 rnd(ThreadLocalRandom r) { return new Vec3(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)).normalize(); }

    private static void emit(Minecraft mc, FxPacket p, double age) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean first = age < 1;
        double R = Math.max(0.3, p.r);
        Vec3 c = p.c;
        if ((int) p.v.x >= 0) { Entity e = mc.level.getEntity((int) p.v.x); if (e != null) c = e.position(); }
        switch ((int) p.h) {
            case 0 -> {   // anti-magic flakes peeling off what was cut
                if (!first) return;
                Vec3 d = p.u.lengthSqr() > 1e-4 ? p.u.normalize() : Vec3.ZERO;
                for (int i = 0; i < 10; i++) DarkSmoke.chip(c.add(rnd(r).scale(R * 0.4)), d.scale(0.12).add(rnd(r).scale(0.12)).add(0, 0.1, 0), (float) r.nextDouble(0.05, 0.11), r.nextInt(16, 28), 0.03F, 0.02F, 0.03F);
                for (int i = 0; i < 4; i++) DarkSmoke.chip(c.add(rnd(r).scale(R * 0.3)), rnd(r).scale(0.15).add(0, 0.1, 0), 0.04F, 12, 0.8F, 0.05F, 0.06F);
                DarkSmoke.smoke(c, d.scale(0.04).add(0, 0.02, 0), (float) (R * 0.6), 18);
            }
            case 1 -> {   // a heavy slam: stone, dust and flakes in a ring
                if (!first) return;
                for (int i = 0; i < 20; i++) { double a = i * TAU / 20; Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); DarkSmoke.dust(c.add(o.scale(R * 0.4)).add(0, 0.15, 0), o.scale(0.3 + R * 0.06).add(0, 0.03, 0), (float) (0.4 + R * 0.12), r.nextInt(20, 30)); }
                for (int i = 0; i < 18; i++) { Vec3 v = rnd(r); DarkSmoke.chip(c.add(v.x * R * 0.4, 0.2, v.z * R * 0.4), new Vec3(v.x * 0.25, r.nextDouble(0.3, 0.7), v.z * 0.25), (float) r.nextDouble(0.07, 0.14), r.nextInt(16, 26), 0.3F, 0.27F, 0.24F); }
                for (int i = 0; i < 12; i++) { Vec3 v = rnd(r); DarkSmoke.chip(c.add(0, 0.4, 0), new Vec3(v.x * 0.3, r.nextDouble(0.2, 0.5), v.z * 0.3), 0.07F, r.nextInt(18, 28), 0.03F, 0.02F, 0.03F); }
            }
            case 2 -> {   // a dash's trail
                if (age > 8) return;
                for (int i = 0; i < 4; i++) {
                    Vec3 at = c.add(p.u.subtract(c).scale(r.nextDouble())).add(rnd(r).scale(0.4));
                    DarkSmoke.chip(at, rnd(r).scale(0.05).add(0, 0.04, 0), 0.06F, r.nextInt(14, 24), 0.03F, 0.02F, 0.03F);
                    if (r.nextInt(2) == 0) DarkSmoke.dust(new Vec3(at.x, c.y - 0.9, at.z), new Vec3(0, 0.03, 0), 0.4F, 18);
                }
            }
            case 3 -> {   // magic burning away to grey ash
                if (age > Math.min(6, p.life)) return;
                for (int i = 0; i < 4; i++) {
                    Vec3 at = c.add(rnd(r).scale(R * 0.6));
                    DarkSmoke.greySmoke(at, new Vec3(0, 0.04, 0), (float) (0.3 + R * 0.1), r.nextInt(18, 28), 0.55F);
                    DarkSmoke.chip(at, rnd(r).scale(0.06).add(0, 0.05, 0), 0.04F, r.nextInt(16, 24), 0.45F, 0.45F, 0.47F);
                }
            }
            case 4 -> {   // a line of black flakes where the blade passed
                if (!first) return;
                for (int i = 0; i < 14; i++) DarkSmoke.chip(c.add(p.u.subtract(c).scale(r.nextDouble())), rnd(r).scale(0.06).add(0, 0.02, 0), (float) r.nextDouble(0.05, 0.09), r.nextInt(16, 26), 0.03F, 0.02F, 0.03F);
            }
            case 10 -> {   // smoke curling off the tear while it's open
                if (age > p.life * 0.7) return;
                for (int i = 0; i < 2; i++) {
                    Vec3 at = c.add(p.u.subtract(c).scale(r.nextDouble()));
                    DarkSmoke.smoke(at, rnd(r).scale(0.02).add(0, 0.02, 0), 0.35F, r.nextInt(16, 24));
                    if (r.nextInt(2) == 0) DarkSmoke.streakTinted(at, rnd(r).scale(0.05), 0.03F, 10, 0.6F, 0.3F, 1F);
                }
            }
            case 11 -> {   // smoke wrapped round a body, dripping
                double a = age * 0.6 + r.nextDouble(TAU), h = r.nextDouble(0, 1.9);
                Vec3 at = c.add(Math.cos(a) * R * 0.7, h, Math.sin(a) * R * 0.7);
                DarkSmoke.smoke(at, new Vec3(-Math.sin(a) * 0.05, 0.01, Math.cos(a) * 0.05), (float) (0.3 + R * 0.15), r.nextInt(16, 26));
                if (r.nextInt(3) == 0) DarkSmoke.chip(at, new Vec3(0, -0.02, 0), 0.04F, 20, 0.02F, 0.01F, 0.04F);
            }
            case 12 -> {   // a burst of the void
                if (!first) return;
                for (int i = 0; i < 9; i++) DarkSmoke.chip(c.add(rnd(r).scale(R * 0.3)), rnd(r).scale(0.15).add(0, 0.06, 0), (float) r.nextDouble(0.05, 0.09), r.nextInt(14, 22), 0.02F, 0.01F, 0.05F);
                for (int i = 0; i < 6; i++) DarkSmoke.streakTinted(c, rnd(r).scale(0.25), 0.04F, 8, 0.6F, 0.25F, 1F);
                DarkSmoke.smoke(c, new Vec3(0, 0.02, 0), (float) (R * 0.7), 20);
            }
            case 13 -> {   // the dark pressing down
                if (age > p.life - 4) return;
                for (int i = 0; i < 3; i++) {
                    double a = r.nextDouble(TAU), rr = r.nextDouble(R);
                    DarkSmoke.chip(c.add(Math.cos(a) * rr, 3 + r.nextDouble(2), Math.sin(a) * rr), new Vec3(0, -0.08, 0), 0.06F, 30, 0.02F, 0.01F, 0.04F);
                }
                if (first) for (int i = 0; i < 18; i++) { double a = i * TAU / 18; Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); DarkSmoke.dust(c.add(o.scale(R * 0.3)).add(0, 0.1, 0), o.scale(0.35).add(0, 0.02, 0), 0.6F, r.nextInt(20, 30)); }
                if (r.nextInt(3) == 0) DarkSmoke.smoke(c.add(rnd(r).scale(R * 0.8)).add(0, 0.2, 0), new Vec3(0, -0.01, 0), (float) (R * 0.2), 24);
            }
            case 14 -> {   // a pull inward
                for (int i = 0; i < 3; i++) {
                    double a = r.nextDouble(TAU), rr = R * r.nextDouble(0.6, 1.2);
                    Vec3 at = c.add(Math.cos(a) * rr, r.nextDouble(-0.6, 0.6) * R * 0.4, Math.sin(a) * rr);
                    Vec3 in = c.subtract(at).normalize().scale(0.25).add(new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.1));
                    DarkSmoke.streakTinted(at, in, 0.045F, 10, 0.5F, 0.2F, 0.9F);
                    if (r.nextInt(2) == 0) DarkSmoke.smoke(at, in.scale(0.4), 0.4F, 14);
                }
            }
            case 21 -> {   // a gust carrying you: wind streaming past, behind
                if (age > Math.min(10, p.life)) return;
                Vec3 d = p.u.lengthSqr() > 1e-4 ? p.u.normalize() : new Vec3(0, 1, 0);
                for (int i = 0; i < 4; i++) DarkSmoke.streakTinted(c.add(0, 1, 0).add(rnd(r).scale(0.7)), d.scale(-0.35).add(rnd(r).scale(0.05)), 0.05F, r.nextInt(6, 10), 0.85F, 1F, 0.95F);
                if (first) for (int i = 0; i < 10; i++) { double a = i * TAU / 10; DarkSmoke.dust(c.add(Math.cos(a) * 0.6, 0.1, Math.sin(a) * 0.6), new Vec3(Math.cos(a), 0.05, Math.sin(a)).scale(0.25), 0.5F, 16); }
            }
            case 22 -> {   // a burst of wind outward
                if (!first) return;
                int N = (int) Math.min(40, 10 + R * 4);
                for (int i = 0; i < N; i++) {
                    double a = i * TAU / N;
                    Vec3 o = new Vec3(Math.cos(a), r.nextDouble(-0.1, 0.25), Math.sin(a));
                    DarkSmoke.streakTinted(c.add(o.scale(0.4)), o.scale(0.25 + R * 0.06), 0.06F, r.nextInt(8, 14), 0.85F, 1F, 0.95F);
                    if (i % 3 == 0) DarkSmoke.dust(new Vec3(c.x, c.y - 0.9, c.z).add(o.scale(0.5)), o.scale(0.2 + R * 0.03), 0.5F, 18);
                }
            }
            case 23 -> {   // a shelter of wind wound round you
                for (int i = 0; i < 2; i++) {
                    double a = age * 0.7 + i * Math.PI + r.nextDouble(0.4), h = r.nextDouble(0.1, 2);
                    Vec3 at = c.add(Math.cos(a) * R, h, Math.sin(a) * R);
                    DarkSmoke.streakTinted(at, new Vec3(-Math.sin(a), 0.03, Math.cos(a)).scale(0.3), 0.05F, 8, 0.85F, 1F, 0.95F);
                }
            }
            case 30 -> {   // Afterimage (Overdrive): a crimson ghost where you stood; struck, it shatters
                if (p.life <= 12) {
                    if (!first) return;
                    for (int i = 0; i < 24; i++) DarkSmoke.beadTinted(c.add(rnd(r).scale(0.4)).add(0, r.nextDouble(-0.8, 0.8), 0), rnd(r).scale(r.nextDouble(0.1, 0.3)), 0.06F, r.nextInt(10, 18), 1F, 0.15F, 0.2F);
                    return;
                }
                if (((long) age) % 3 != 0) return;
                for (int i = 0; i < 3; i++) DarkSmoke.streakTinted(c.add(r.nextDouble(-0.25, 0.25), r.nextDouble(-0.9, 0.8), r.nextDouble(-0.25, 0.25)), new Vec3(0, 0.02, 0), 0.05F, 10, 1F, 0.2F, 0.25F);
            }
            case 31 -> {   // Sheathe (Overdrive): red streaks left hanging as you spring back
                if (age > Math.min(10, p.life)) return;
                Vec3 d = p.u.lengthSqr() > 1e-4 ? p.u.normalize() : new Vec3(0, 0, 1);
                for (int i = 0; i < 3; i++) DarkSmoke.streakTinted(c.add(0, 1, 0).add(rnd(r).scale(0.5)), d.scale(-0.25), 0.05F, r.nextInt(6, 10), 1F, 0.2F, 0.25F);
            }
            case 32 -> {   // Pulse Sense: a foe's heart beating over it - a red bead, twice, every second
                long a = (long) age % 20;
                if (a != 0 && a != 5) return;
                Vec3 top = c.add(0, R + 0.5, 0);
                for (int i = 0; i < 8; i++) { double q = i * TAU / 8; DarkSmoke.beadTinted(top, new Vec3(Math.cos(q) * 0.06, Math.sin(q) * 0.06, 0), 0.07F, 8, 1F, 0.12F, 0.2F); }
            }
            case 33 -> {   // Umbrella (Weather): rain running off a little roof of cloud; a projectile breaking on it
                if (p.life <= 6) {
                    if (!first) return;
                    for (int i = 0; i < 12; i++) DarkSmoke.beadTinted(c, rnd(r).scale(0.2), 0.05F, 10, 0.75F, 0.85F, 1F);
                    return;
                }
                for (int i = 0; i < 2; i++) {
                    double q = r.nextDouble(TAU);
                    Vec3 rim = c.add(Math.cos(q) * R, 2.3, Math.sin(q) * R);
                    DarkSmoke.streakTinted(rim, new Vec3(Math.cos(q) * 0.04, -0.4, Math.sin(q) * 0.04), 0.04F, 6, 0.75F, 0.85F, 1F);
                }
                if (((long) age) % 4 == 0) DarkSmoke.greySmoke(c.add(r.nextDouble(-0.6, 0.6), 2.5, r.nextDouble(-0.6, 0.6)), new Vec3(0, 0.005, 0), 0.7F, 14, 0.9F);
            }
            case 34 -> {   // a change of sky (Weather): motes in the colour of the new forecast
                if (age > 8) return;
                int f = (int) p.u.x;
                float[][] col = {{1F, 0.85F, 0.3F}, {0.6F, 0.75F, 1F}, {1F, 0.95F, 0.5F}, {0.9F, 0.97F, 1F}, {0.8F, 1F, 0.9F}, {0.8F, 0.82F, 0.86F}};
                float[] k = col[Math.max(0, Math.min(5, f))];
                for (int i = 0; i < 6; i++) {
                    double q = r.nextDouble(TAU), rr = r.nextDouble(0.4, R);
                    DarkSmoke.beadTinted(c.add(Math.cos(q) * rr, r.nextDouble(0.2, 2), Math.sin(q) * rr), new Vec3(0, r.nextDouble(0.02, 0.06), 0), 0.05F, r.nextInt(14, 22), k[0], k[1], k[2]);
                }
            }
            case 24 -> {   // sunlight: golden motes rising round you
                for (int i = 0; i < 2; i++) {
                    double a = r.nextDouble(TAU), rr = r.nextDouble(0.3, R);
                    DarkSmoke.emberSpark(c.add(Math.cos(a) * rr, r.nextDouble(0, 1.6), Math.sin(a) * rr), new Vec3(0, r.nextDouble(0.03, 0.08), 0), 0.04F, r.nextInt(16, 26));
                }
            }
            case 20 -> {   // Spirit Storm: wind streaming along the spiral, grit and dust torn up beneath it
                Vec3 ax = p.u.subtract(p.c);
                double L = ax.length();
                if (L < 1e-3 || age > p.life - 6) return;
                Vec3 d = ax.scale(1 / L);
                double front = Math.min(L, L * age / Math.max(1, p.a0));
                for (int i = 0; i < 5; i++) {
                    double sAlong = r.nextDouble() * front;
                    Vec3 at = p.c.add(d.scale(sAlong)).add(rnd(r).scale(R * (0.4 + 0.6 * sAlong / L)));
                    DarkSmoke.streakTinted(at, d.scale(0.5).add(rnd(r).scale(0.15)), 0.06F, r.nextInt(6, 10), 0.85F, 1F, 0.95F);
                }
                if (r.nextInt(2) == 0) {
                    Vec3 at = p.c.add(d.scale(r.nextDouble() * front));
                    DarkSmoke.dust(new Vec3(at.x, at.y - R, at.z), d.scale(0.2).add(0, 0.05, 0), 0.6F, 18);
                }
            }
            default -> {}
        }
    }
}
