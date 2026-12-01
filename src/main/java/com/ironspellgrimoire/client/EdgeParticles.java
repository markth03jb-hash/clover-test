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
            default -> {}
        }
    }
}
