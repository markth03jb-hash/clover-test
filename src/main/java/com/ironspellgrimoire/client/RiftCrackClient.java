package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A Dungeon Rift's entrance (server/Rifts.entrance), drawn as a real crack in space: the world itself fractured like a
 * pane of glass. A jagged split runs up from the ground; inside it there is nothing - a black deeper than night, with a
 * few far points of light - and its broken edges burn white and violet. Branching hairline cracks run out across the
 * air from it, shards of the broken view hang round it, turning slowly, and the ground under it is cracked too. It
 * breathes: the split widens and narrows, and every few seconds it shudders. Living particles drift round it - dust and
 * grit pulled in toward the split, slivers of the view flaking off its edges, violet motes rising.
 * The crack always faces you (turned about the vertical), as a tear in what you see would.
 * FxPacket shape 105: c = its foot, r = its height, a1 = a seed, life = how long until it must be re-sent (keyed by
 * the seed: a re-send keeps it, it never fades while it's sent). A tear in a Rift room's wall (server/RiftBuilder.tears)
 * sets d = the wall's outward normal: it is held flat in the wall instead of turning to face you, and has no ground.
 */
public final class RiftCrackClient {
    private RiftCrackClient() {}

    private static final double TAU = Math.PI * 2;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    static final float[] VOID = {0.0F, 0.0F, 0.01F}, EDGE = {0.92F, 0.8F, 1.0F}, VIOLET = {0.7F, 0.25F, 1.0F}, DEEP = {0.28F, 0.05F, 0.55F},
            PANE = {0.78F, 0.72F, 0.95F}, STAR = {0.85F, 0.85F, 1.0F};

    private static final class L {
        FxPacket p;
        double born, until;
        L(FxPacket p, double born) { this.p = p; this.born = born; this.until = born + p.life; }
    }

    private static final List<L> LIVE = new ArrayList<>();
    private static long lastEmit = Long.MIN_VALUE;

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime();
        for (L l : LIVE) if (l.p.a1 == p.a1) { l.p = p; l.until = now + p.life; return; }   // re-sent: it stays
        if (LIVE.size() > 16) LIVE.remove(0);
        LIVE.add(new L(p, now));
    }

    static void clear() { LIVE.clear(); }

    private static double hash(double x) { double s = Math.sin(x * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); }

    static void draw(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, double now, float pt) {
        if (LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { LIVE.clear(); return; }
        boolean emit = (long) now != lastEmit;
        if (emit) lastEmit = (long) now;
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            L l = LIVE.get(i);
            if (now > l.until + 10) { LIVE.remove(i); continue; }
            float a = (float) (Mth.clamp((now - l.born) / 10, 0, 1) * Mth.clamp((l.until + 10 - now) / 10, 0, 1));
            if (l.p.c.distanceToSqr(cam) > 160 * 160) continue;
            crack(vc, m, n, cam, l.p, now - l.born, now, a);
            if (emit) emit(l.p, now - l.born);
        }
    }

    /** The split's outline: N points up each side, jagged by the seed, widest a little below the middle. */
    private static Vec3[][] edges(FxPacket p, Vec3 right, double t) {
        int N = 24;
        double H = p.r > 0 ? p.r : 4.6, s = p.a1;
        double breathe = 1 + 0.12 * Math.sin(t * 0.07) + 0.05 * Math.sin(t * 0.23 + s);
        double shudder = ((long) (t / 4) % 25 == 0) ? 0.25 * (hash(Math.floor(t)) - 0.5) : 0;   // every few seconds it shudders
        Vec3[] L = new Vec3[N], R = new Vec3[N];
        double wide = p.d.lengthSqr() > 1e-4 ? Math.pow(H / 4.6, 0.7) : 1;   // a tall wall tear opens wider
        for (int i = 0; i < N; i++) {
            double u = i / (N - 1.0);
            double w = Math.pow(Math.sin(Math.PI * Math.min(1, u * 1.08)), 0.9) * 0.42 * breathe * wide;
            double drift = (hash(s + i * 1.3) - 0.5) * 0.7 * Math.sin(Math.PI * u);   // the split wanders as it goes up
            double jl = (hash(s + i * 3.7) - 0.5) * 0.36, jr = (hash(s + i * 5.1) - 0.5) * 0.36;
            Vec3 c = p.c.add(right.scale(drift + shudder)).add(0, u * H, 0);
            L[i] = c.add(right.scale(-w - Math.abs(jl) * w * 1.5 + jl * 0.2));
            R[i] = c.add(right.scale(w + Math.abs(jr) * w * 1.5 + jr * 0.2));
        }
        return new Vec3[][]{L, R};
    }

    private static void crack(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double t, double now, float a) {
        Vec3 to = new Vec3(cam.x - p.c.x, 0, cam.z - p.c.z);
        if (to.lengthSqr() < 1e-4) to = new Vec3(0, 0, 1);
        boolean wall = p.d.lengthSqr() > 1e-4;
        Vec3 face = wall ? new Vec3(p.d.x, 0, p.d.z).normalize() : to.normalize(), right = UP.cross(face).normalize();
        double H = p.r > 0 ? p.r : 4.6, s = p.a1;
        Vec3[][] e = edges(p, right, t);
        Vec3[] L = e[0], R = e[1];
        int N = L.length;
        // the nothing inside: black, solid, both faces
        for (int i = 0; i + 1 < N; i++) {
            FxBase.quad(vc, m, n, cam, L[i], R[i], R[i + 1], L[i + 1], VOID, a, a, a, a);
            FxBase.quad(vc, m, n, cam, L[i + 1], R[i + 1], R[i], L[i], VOID, a, a, a, a);
        }
        // a violet depth glowing far inside it, and a few far points of light, slowly turning
        Vec3 heart = p.c.add(0, H * 0.45, 0).subtract(face.scale(0.05));
        GravityFxClient.gglow(m, cam, heart, 0.9, a * 0.35F, DEEP);
        for (int k = 0; k < 7; k++) {
            double u = 0.12 + 0.76 * hash(s + k * 9.1), side = (hash(s + k * 4.3) - 0.5) * 0.5;
            int i = Mth.clamp((int) (u * (N - 1)), 0, N - 2);
            Vec3 mid = L[i].add(R[i]).scale(0.5);
            double w = R[i].distanceTo(L[i]);
            float tw = (float) (0.4 + 0.6 * Math.abs(Math.sin(now * 0.1 + k * 2.1)));
            GravityFxClient.gglow(m, cam, mid.add(right.scale(side * w)).subtract(face.scale(0.06)), 0.05, a * tw, STAR);
        }
        // the burning edges: white at the lip, violet round it
        double[] w0 = new double[N], w1 = new double[N];
        float[] al = new float[N];
        for (int i = 0; i < N; i++) { double u = i / (N - 1.0); w0[i] = 0.018 + 0.012 * Math.sin(Math.PI * u); w1[i] = 0.07 * Math.sin(Math.PI * u) + 0.02; al[i] = a * 0.85F; }
        for (Vec3[] side : new Vec3[][]{L, R}) {   // segment by segment, each corner closed with a dot of light, so the zigzag never breaks apart
            for (int i = 0; i + 1 < N; i++) {
                GravityFxClient.gseg(m, cam, side[i], side[i + 1], w1[i], al[i] * 0.7F, al[i + 1] * 0.7F, VIOLET);
                GravityFxClient.gseg(m, cam, side[i], side[i + 1], w0[i], al[i], al[i + 1], EDGE);
            }
            for (int i = 1; i + 1 < N; i++) {
                GravityFxClient.gglow(m, cam, side[i], w1[i] * 0.9, al[i] * 0.5F, VIOLET);
                GravityFxClient.gglow(m, cam, side[i], w0[i] * 1.2, al[i], EDGE);
            }
        }
        // hairline cracks running out across the air, branching, flickering a little
        for (int k = 0; k < 9; k++) {
            int i = 1 + (int) (hash(s + k * 2.9) * (N - 2));
            boolean left = k % 2 == 0;
            Vec3 start = left ? L[i] : R[i];
            double ang = (hash(s + k * 6.7) - 0.5) * 1.6;
            Vec3 dir = right.scale(left ? -1 : 1).scale(Math.cos(ang)).add(0, Math.sin(ang), 0).normalize();
            Vec3 prev = start;
            double len = 0.6 + 1.6 * hash(s + k * 8.3);
            float fl = (float) (0.75 + 0.25 * Math.sin(now * 0.3 + k));
            for (int j = 1; j <= 4; j++) {
                double turn = (hash(s + k * 11 + j) - 0.5) * 0.9;
                Vec3 d2 = rotIn(dir, right, face, turn);
                Vec3 nx = prev.add(d2.scale(len / 4));
                float fa = a * fl * (float) (1 - j / 5.0);
                GravityFxClient.gseg(m, cam, prev, nx, 0.012, fa, fa * 0.8F, EDGE);
                GravityFxClient.gseg(m, cam, prev, nx, 0.045, fa * 0.25F, fa * 0.15F, VIOLET);
                if (j == 2 && hash(s + k * 13) > 0.5) {   // a branch off it
                    Vec3 b = rotIn(d2, right, face, 0.8 * (hash(s + k) > 0.5 ? 1 : -1));
                    GravityFxClient.gseg(m, cam, nx, nx.add(b.scale(len * 0.3)), 0.01, fa * 0.8F, 0, EDGE);
                }
                prev = nx;
            }
        }
        // shards of the broken view, hanging round it and turning slowly: pale panes with bright rims
        for (int k = 0; k < 8; k++) {
            double ang = s + k * TAU / 8 + now * 0.004 * (k % 2 == 0 ? 1 : -1);
            double rr = 1.1 + 0.6 * hash(s + k * 3.3), y = H * (0.15 + 0.75 * hash(s + k * 7.7)) + 0.15 * Math.sin(now * 0.05 + k);
            Vec3 c = p.c.add(right.scale(Math.cos(ang) * rr)).add(face.scale(Math.sin(ang) * rr * 0.35)).add(0, y, 0);
            double sz = 0.14 + 0.16 * hash(s + k * 5.5), spin = now * 0.02 + k;
            Vec3 ax = rotIn(right, right, face, spin).scale(sz), ay = rotIn(UP, right, face, spin).scale(sz * 0.8);
            Vec3 q0 = c.subtract(ax).subtract(ay), q1 = c.add(ax.scale(0.7)).subtract(ay), q2 = c.add(ax).add(ay.scale(0.9)), q3 = c.subtract(ax.scale(0.4)).add(ay);
            float pa = a * 0.22F;
            FxBase.quad(vc, m, n, cam, q0, q1, q2, q3, PANE, pa, pa, pa, pa);
            FxBase.quad(vc, m, n, cam, q3, q2, q1, q0, PANE, pa, pa, pa, pa);
            GravityFxClient.gseg(m, cam, q0, q1, 0.008, a * 0.7F, a * 0.7F, EDGE);
            GravityFxClient.gseg(m, cam, q1, q2, 0.008, a * 0.7F, a * 0.7F, EDGE);
            GravityFxClient.gseg(m, cam, q2, q3, 0.008, a * 0.5F, a * 0.5F, EDGE);
            GravityFxClient.gseg(m, cam, q3, q0, 0.008, a * 0.5F, a * 0.5F, EDGE);
        }
        if (wall) return;   // a tear in a wall hangs over nothing
        // the ground split under it: a dark scar and cracks running out, glowing faintly
        Vec3 g = p.c.add(0, 0.04, 0);
        OmenFxClient.blob(vc, m, n, cam, g, 1.0, 0.5, Math.atan2(right.z, right.x), s, VOID, a * 0.8F);
        for (int k = 0; k < 10; k++) {
            double an = s * 3 + k * TAU / 10 + (hash(s + k) - 0.5) * 0.4;
            Vec3 prev = g.add(Math.cos(an) * 0.5, 0, Math.sin(an) * 0.5);
            for (int j = 1; j <= 3; j++) {
                double aj = an + (hash(s + k * 7 + j) - 0.5) * 0.6, rr = 0.5 + j * (0.45 + 0.3 * hash(s + k * 3 + j));
                Vec3 nx = g.add(Math.cos(aj) * rr, 0, Math.sin(aj) * rr);
                VectorFxClient.sseg(vc, m, n, cam, prev, nx, 0.035, a * 0.9F, a * 0.9F, VOID);
                GravityFxClient.gseg(m, cam, prev.add(0, 0.01, 0), nx.add(0, 0.01, 0), 0.012, a * 0.6F, a * 0.2F, VIOLET);
                prev = nx;
            }
        }
    }

    /** dir turned by {@code a} in the crack's plane (right / up). */
    private static Vec3 rotIn(Vec3 dir, Vec3 right, Vec3 face, double a) {
        double x = dir.dot(right), y = dir.y;
        double c = Math.cos(a), sn = Math.sin(a);
        return right.scale(x * c - y * sn).add(0, x * sn + y * c, 0);
    }

    /** Once a tick: dust and grit pulled in toward the split, slivers of the view flaking off its edges, violet motes. */
    private static void emit(FxPacket p, double t) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double H = p.r > 0 ? p.r : 4.6;
        Vec3 core = p.c.add(0, H * 0.45, 0);
        for (int i = 0; i < 2; i++) {   // pulled in, spiralling
            double an = r.nextDouble(TAU), rr = r.nextDouble(2.5, 4.5);
            Vec3 at = p.c.add(Math.cos(an) * rr, r.nextDouble(0.1, H), Math.sin(an) * rr);
            Vec3 in = core.subtract(at).normalize().scale(0.12).add(new Vec3(-Math.sin(an), 0, Math.cos(an)).scale(0.05));
            DarkSmoke.streakTinted(at, in, 0.04F, r.nextInt(14, 22), 0.75F, 0.55F, 1F);
        }
        if (r.nextInt(2) == 0 && p.d.lengthSqr() < 1e-4) {   // grit off the ground, drawn toward it
            double an = r.nextDouble(TAU), rr = r.nextDouble(1, 3);
            Vec3 at = p.c.add(Math.cos(an) * rr, 0.1, Math.sin(an) * rr);
            DarkSmoke.dust(at, p.c.subtract(at).normalize().scale(0.05).add(0, 0.03, 0), 0.35F, 20);
        }
        if (r.nextInt(3) == 0) {   // a sliver of the view breaking off the edge and drifting away, dark and glinting
            double u = r.nextDouble(0.1, 0.9), side = r.nextBoolean() ? 1 : -1;
            Vec3 at = p.c.add(r.nextDouble(-0.5, 0.5), u * H, r.nextDouble(-0.5, 0.5));
            DarkSmoke.chip(at, new Vec3(r.nextDouble(-0.06, 0.06) * side, r.nextDouble(0.02, 0.08), r.nextDouble(-0.06, 0.06)), (float) r.nextDouble(0.04, 0.08), r.nextInt(20, 34), 0.05F, 0.02F, 0.1F);
        }
        if (r.nextInt(2) == 0) DarkSmoke.streakTinted(p.c.add(r.nextDouble(-1.2, 1.2), r.nextDouble(0, 0.5), r.nextDouble(-1.2, 1.2)), new Vec3(0, r.nextDouble(0.04, 0.09), 0), 0.035F, r.nextInt(20, 30), 0.8F, 0.4F, 1F);
        if (r.nextInt(5) == 0) DarkSmoke.smoke(core.add(r.nextDouble(-0.3, 0.3), r.nextDouble(-H * 0.4, H * 0.4), r.nextDouble(-0.3, 0.3)), new Vec3(0, 0.01, 0), 0.4F, 26);
    }
}
