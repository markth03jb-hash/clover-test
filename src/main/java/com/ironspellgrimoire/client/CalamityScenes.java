package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Ill Omen's calamities, played out: each of the twenty accidents is a little scene that really happens to its target
 * - something materialises, falls, rolls or swings, and the blow lands when it strikes (server/OmenFx IMPACT).
 * <ul>
 *   <li>0 Falling Weight: a burning rock falls out of the sky, trailing fire and smoke, and smashes into the ground;</li>
 *   <li>1 Stumble: black hands claw up out of the ground at its ankles; 2 Stray Shard: a black glass shard flies in;</li>
 *   <li>3 Slip: a slick of ink spreads under it and it skids; 4 Tangled Feet: ink vines coil up its legs;</li>
 *   <li>5 Fumble: its weapon - a spectral blade - spins out of its hands and clatters down; 6 Loose Strap: plates of
 *       its armour pop off and fall; 7 Wrong Turn: a signpost springs up, pointing the wrong way;</li>
 *   <li>8 Rebound: its own blow, a pale arc, swings round and comes back into it; 9 Collision: a crash where two meet;</li>
 *   <li>10 Ricochet: a shard bursting off it; 11 Needles: a black cloud gathers and it rains needles;</li>
 *   <li>12 Bad Landing: a stone slab slams down on it; 13 Last Straw: a single golden straw drifts down onto it;</li>
 *   <li>14 Tolling Bell: a bronze bell hangs over it and swings, tolling twice; 15 Ill Wind: a gust you can see;</li>
 *   <li>16 Toppling Row: standing stones topple onto it one after another; 17 Jinx: a black cat crosses its path;</li>
 *   <li>18 Cracked Luck: a golden horseshoe over it cracks in two; 19 Snowball: a ball of ink and grit rolls in, growing.</li>
 * </ul>
 * FxPacket shape 101 kind 20: a0 = the calamity, c = its feet, v.x = its id, d = away from the caster, u = a second
 * point (where the shard comes from, the one it collides with), r = its height, a1 = a seed.
 */
final class CalamityScenes {
    private CalamityScenes() {}

    private static final double TAU = Math.PI * 2;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    static final float[] ROCK = {0.2F, 0.17F, 0.16F}, LAVA = {1.0F, 0.42F, 0.08F}, BRONZE = {0.74F, 0.52F, 0.22F}, WOOD = {0.46F, 0.31F, 0.17F},
            IRON = {0.5F, 0.52F, 0.56F}, GOLD = {1.0F, 0.8F, 0.3F}, STONE = {0.5F, 0.49F, 0.47F}, CLOUD = {0.12F, 0.12F, 0.16F},
            INK = OmenFxClient.INK, BLUE = OmenFxClient.BLUE, PALE = OmenFxClient.PALE, GLASS = {0.06F, 0.07F, 0.12F}, WHITE = {1F, 1F, 1F};

    /** Ticks after the sign until the thing strikes (the server holds the blow back as long). */
    static final int[] IMPACT = {8, 4, 4, 8, 6, 3, 3, 6, 4, 5, 3, 6, 4, 6, 0, 2, 6, 4, 6, 8};

    private static double hash(double x) { double s = Math.sin(x * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); }

    /** Where its feet are now (it moves; the scene follows), else where they were. */
    private static Vec3 feet(Minecraft mc, FxPacket p, float pt) {
        Entity e = (int) p.v.x >= 0 ? mc.level.getEntity((int) p.v.x) : null;
        if (e == null || !e.isAlive()) return p.c;
        return new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
    }

    private static Vec3 rot(Vec3 v, Vec3 axis, double a) {   // Rodrigues
        Vec3 k = axis.normalize();
        double c = Math.cos(a), s = Math.sin(a);
        return v.scale(c).add(k.cross(v).scale(s)).add(k.scale(k.dot(v) * (1 - c)));
    }

    /** A solid box at c with half-axes X, Y, Z (any orientation), lit from above: top brightest, sides duller. */
    static void box(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 c, Vec3 X, Vec3 Y, Vec3 Z, float[] base, float al) {
        if (al <= 0.01F) return;
        Vec3[][] faces = {
                {c.add(Y).subtract(X).subtract(Z), c.add(Y).add(X).subtract(Z), c.add(Y).add(X).add(Z), c.add(Y).subtract(X).add(Z)},
                {c.subtract(Y).subtract(X).add(Z), c.subtract(Y).add(X).add(Z), c.subtract(Y).add(X).subtract(Z), c.subtract(Y).subtract(X).subtract(Z)},
                {c.add(X).subtract(Y).subtract(Z), c.add(X).subtract(Y).add(Z), c.add(X).add(Y).add(Z), c.add(X).add(Y).subtract(Z)},
                {c.subtract(X).subtract(Y).add(Z), c.subtract(X).subtract(Y).subtract(Z), c.subtract(X).add(Y).subtract(Z), c.subtract(X).add(Y).add(Z)},
                {c.add(Z).subtract(X).subtract(Y), c.add(Z).add(X).subtract(Y), c.add(Z).add(X).add(Y), c.add(Z).subtract(X).add(Y)},
                {c.subtract(Z).add(X).subtract(Y), c.subtract(Z).subtract(X).subtract(Y), c.subtract(Z).subtract(X).add(Y), c.subtract(Z).add(X).add(Y)}};
        float[] shade = {1F, 0.5F, 0.8F, 0.72F, 0.76F, 0.68F};
        for (int f = 0; f < 6; f++) {
            float sh = shade[f] * (Y.y >= 0 ? 1 : 1);
            float[] col = {base[0] * sh, base[1] * sh, base[2] * sh};
            Vec3[] q = faces[f];
            FxBase.quad(vc, m, n, cam, q[0], q[1], q[2], q[3], col, al, al, al, al);
            FxBase.quad(vc, m, n, cam, q[3], q[2], q[1], q[0], col, al, al, al, al);
        }
    }

    /** An axis-tilted box: size (w, h, d), turned by yaw then tipped by pitch about its own x and roll about z. */
    static void box(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 c, double w, double h, double d, double yaw, double pitch, double roll, float[] col, float al) {
        Vec3 X = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), Z = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), Y = UP;
        Y = rot(Y, X, pitch); Z = rot(Z, X, pitch);
        X = rot(X, Z, roll); Y = rot(Y, Z, roll);
        box(vc, m, n, cam, c, X.scale(w / 2), Y.scale(h / 2), Z.scale(d / 2), col, al);
    }

    /** A rough rock: a few boxes jumbled together, its cracks glowing when hot. */
    private static void rock(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 c, double s, double spin, double seed, float heat, float al) {
        for (int i = 0; i < 4; i++) {
            Vec3 o = new Vec3(hash(seed + i) - 0.5, hash(seed + i * 3) - 0.5, hash(seed + i * 7) - 0.5).scale(s * 0.5);
            double k = s * (0.55 + 0.35 * hash(seed + i * 11));
            box(vc, m, n, cam, c.add(o), k, k * 0.85, k, spin + i * 1.1, spin * 0.7 + i, i * 0.6, ROCK, al);
        }
        if (heat > 0) {
            GravityFxClient.gglow(m, cam, c, s * 0.9, al * heat * 0.9F, LAVA);
            GravityFxClient.gglow(m, cam, c, s * 0.4, al * heat, GOLD);
        }
    }

    /** A bell: a flared frustum of bronze, open at the mouth, its clapper swinging. */
    private static void bell(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 top, Vec3 axis, double s, float al) {
        int N = 14;
        double[] rr = {0.18, 0.32, 0.4, 0.46, 0.62};
        double[] hh = {0, 0.12, 0.38, 0.66, 0.9};
        Vec3 a = axis.normalize();
        Vec3[] f = {a.cross(Math.abs(a.y) > 0.9 ? new Vec3(1, 0, 0) : UP).normalize(), null};
        f[1] = a.cross(f[0]).normalize();
        for (int L = 0; L + 1 < rr.length; L++) {
            for (int i = 0; i < N; i++) {
                double a0 = i * TAU / N, a1 = (i + 1) * TAU / N;
                Vec3 p00 = top.add(a.scale(-hh[L] * s)).add(f[0].scale(Math.cos(a0) * rr[L] * s)).add(f[1].scale(Math.sin(a0) * rr[L] * s));
                Vec3 p01 = top.add(a.scale(-hh[L] * s)).add(f[0].scale(Math.cos(a1) * rr[L] * s)).add(f[1].scale(Math.sin(a1) * rr[L] * s));
                Vec3 p10 = top.add(a.scale(-hh[L + 1] * s)).add(f[0].scale(Math.cos(a0) * rr[L + 1] * s)).add(f[1].scale(Math.sin(a0) * rr[L + 1] * s));
                Vec3 p11 = top.add(a.scale(-hh[L + 1] * s)).add(f[0].scale(Math.cos(a1) * rr[L + 1] * s)).add(f[1].scale(Math.sin(a1) * rr[L + 1] * s));
                float sh = (float) (0.65 + 0.35 * Math.max(0, Math.cos(a0 - 0.8)));
                float[] col = {BRONZE[0] * sh, BRONZE[1] * sh, BRONZE[2] * sh};
                FxBase.quad(vc, m, n, cam, p00, p01, p11, p10, col, al, al, al, al);
                FxBase.quad(vc, m, n, cam, p10, p11, p01, p00, col, al, al, al, al);
            }
        }
        box(vc, m, n, cam, top.add(a.scale(0.06 * s)), f[0].scale(0.08 * s), a.scale(0.1 * s), f[1].scale(0.08 * s), BRONZE, al);   // the crown
        Vec3 clap = top.add(a.scale(-0.85 * s));
        box(vc, m, n, cam, clap, f[0].scale(0.07 * s), a.scale(0.07 * s), f[1].scale(0.07 * s), IRON, al);
    }

    // ================================================================== drawing
    static void draw(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Minecraft mc, FxPacket p, double age, double t, float pt) {
        int k = (int) p.a0;
        Vec3 g = feet(mc, p, pt);
        double H = p.r > 0 ? p.r : 1.8, T = IMPACT[Mth.clamp(k, 0, 19)];
        Vec3 d = p.d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(p.d.x, 0, p.d.z).normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        float fadeIn = (float) Mth.clamp(age / 3, 0, 1), fadeOut = (float) Mth.clamp((p.life - age) / 6, 0, 1), a = fadeIn * fadeOut;
        double s = p.a1;
        switch (k) {
            case 0 -> {   // Falling Weight: a burning rock out of the sky
                double q = Math.min(1, age / T);
                Vec3 sky = g.add(d.scale(-4)).add(0, 16, 0), hit = g.add(0, 0.5, 0);
                if (q < 1) {
                    Vec3 at = sky.add(hit.subtract(sky).scale(q * q));
                    rock(vc, m, n, cam, at, 1.1, age * 0.5, s, 1F, fadeIn);
                    Vec3 back = hit.subtract(sky).normalize().scale(-1);
                    GravityFxClient.gseg(m, cam, at, at.add(back.scale(4 * q + 1)), 0.5, 0.9F, 0, LAVA);
                    GravityFxClient.gseg(m, cam, at, at.add(back.scale(2.5 * q + 0.6)), 0.2, 1F, 0, GOLD);
                } else {   // smashed into the ground: the broken rock, cooling
                    double after = age - T;
                    float cool = (float) Mth.clamp(1 - after / 20, 0, 1);
                    for (int i = 0; i < 5; i++) {
                        double an = s + i * TAU / 5;
                        Vec3 c = g.add(Math.cos(an) * 0.6, 0.18, Math.sin(an) * 0.6);
                        box(vc, m, n, cam, c, 0.45, 0.35, 0.4, an, 0.4 * hash(s + i), 0.3, ROCK, a);
                    }
                    OmenFxClient.blob(vc, m, n, cam, g.add(0, 0.03, 0), 1.7, 1.7, s, s, INK, a * 0.7F);
                    GravityFxClient.gglow(m, cam, g.add(0, 0.3, 0), 1.2, a * cool * 0.8F, LAVA);
                    if (after < 8) GravityFxClient.ring(m, cam, g.add(0, 0.08, 0), UP, 0.8 + after * 0.45, 0.25, LAVA, (float) (1 - after / 8));
                }
            }
            case 1 -> {   // Stumble: hands out of the ground at its ankles
                double rise = FxBase.smooth(Math.min(1, age / T)), sink = Mth.clamp((age - p.life + 8) / 8, 0, 1);
                double up = rise * (1 - sink);
                for (int i = 0; i < 3; i++) {
                    double an = s + i * TAU / 3;
                    Vec3 root = g.add(Math.cos(an) * 0.55, 0.02, Math.sin(an) * 0.55);
                    Vec3 wrist = root.add(0, 0.7 * up, 0).add(new Vec3(-Math.cos(an), 0, -Math.sin(an)).scale(0.3 * up));
                    OmenFxClient.sseg(vc, m, n, cam, root, wrist, 0.14, a, a, INK);
                    for (int f = -2; f <= 2; f++) {   // fingers curling in
                        Vec3 dir = rot(new Vec3(-Math.cos(an), 0.6, -Math.sin(an)).normalize(), UP, f * 0.35);
                        Vec3 tip = wrist.add(dir.scale(0.28 * up)).add(0, -0.08 * up, 0);
                        OmenFxClient.sseg(vc, m, n, cam, wrist, tip, 0.045, a, a, INK);
                    }
                    OmenFxClient.blob(vc, m, n, cam, root.add(0, 0.01, 0), 0.3, 0.3, an, s + i, INK, a * 0.9F);
                }
            }
            case 2, 10 -> {   // a black glass shard flying in (Ricochet: off its shoulder) and bursting
                Vec3 to = g.add(0, H * 0.6, 0);
                Vec3 from = k == 2 && p.u.lengthSqr() > 0 ? p.u : to.add(side.scale(3)).add(0, 1.5, 0);
                double q = Math.min(1, age / T);
                if (q < 1) {
                    Vec3 at = from.add(to.subtract(from).scale(q)), dir = to.subtract(from).normalize();
                    Vec3 X = dir.scale(0.45), Y = dir.cross(UP).normalize().scale(0.07), Z = dir.cross(Y).normalize().scale(0.03);
                    box(vc, m, n, cam, at, X, rot(Y, dir, age * 0.8), rot(Z, dir, age * 0.8), GLASS, fadeIn);
                    GravityFxClient.gseg(m, cam, at.subtract(dir.scale(1.2)), at, 0.06, 0, 0.8F, PALE);
                } else if (age - T < 5) GravityFxClient.gglow(m, cam, to, 0.8 * (1 - (age - T) / 5), (float) (1 - (age - T) / 5), PALE);
            }
            case 3 -> {   // Slip: a slick of ink spreading, a skid mark along it
                double sp = FxBase.smooth(Math.min(1, age / 4));
                Vec3 c0 = p.c.add(d.scale(1.2)).add(0, 0.03, 0);
                OmenFxClient.blob(vc, m, n, cam, c0, 1.9 * sp, 0.8 * sp, Math.atan2(d.z, d.x), s, INK, a * 0.92F);
                GravityFxClient.ring(m, cam, c0.add(0, 0.01, 0), UP, 0.5 * sp, 0.04, PALE, a * 0.5F);   // its wet shine
                if (age < 10) OmenFxClient.sseg(vc, m, n, cam, p.c.add(0, 0.05, 0), g.add(0, 0.05, 0), 0.25, a * 0.7F, a * 0.7F, GLASS);
            }
            case 4 -> {   // Tangled Feet: ink vines coiling up its legs
                double grow = FxBase.smooth(Math.min(1, age / T));
                for (int v = 0; v < 3; v++) {
                    Vec3 prev = null;
                    for (int i = 0; i <= 14; i++) {
                        double u = i / 14.0 * grow, an = s + v * TAU / 3 + u * 9;
                        Vec3 pt0 = g.add(Math.cos(an) * 0.38, u * H * 0.55, Math.sin(an) * 0.38);
                        if (prev != null) OmenFxClient.sseg(vc, m, n, cam, prev, pt0, 0.07 * (1 - u * 0.5), a, a, INK);
                        prev = pt0;
                    }
                }
                OmenFxClient.blob(vc, m, n, cam, g.add(0, 0.03, 0), 0.7 * grow, 0.7 * grow, s, s, INK, a * 0.8F);
            }
            case 5 -> {   // Fumble: a spectral blade spins out of its hands and clatters down
                double q = Math.min(1, age / 16.0);
                Vec3 hand = p.c.add(side.scale(0.4)).add(0, H * 0.55, 0);
                Vec3 at = hand.add(side.scale(1.6 * q)).add(0, 2.2 * q - 2.9 * q * q, 0);
                if (at.y < p.c.y + 0.1) at = new Vec3(at.x, p.c.y + 0.1, at.z);
                double spin = q < 1 ? age * 0.9 : 16 * 0.9;
                Vec3 ax = rot(d, side, spin);
                box(vc, m, n, cam, at, ax.scale(0.55), side.scale(0.02), ax.cross(side).normalize().scale(0.07), IRON, a * 0.85F);
                box(vc, m, n, cam, at.subtract(ax.scale(0.62)), ax.scale(0.12), side.scale(0.04), ax.cross(side).normalize().scale(0.18), WOOD, a * 0.85F);
                GravityFxClient.gseg(m, cam, at.subtract(ax.scale(0.5)), at.add(ax.scale(0.55)), 0.04, a * 0.6F, a * 0.6F, PALE);
            }
            case 6 -> {   // Loose Strap: plates of its armour pop off and fall
                for (int i = 0; i < 4; i++) {
                    double an = s + i * TAU / 4, q = Math.min(1, Math.max(0, age - i) / 14.0);
                    Vec3 out = new Vec3(Math.cos(an), 0, Math.sin(an));
                    Vec3 at = g.add(0, H * (0.45 + 0.12 * i), 0).add(out.scale(0.3 + 1.2 * q)).add(0, 1.0 * q - 2.0 * q * q * H * 0.6, 0);
                    if (at.y < p.c.y + 0.06) at = new Vec3(at.x, p.c.y + 0.06, at.z);
                    box(vc, m, n, cam, at, 0.45, 0.05, 0.32, an, q * 4, q * 2, IRON, a);
                    if (q < 0.4) OmenFxClient.sseg(vc, m, n, cam, at, at.add(out.scale(-0.4)).add(0, 0.2, 0), 0.03, a, 0, WOOD);   // the snapped strap
                }
            }
            case 7 -> {   // Wrong Turn: a signpost springs up, its arrow pointing away
                double up = FxBase.smooth(Math.min(1, age / T));
                Vec3 base = p.c.add(d.scale(-1.2)).add(side.scale(0.8));
                box(vc, m, n, cam, base.add(0, 1.0 * up, 0), 0.12, 2.0 * up, 0.12, Math.atan2(d.z, d.x), 0, 0, WOOD, a);
                Vec3 board = base.add(0, 1.7 * up, 0).add(d.scale(0.45));
                box(vc, m, n, cam, board, d.scale(0.5), UP.scale(0.17 * up), side.scale(0.04), WOOD, a);
                Vec3 tip = board.add(d.scale(0.5));
                OmenFxClient.sseg(vc, m, n, cam, tip.add(0, 0.25 * up, 0), tip.add(d.scale(0.3)), 0.08, a, a, WOOD);
                OmenFxClient.sseg(vc, m, n, cam, tip.add(0, -0.25 * up, 0), tip.add(d.scale(0.3)), 0.08, a, a, WOOD);
                OmenFxClient.sseg(vc, m, n, cam, board.subtract(d.scale(0.3)).add(side.scale(-0.05)), board.add(d.scale(0.3)).add(side.scale(-0.05)), 0.03, a, a, INK);
            }
            case 8 -> {   // Rebound: its own blow - a pale arc - swings round and comes back into it
                double q = Math.min(1, age / T);
                Vec3 c = g.add(0, H * 0.6, 0);
                int N = 16;
                Vec3[] pts = new Vec3[N];
                double[] w = new double[N];
                float[] al = new float[N];
                for (int i = 0; i < N; i++) {
                    double u = i / (N - 1.0), an = Math.PI * (1.3 * (1 - q) + u * 0.9 * q + u * 0.5);
                    pts[i] = c.add(d.scale(Math.cos(an) * 1.6 * (1 - q * 0.8))).add(side.scale(Math.sin(an) * 1.6 * (1 - q * 0.8))).add(0, 0.3 * Math.sin(u * Math.PI), 0);
                    w[i] = 0.2 * Math.sin(u * Math.PI);
                    al[i] = a * (float) u;
                }
                GravityFxClient.gstrip(m, cam, pts, w, al, PALE);
                if (q >= 1 && age - T < 5) GravityFxClient.gglow(m, cam, c, 1.0, (float) (1 - (age - T) / 5), BLUE);
            }
            case 9 -> {   // Collision: where the two meet, a crash
                Vec3 hit = p.u.lengthSqr() > 0 ? p.u : g.add(0, H * 0.5, 0);
                if (age >= T && age - T < 8) {
                    double q = (age - T) / 8;
                    GravityFxClient.ring(m, cam, hit, side, 0.4 + q * 1.8, 0.12, PALE, (float) (1 - q));
                    for (int i = 0; i < 8; i++) {
                        Vec3 dir = rot(UP, side, i * TAU / 8);
                        GravityFxClient.gseg(m, cam, hit.add(dir.scale(0.3 + q)), hit.add(dir.scale(0.8 + q * 1.6)), 0.05, (float) (1 - q), 0, WHITE);
                    }
                }
            }
            case 11 -> {   // Needles: a black cloud gathering over it (the needles themselves are kind 5)
                double gather = FxBase.smooth(Math.min(1, age / 5));
                Vec3 c = g.add(0, H + 3.2, 0);
                for (int i = 0; i < 9; i++) {
                    double an = s + i * 2.39, rr = 1.6 * Math.sqrt((i + 0.5) / 9) * gather;
                    Vec3 pc = c.add(Math.cos(an) * rr, Math.sin(i * 1.7 + t * 0.05) * 0.15, Math.sin(an) * rr);
                    FuseFxClient.puff(vc, m, n, cam, pc, (0.7 + 0.3 * hash(s + i)) * gather, CLOUD, a * 0.95F, a * 0.7F, s + i);
                }
            }
            case 12 -> {   // Bad Landing: a stone slab slams down on it
                double q = Math.min(1, age / T);
                Vec3 at = g.add(0, H + 4 * (1 - q * q), 0);
                if (q >= 1) at = g.add(0, H + 0.15 * Math.max(0, 1 - (age - T) / 3), 0);
                box(vc, m, n, cam, at, 1.4, 0.35, 1.4, s, 0, 0, STONE, a);
                if (q >= 1 && age - T < 8) GravityFxClient.ring(m, cam, p.c.add(0, 0.08, 0), UP, 0.6 + (age - T) * 0.3, 0.2, PALE, (float) (1 - (age - T) / 8) * 0.7F);
            }
            case 13 -> {   // Last Straw: one golden straw drifting down onto it
                double q = Math.min(1, age / T);
                double sway = Math.sin(age * 0.7) * 0.5 * (1 - q);
                Vec3 at = g.add(side.scale(sway));
                at = new Vec3(at.x, g.y + H + 0.1 + 3.5 * (1 - q), at.z);
                Vec3 ax = rot(d, UP, s).scale(0.4);
                ax = rot(ax, side, Math.sin(age * 0.6) * 0.3 * (1 - q));
                OmenFxClient.sseg(vc, m, n, cam, at.subtract(ax), at.add(ax), 0.04, a, a, GOLD);
                GravityFxClient.gseg(m, cam, at.subtract(ax), at.add(ax), 0.03, a * 0.5F, a * 0.5F, GOLD);
                if (q >= 1 && age - T < 8) GravityFxClient.ring(m, cam, g.add(0, H * 0.5, 0), UP, 0.3 + (age - T) * 0.25, 0.08, GOLD, (float) (1 - (age - T) / 8));
            }
            case 14 -> {   // Tolling Bell: a bell over its head, swinging - it tolls at once and again 2 s on
                double swing = Math.sin(age * 0.25) * 0.5;
                Vec3 top = g.add(0, H + 2.0, 0);
                Vec3 axis = rot(UP, side, swing);
                OmenFxClient.sseg(vc, m, n, cam, top, top.add(0, 1.6, 0), 0.04, a, a, IRON);   // its chain, up into nothing
                bell(vc, m, n, cam, top, axis, 1.2, a);
                for (double toll : new double[]{0, 40}) {
                    double q = (age - toll) / 10;
                    if (q >= 0 && q < 1) GravityFxClient.ring(m, cam, top.add(axis.scale(-0.9)), axis, 0.6 + q * 3, 0.08, BRONZE, (float) (1 - q));
                }
            }
            case 15 -> {   // Ill Wind: a gust you can see, bending as it throws it
                for (int sIdx = 0; sIdx < 5; sIdx++) {
                    double ph = Mth.clamp((age - sIdx * 1.2) / 10, 0, 1);
                    if (ph <= 0 || ph >= 1) continue;
                    int N = 12;
                    Vec3[] pts = new Vec3[N];
                    double[] w = new double[N];
                    float[] al = new float[N];
                    double y = 0.3 + sIdx * H * 0.22, off = (sIdx - 2) * 0.35;
                    for (int i = 0; i < N; i++) {
                        double u = i / (N - 1.0), along = -4 + 9 * (ph * 1.2 - 0.25 + u * 0.35);
                        pts[i] = g.add(d.scale(along)).add(side.scale(off + Math.sin(along * 0.8 + sIdx) * 0.35)).add(0, y + Math.sin(along * 0.6) * 0.2, 0);
                        w[i] = 0.07 * Math.sin(u * Math.PI);
                        al[i] = a * (float) Math.sin(u * Math.PI) * (float) Math.sin(ph * Math.PI) * 0.8F;
                    }
                    GravityFxClient.gstrip(m, cam, pts, w, al, PALE);
                }
            }
            case 16 -> {   // Toppling Row: standing stones toppling onto it, one after another
                for (int i = 0; i < 3; i++) {
                    double startAt = i * 2, q = FxBase.smooth(Mth.clamp((age - startAt) / 4, 0, 1));
                    double dist = 3.6 - i * 1.1;
                    Vec3 base = p.c.add(d.scale(-dist)).add(side.scale((i - 1) * 0.3));
                    double tip = q * Math.PI / 2 * 0.92;
                    Vec3 upv = rot(UP, side, tip);
                    box(vc, m, n, cam, base.add(upv.scale(1.1)), side.scale(0.45), upv.scale(1.1), upv.cross(side).normalize().scale(0.18), STONE, a);
                }
            }
            case 17 -> {   // Jinx: a black cat walks across its path, looking back at it
                double q = Mth.clamp(age / 24, 0, 1);
                Vec3 at = p.c.add(d.scale(-1.4)).add(side.scale(-2.2 + 4.4 * q)).add(0, 0.25 + Math.abs(Math.sin(age * 0.9)) * 0.03, 0);
                double yaw = Math.atan2(side.z, side.x);
                box(vc, m, n, cam, at, 0.62, 0.24, 0.2, yaw, 0, 0, INK, a);   // body
                Vec3 head = at.add(side.scale(0.38)).add(0, 0.17, 0);
                box(vc, m, n, cam, head, 0.22, 0.2, 0.22, yaw, 0, 0, INK, a);
                OmenFxClient.sseg(vc, m, n, cam, head.add(d.scale(0.06)).add(0, 0.1, 0), head.add(d.scale(0.06)).add(0, 0.22, 0), 0.04, a, a, INK);   // ears
                OmenFxClient.sseg(vc, m, n, cam, head.add(d.scale(-0.06)).add(0, 0.1, 0), head.add(d.scale(-0.06)).add(0, 0.22, 0), 0.04, a, a, INK);
                GravityFxClient.gglow(m, cam, head.add(d.scale(-0.1)).add(side.scale(0.06)).add(0, 0.03, 0), 0.04, a, GOLD);   // an eye on it
                for (int L = 0; L < 4; L++) {   // legs, stepping
                    double ox = (L < 2 ? 0.22 : -0.22), st = Math.sin(age * 0.9 + L * Math.PI / 2) * 0.08;
                    Vec3 hip = at.add(side.scale(ox)).add(d.scale(L % 2 == 0 ? 0.07 : -0.07));
                    OmenFxClient.sseg(vc, m, n, cam, hip, hip.add(side.scale(st)).add(0, -0.24, 0), 0.05, a, a, INK);
                }
                Vec3 prev = at.add(side.scale(-0.3));
                for (int i = 1; i <= 6; i++) {   // the tail, curling up
                    double u = i / 6.0;
                    Vec3 nx = at.add(side.scale(-0.3 - 0.2 * u)).add(0, 0.5 * u * u + 0.05 * Math.sin(age * 0.4 + u * 3), 0);
                    OmenFxClient.sseg(vc, m, n, cam, prev, nx, 0.05, a, a, INK);
                    prev = nx;
                }
            }
            case 18 -> {   // Cracked Luck: a golden horseshoe over it cracks in two and falls
                double q = Math.max(0, (age - T) / 12);
                Vec3 c = g.add(0, H + 0.9, 0);
                Vec3 face = d.scale(-1);
                Vec3 sx = face.cross(UP).normalize();
                for (int half = -1; half <= 1; half += 2) {
                    Vec3 off = sx.scale(half * 0.15 * Math.min(1, q * 3)).add(0, -q * q * 3, 0);
                    Vec3 prev = null;
                    for (int i = 0; i <= 6; i++) {
                        double an = Math.PI * (half < 0 ? i / 12.0 : 0.5 + i / 12.0) - Math.PI * 0.1;
                        Vec3 pt0 = c.add(off).add(sx.scale(Math.cos(an + Math.PI) * 0.45)).add(0, -Math.sin(an) * 0.5 + 0.25, 0);
                        if (prev != null) OmenFxClient.sseg(vc, m, n, cam, prev, pt0, 0.11, a, a, GOLD);
                        prev = pt0;
                    }
                }
                if (age < T) GravityFxClient.gglow(m, cam, c, 0.7, a * 0.4F, GOLD);
                else if (age - T < 4) GravityFxClient.gseg(m, cam, c.add(0, 0.5, 0), c.add(0, -0.2, 0), 0.05, 1F, 1F, WHITE);
            }
            default -> {   // Snowball: a ball of ink and grit rolling in, growing as it comes
                double q = Math.min(1, age / T);
                Vec3 from = p.c.add(d.scale(-6));
                double rad = 0.3 + 0.7 * q;
                Vec3 at = from.add(p.c.subtract(from).scale(q)).add(0, rad, 0);
                if (q >= 1) { rad *= Math.max(0, 1 - (age - T) / 4); }
                if (rad > 0.02) {
                    for (int i = 0; i < 5; i++) {
                        double an = age * 0.4 + i * TAU / 5;
                        Vec3 o = rot(new Vec3(Math.cos(an), Math.sin(an), 0).scale(rad * 0.45), UP, Math.atan2(d.z, d.x));
                        box(vc, m, n, cam, at.add(o), rad * 1.1, rad * 1.1, rad * 1.1, an, an * 0.7, 0, i % 2 == 0 ? INK : ROCK, a);
                    }
                }
            }
        }
    }

    // ================================================================== the living layer
    static void emit(Minecraft mc, FxPacket p, double age) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int k = (int) p.a0;
        Vec3 g = feet(mc, p, 0);
        double H = p.r > 0 ? p.r : 1.8, T = IMPACT[Mth.clamp(k, 0, 19)];
        Vec3 d = p.d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(p.d.x, 0, p.d.z).normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        boolean impact = (int) age == (int) T;
        switch (k) {
            case 0 -> {   // fire and smoke off the falling rock; on impact, a burst of stone, flame and dust
                double q = Math.min(1, age / T);
                Vec3 sky = g.add(d.scale(-4)).add(0, 16, 0), hit = g.add(0, 0.5, 0);
                if (q < 1) {
                    Vec3 at = sky.add(hit.subtract(sky).scale(q * q));
                    for (int i = 0; i < 3; i++) DarkSmoke.flame(at.add(rnd(r).scale(0.4)), new Vec3(0, 0.05, 0), 0.7F, r.nextInt(8, 14));
                    DarkSmoke.greySmoke(at, new Vec3(0, 0.04, 0), 0.9F, r.nextInt(20, 30), 0.15F);
                } else if (impact) {
                    for (int i = 0; i < 22; i++) { Vec3 v = rnd(r); DarkSmoke.chip(g.add(0, 0.3, 0), new Vec3(v.x * 0.35, r.nextDouble(0.3, 0.7), v.z * 0.35), (float) r.nextDouble(0.08, 0.16), r.nextInt(18, 28), 0.22F, 0.19F, 0.17F); }
                    for (int i = 0; i < 18; i++) { double an = i * TAU / 18; Vec3 o = new Vec3(Math.cos(an), 0, Math.sin(an)); DarkSmoke.dust(g.add(o.scale(0.8)).add(0, 0.15, 0), o.scale(0.45).add(0, 0.03, 0), 0.9F, r.nextInt(22, 32)); }
                    for (int i = 0; i < 14; i++) DarkSmoke.flame(g.add(rnd(r).scale(0.7)).add(0, 0.3, 0), rnd(r).scale(0.12).add(0, 0.08, 0), 0.8F, r.nextInt(10, 18));
                    for (int i = 0; i < 16; i++) DarkSmoke.emberSpark(g.add(0, 0.4, 0), rnd(r).scale(r.nextDouble(0.2, 0.5)).add(0, 0.2, 0), 0.05F, r.nextInt(14, 24));
                } else if (age > T && age < T + 20 && r.nextInt(2) == 0) DarkSmoke.greySmoke(g.add(rnd(r).scale(0.6)).add(0, 0.3, 0), new Vec3(0, 0.04, 0), 0.6F, 26, 0.2F);
            }
            case 1, 4 -> { if (age < T + 2 && r.nextInt(2) == 0) DarkSmoke.smoke(g.add(rnd(r).scale(0.5)).add(0, 0.1, 0), new Vec3(0, 0.03, 0), 0.3F, 16); }
            case 2, 10 -> { if (impact) for (int i = 0; i < 10; i++) DarkSmoke.chip(g.add(0, H * 0.6, 0), rnd(r).scale(r.nextDouble(0.1, 0.25)).add(0, 0.1, 0), 0.05F, r.nextInt(12, 20), 0.06F, 0.07F, 0.12F); }
            case 3 -> { if (age < 10) DarkSmoke.chip(g.add(0, 0.1, 0), d.scale(-0.1).add(rnd(r).scale(0.08)).add(0, 0.12, 0), 0.04F, 12, 0.02F, 0.02F, 0.05F); }
            case 5 -> { if ((int) age == 16) for (int i = 0; i < 6; i++) DarkSmoke.spark(p.c.add(side.scale(2)).add(0, 0.2, 0), rnd(r).scale(0.15).add(0, 0.12, 0), 0.04F, 8); }
            case 6 -> { if (impact) for (int i = 0; i < 6; i++) DarkSmoke.spark(g.add(0, H * 0.6, 0), rnd(r).scale(0.2), 0.04F, 8); }
            case 7 -> { if ((int) age == 1) for (int i = 0; i < 8; i++) DarkSmoke.dust(p.c.add(d.scale(-1.2)).add(side.scale(0.8)).add(rnd(r).scale(0.3)).add(0, 0.1, 0), rnd(r).scale(0.05).add(0, 0.04, 0), 0.4F, 18); }
            case 9 -> { if (impact) { Vec3 hit = p.u.lengthSqr() > 0 ? p.u : g.add(0, H * 0.5, 0); for (int i = 0; i < 12; i++) DarkSmoke.dust(hit.add(rnd(r).scale(0.4)), rnd(r).scale(0.15), 0.6F, 20); } }
            case 11 -> { if (age < 20 && r.nextInt(2) == 0) DarkSmoke.smoke(g.add(rnd(r).scale(1.5)).add(0, H + 3, 0), new Vec3(r.nextDouble(-0.02, 0.02), 0, r.nextDouble(-0.02, 0.02)), 0.8F, 24); }
            case 12 -> { if (impact) for (int i = 0; i < 16; i++) { double an = i * TAU / 16; Vec3 o = new Vec3(Math.cos(an), 0, Math.sin(an)); DarkSmoke.dust(g.add(o.scale(0.7)).add(0, 0.15, 0), o.scale(0.35).add(0, 0.03, 0), 0.7F, r.nextInt(18, 28)); } }
            case 13 -> { if (impact) for (int i = 0; i < 8; i++) DarkSmoke.streakTinted(g.add(0, H, 0), rnd(r).scale(0.2), 0.04F, 8, 1F, 0.85F, 0.4F); }
            case 14 -> { if ((int) age == 0 || (int) age == 40) for (int i = 0; i < 10; i++) DarkSmoke.dust(g.add(0, H + 1.1, 0).add(rnd(r).scale(0.5)), rnd(r).scale(0.12), 0.4F, 16); }
            case 15 -> {   // dust and grit carried on the gust
                if (age < 12) for (int i = 0; i < 3; i++) {
                    Vec3 at = g.add(d.scale(r.nextDouble(-3, 1))).add(side.scale(r.nextDouble(-1, 1))).add(0, r.nextDouble(0.1, H), 0);
                    DarkSmoke.dust(at, d.scale(r.nextDouble(0.3, 0.6)).add(0, 0.02, 0), 0.35F, 14);
                    if (r.nextInt(2) == 0) DarkSmoke.chip(at, d.scale(0.5).add(0, 0.1, 0), 0.04F, 14, 0.3F, 0.4F, 0.18F);
                }
            }
            case 16 -> {   // each stone lands: dust thrown out
                for (int i = 0; i < 3; i++) {
                    if ((int) age != i * 2 + 4) continue;
                    Vec3 base = p.c.add(d.scale(-(3.6 - i * 1.1)));
                    for (int j = 0; j < 8; j++) DarkSmoke.dust(base.add(d.scale(2.0)).add(rnd(r).scale(0.5)).add(0, 0.1, 0), rnd(r).scale(0.15).add(0, 0.03, 0), 0.6F, r.nextInt(16, 24));
                }
            }
            case 18 -> { if (impact) for (int i = 0; i < 10; i++) DarkSmoke.chip(g.add(0, H + 0.9, 0), rnd(r).scale(0.15).add(0, 0.05, 0), 0.05F, 18, 1F, 0.8F, 0.3F); }
            case 19 -> {   // the ball sheds grit as it rolls, and bursts
                double q = Math.min(1, age / T);
                Vec3 from = p.c.add(d.scale(-6)), at = from.add(p.c.subtract(from).scale(q));
                if (q < 1) DarkSmoke.dust(at.add(0, 0.1, 0), d.scale(-0.05).add(0, 0.03, 0), 0.4F + (float) q * 0.4F, 16);
                else if (impact) for (int i = 0; i < 18; i++) { Vec3 v = rnd(r); DarkSmoke.chip(at.add(0, 0.5, 0), new Vec3(v.x * 0.3, r.nextDouble(0.2, 0.5), v.z * 0.3), 0.08F, 18, i % 2 == 0 ? 0.03F : 0.22F, i % 2 == 0 ? 0.03F : 0.19F, i % 2 == 0 ? 0.06F : 0.17F); }
            }
            default -> {}
        }
    }

    private static Vec3 rnd(ThreadLocalRandom r) { return new Vec3(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)).normalize(); }
}
