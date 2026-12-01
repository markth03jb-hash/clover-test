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
 * The Vector Grimoire, drawn: force made visible, white and black. Its own look:
 * <ul>
 *   <li>0 a vector: a white line with a black edge and a sharp head - and where something is turned, a hard angle in
 *       it with a star of light at the corner;</li>
 *   <li>1 warped air: thin shells round a point, wobbling, as if the air itself were bent;</li>
 *   <li>2 Pressure Gust: rings of compressed air punching down a lane, streaks running with them;</li>
 *   <li>3 Plasma Point charging: a white-hot point, crackling, rings of air crushed in on it again and again;</li>
 *   <li>4 the plasma bursting: a flash, shells of light, a black shock-ring on the ground, sparks flung out;</li>
 *   <li>5 Wind Vector: a column of air wrung tight - black and white bands spiralling up, dust round its foot,
 *       streaks pulled in;</li>
 *   <li>6 Vector Absolute: two jagged black jets torn out of your back like wings, white at the edges, fluttering,
 *       flicking off shards at the tips;</li>
 *   <li>7 a step on the air: a hexagon of compressed air snapping out under you, vectors kicked down;</li>
 *   <li>8 the turning field: short vectors sliding round you on a sphere;</li>
 *   <li>9 a bundle of vectors.</li>
 * </ul>
 * Fed by FxPacket shape 100 (server/VectorFx): {@code h} = kind, {@code v.x} = the entity it rides (or -1).
 */
public final class VectorFxClient {
    private VectorFxClient() {}

    private static final double TAU = Math.PI * 2;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    static final float[] WHITE = {1, 1, 1}, ICE = {0.75F, 0.9F, 1.0F}, BLACK = {0.02F, 0.02F, 0.03F}, HOT = {1.0F, 0.95F, 0.85F}, CYAN = {0.55F, 0.85F, 1.0F};

    private static final class L {
        FxPacket p;
        double born;
        L(FxPacket p, double born) { this.p = p; this.born = born; }
    }

    private static final List<L> LIVE = new ArrayList<>();

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        int k = (int) p.h;
        double now = mc.level.getGameTime();
        if (k == 98) { LIVE.removeIf(l -> (int) l.p.v.x == (int) p.v.x && (int) l.p.h == (int) p.a0); return; }
        if (k == 6) {   // the jets: a re-send keeps them standing (no fade-in replayed, no fade-out while they're re-sent)
            for (L l : LIVE) if ((int) l.p.h == k && (int) l.p.v.x == (int) p.v.x) { double age = now - l.born; l.p = p; l.p.life = (int) (age + p.life); return; }
        }
        if (k == 8) {   // one per mage: a re-send refreshes it
            for (L l : LIVE) if ((int) l.p.h == k && (int) l.p.v.x == (int) p.v.x) { double age = now - l.born; l.p = p; l.born = now - Math.min(age, 10); return; }
        }
        if (LIVE.size() > 400) LIVE.remove(0);
        LIVE.add(new L(p, now));
    }

    static void clear() { LIVE.clear(); }

    static void draw(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, double now, float pt) {
        if (LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { LIVE.clear(); return; }
        boolean emit = (long) now != lastEmit;   // living particles: thrown off once a tick, not once a frame
        if (emit) lastEmit = (long) now;
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            L l = LIVE.get(i);
            double age = now - l.born;
            if (age > l.p.life) { LIVE.remove(i); continue; }
            FxPacket p = l.p;
            if (emit) emit(mc, p, age, pt);
            switch ((int) p.h) {
                case 0 -> vector(vc, m, n, cam, p, age);
                case 1 -> warp(m, cam, p, age, now);
                case 2 -> gust(vc, m, n, cam, p, age, now);
                case 3 -> charge(m, cam, p, age, now);
                case 4 -> burst(vc, m, n, cam, p, age, now);
                case 5 -> column(vc, m, n, cam, p, age, now);
                case 6 -> jets(vc, m, n, cam, mc, p, age, now, pt);
                case 7 -> step(vc, m, n, cam, p, age);
                case 8 -> field(vc, m, n, cam, mc, p, age, now, pt);
                case 9 -> bundle(vc, m, n, cam, p, age);
                default -> LIVE.remove(i);
            }
        }
    }

    // ------------------------------------------------------------------ the living layer: particles with their own motion
    private static long lastEmit = Long.MIN_VALUE;

    private static Vec3 rnd(ThreadLocalRandom r) { return new Vec3(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)).normalize(); }

    /** Once a tick per effect: the air, dust, sparks, smoke and stone that make it feel physical (client/DarkSmoke). */
    private static void emit(Minecraft mc, FxPacket p, double age, float pt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean first = age < 1;
        switch ((int) p.h) {
            case 0 -> {   // a reflection: a white burst of sparks and air snapping back the new way
                if (!first || p.u.distanceToSqr(p.d) < 1e-4) return;
                Vec3 out = p.d.subtract(p.u).normalize();
                for (int i = 0; i < 16; i++) DarkSmoke.spark(p.u, out.add(rnd(r).scale(0.6)).normalize().scale(r.nextDouble(0.25, 0.7)), (float) r.nextDouble(0.04, 0.09), r.nextInt(6, 12));
                for (int i = 0; i < 8; i++) DarkSmoke.streakTinted(p.u.add(rnd(r).scale(0.2)), out.scale(r.nextDouble(0.6, 1.2)), 0.05F, r.nextInt(5, 9), 1, 1, 1);
            }
            case 1 -> { for (int i = 0; i < 2; i++) { Vec3 d = rnd(r); Vec3 tg = d.cross(UP).normalize(); DarkSmoke.streakTinted(p.c.add(d.scale(p.r)), tg.scale(0.4), 0.04F, r.nextInt(5, 8), 0.85F, 0.95F, 1F); } }
            case 2 -> {   // the gust made visible: streaks racing down the lane, dust dragged along the ground
                Vec3 d = p.d.normalize();
                double front = Math.min(1, age / 6.0) * p.r;
                for (int i = 0; i < 5; i++) DarkSmoke.streakTinted(p.c.add(d.scale(r.nextDouble() * front)).add(rnd(r).scale(0.9)), d.scale(r.nextDouble(0.7, 1.3)), 0.06F, r.nextInt(5, 9), 0.95F, 0.98F, 1F);
                if (age < 8) for (int i = 0; i < 2; i++) DarkSmoke.dust(p.c.add(d.scale(r.nextDouble() * front)).add(r.nextDouble(-0.8, 0.8), -1.1, r.nextDouble(-0.8, 0.8)), d.scale(0.45).add(0, 0.04, 0), (float) r.nextDouble(0.4, 0.8), r.nextInt(12, 20));
            }
            case 3 -> {   // air drawn in from all round, crushed into the point
                for (int i = 0; i < 6; i++) { Vec3 d = rnd(r); double R = p.r * r.nextDouble(2.5, 4.5); DarkSmoke.streakTinted(p.c.add(d.scale(R)), d.scale(-R / 6), 0.05F, 6, 0.9F, 0.97F, 1F); }
                if (r.nextInt(2) == 0) DarkSmoke.spark(p.c, rnd(r).scale(0.3), 0.05F, 6);
            }
            case 4 -> {   // the plasma goes off: a ring of smoke rolling out, sparks and stone flung everywhere, a column of heat
                Vec3 g = p.u != null && p.u.lengthSqr() > 0 ? p.u : p.c.add(0, -1, 0);
                if (first) {
                    for (int i = 0; i < 28; i++) { double a = i * TAU / 28; Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); DarkSmoke.greySmoke(g.add(o.scale(0.8)).add(0, 0.3, 0), o.scale(r.nextDouble(0.35, 0.6)).add(0, 0.03, 0), (float) (p.r * 0.35), r.nextInt(30, 50), 0.35F); }
                    for (int i = 0; i < 26; i++) DarkSmoke.spark(p.c, rnd(r).add(0, 0.4, 0).normalize().scale(r.nextDouble(0.4, 1.0)), (float) r.nextDouble(0.05, 0.1), r.nextInt(10, 20));
                    for (int i = 0; i < 14; i++) { Vec3 v = rnd(r); DarkSmoke.chip(g.add(v.x, 0.2, v.z), new Vec3(v.x * 0.35, r.nextDouble(0.35, 0.7), v.z * 0.35), (float) r.nextDouble(0.08, 0.16), r.nextInt(16, 26), 0.3F, 0.27F, 0.24F); }
                } else if (age < 12) for (int i = 0; i < 2; i++) DarkSmoke.greySmoke(p.c.add(rnd(r).scale(p.r * 0.4)), new Vec3(0, r.nextDouble(0.05, 0.12), 0), (float) (p.r * 0.3), r.nextInt(30, 45), 0.25F);
            }
            case 5 -> {   // the column: dust whirled round its foot, grit lifted spiralling up it
                double a = r.nextDouble(TAU), rr = p.r * 0.5;
                DarkSmoke.dust(p.c.add(Math.cos(a) * rr, 0.2, Math.sin(a) * rr), new Vec3(-Math.sin(a) * 0.3, 0.08, Math.cos(a) * 0.3), (float) r.nextDouble(0.5, 0.9), r.nextInt(14, 22));
                DarkSmoke.streakTinted(p.c.add(Math.cos(a) * rr, r.nextDouble(0.5, 4), Math.sin(a) * rr), new Vec3(-Math.sin(a) * 0.5, 0.25, Math.cos(a) * 0.5), 0.05F, 7, 1, 1, 1);
            }
            case 6 -> {   // the black jets shed black smoke off their writhing tips
                Entity e = mc.level.getEntity((int) p.v.x);
                if (e == null || e.isInvisible()) return;
                float yaw = (e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
                Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x);
                Vec3 root = e.position().add(0, e.getBbHeight() * 0.75, 0).subtract(fwd.scale(0.3));
                boolean calm = p.a0 > 0;
                double S = calm ? 0.55 : 1;
                if (calm && r.nextInt(3) != 0) return;   // resting wings only smoulder
                for (int side = -1; side <= 1; side += 2) for (int k = 0; k < (calm ? 1 : 2); k++) {
                    double u = r.nextDouble(0.3, 1.0);
                    Vec3 at = root.add(right.scale(side * (0.2 + 3.6 * u) * S)).subtract(fwd.scale((0.4 + 1.6 * u) * S)).add(0, (0.3 + 2.4 * u - 0.8 * u * u) * S, 0);
                    DarkSmoke.smoke(at, right.scale(side * 0.06).subtract(fwd.scale(0.05)).add(0, 0.02, 0), (float) r.nextDouble(0.3, 0.6), r.nextInt(12, 20));
                }
            }
            case 7 -> {   // a stomp on the air (or the ground): stone and dust thrown up out of the crater
                if (!first) return;
                for (int i = 0; i < 16; i++) { double a = r.nextDouble(TAU); Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); DarkSmoke.chip(p.c.add(o.scale(r.nextDouble(0.3, 1.4))).add(0, 0.1, 0), o.scale(r.nextDouble(0.1, 0.3)).add(0, r.nextDouble(0.3, 0.6), 0), (float) r.nextDouble(0.08, 0.15), r.nextInt(14, 22), 0.32F, 0.28F, 0.24F); }
                for (int i = 0; i < 14; i++) { double a = i * TAU / 14; Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); DarkSmoke.dust(p.c.add(o.scale(0.6)).add(0, 0.15, 0), o.scale(0.35).add(0, 0.02, 0), (float) r.nextDouble(0.5, 0.9), r.nextInt(16, 26)); }
            }
            case 8 -> { if (r.nextInt(3) == 0) { Entity e = mc.level.getEntity((int) p.v.x); if (e != null) { Vec3 d = rnd(r); DarkSmoke.streakTinted(e.position().add(0, 1, 0).add(d.scale(p.r)), d.cross(UP).normalize().scale(0.3), 0.04F, 6, 0.9F, 0.97F, 1F); } } }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ helpers
    private static Vec3[] frame(Vec3 d) {
        Vec3 a = Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
        Vec3 x = d.cross(a).normalize();
        return new Vec3[]{x, x.cross(d).normalize()};
    }

    private static Vec3 at(Minecraft mc, FxPacket p, float pt) {
        Entity e = mc.level.getEntity((int) p.v.x);
        return e == null ? null : new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
    }

    private static double hash(double x) { double s = Math.sin(x * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); }

    /** A solid (not glowing) camera-facing strip - the black of the jets, the outline of a vector. */
    static void sstrip(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3[] pts, double[] w, float[] al, float[] col) {
        for (int i = 0; i < pts.length - 1; i++) {
            Vec3 a = pts[i], b = pts[i + 1], ax = b.subtract(a);
            if (ax.lengthSqr() < 1e-10) continue;
            Vec3 s = ax.cross(a.subtract(cam));
            if (s.lengthSqr() < 1e-10) continue;
            s = s.normalize();
            Vec3 p0 = a.add(s.scale(w[i])), p1 = b.add(s.scale(w[i + 1])), p2 = b.subtract(s.scale(w[i + 1])), p3 = a.subtract(s.scale(w[i]));
            FxBase.quad(vc, m, n, cam, p0, p1, p2, p3, col, al[i], al[i + 1], al[i + 1], al[i]);
            FxBase.quad(vc, m, n, cam, p3, p2, p1, p0, col, al[i], al[i + 1], al[i + 1], al[i]);   // both faces: seen from either side
        }
    }

    static void sseg(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 a, Vec3 b, double w, float aa, float ab, float[] col) {
        sstrip(vc, m, n, cam, new Vec3[]{a, b}, new double[]{w, w}, new float[]{aa, ab}, col);
    }

    /** One vector a -> b: a black edge, a white core, a sharp head. */
    static void arrow(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Vec3 a, Vec3 b, double w, float al, boolean head) {
        sseg(vc, m, n, cam, a, b, w * 1.9, al * 0.9F, al * 0.9F, BLACK);
        GravityFxClient.gseg(m, cam, a, b, w, al * 0.4F, al, WHITE);
        if (!head) return;
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        d = d.normalize();
        Vec3 side = d.cross(b.subtract(cam)).normalize();
        double hl = Math.min(0.55, a.distanceTo(b) * 0.35);
        Vec3 h1 = b.subtract(d.scale(hl)).add(side.scale(hl * 0.55)), h2 = b.subtract(d.scale(hl)).subtract(side.scale(hl * 0.55));
        sseg(vc, m, n, cam, b, h1, w * 1.7, al, al, BLACK); sseg(vc, m, n, cam, b, h2, w * 1.7, al, al, BLACK);
        GravityFxClient.gseg(m, cam, b, h1, w * 0.9, al, al, WHITE); GravityFxClient.gseg(m, cam, b, h2, w * 0.9, al, al, WHITE);
    }

    /** A four-pointed star of light (where a vector turns). */
    static void star(Matrix4f m, Vec3 cam, Vec3 c, double r, float a) {
        Vec3[] f = frame(c.subtract(cam).normalize());
        GravityFxClient.gseg(m, cam, c.subtract(f[0].scale(r)), c.add(f[0].scale(r)), r * 0.08, a, a, WHITE);
        GravityFxClient.gseg(m, cam, c.subtract(f[1].scale(r * 1.4)), c.add(f[1].scale(r * 1.4)), r * 0.08, a, a, WHITE);
        GravityFxClient.gglow(m, cam, c, r * 0.5, a, ICE);
    }

    // ------------------------------------------------------------------ 0 a vector, turned
    private static void vector(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        float a = (float) Mth.clamp((p.life - age) / 5.0, 0, 1);
        boolean bent = p.u.distanceToSqr(p.d) > 1e-4;
        double grow = Math.min(1, age / 2.5);
        double w = Math.max(0.025, p.r);
        if (!bent) { arrow(vc, m, n, cam, p.c, p.c.add(p.d.subtract(p.c).scale(grow)), w, a, true); return; }
        double l1 = p.c.distanceTo(p.u), l2 = p.u.distanceTo(p.d), u = grow * (l1 + l2);
        if (u <= l1) { arrow(vc, m, n, cam, p.c, p.c.add(p.u.subtract(p.c).scale(u / l1)), w, a * 0.7F, false); return; }
        arrow(vc, m, n, cam, p.c, p.u, w, a * 0.55F, false);   // the way it came, already fading
        arrow(vc, m, n, cam, p.u, p.u.add(p.d.subtract(p.u).scale((u - l1) / l2)), w * 1.3, a, true);   // the way it's going now
        star(m, cam, p.u, 0.8 * (1 - age / p.life) + 0.25, a);
        if (age < 3) {   // the moment it turns: a hard white flash and a ring of pressure snapping out square to the new way
            float fa = (float) (1 - age / 3);
            GravityFxClient.gglow(m, cam, p.u, 0.9, fa, WHITE);
            GravityFxClient.ring(m, cam, p.u, p.d.subtract(p.u).normalize(), 0.3 + age * 0.5, 0.05, WHITE, fa);
        }
    }

    // ------------------------------------------------------------------ 1 warped air
    private static void warp(Matrix4f m, Vec3 cam, FxPacket p, double age, double t) {
        double q = age / p.life;
        float a = (float) Math.sin(Math.min(1, q) * Math.PI) * 0.8F;
        double r = p.r * (0.85 + 0.25 * q);
        for (int k = 0; k < 4; k++) {   // shells at odd tilts, each wobbling
            double s = p.a1 + k * 1.9;
            Vec3 ax = new Vec3(Math.sin(s + t * 0.04), Math.cos(s * 1.3), Math.sin(s * 0.7 - t * 0.03)).normalize();
            Vec3[] f = frame(ax);
            int N = 40;
            Vec3[] pts = new Vec3[N + 1];
            double[] w = new double[N + 1];
            float[] al = new float[N + 1];
            for (int i = 0; i <= N; i++) {
                double an = i * TAU / N, wob = 1 + 0.06 * Math.sin(an * 5 + t * 0.6 + k);
                pts[i] = p.c.add(f[0].scale(Math.cos(an) * r * wob)).add(f[1].scale(Math.sin(an) * r * wob));
                w[i] = 0.03 + 0.03 * (0.5 + 0.5 * Math.sin(an * 3 + t * 0.3));
                al[i] = a * (0.4F + 0.6F * (float) (0.5 + 0.5 * Math.sin(an * 2 + k)));
            }
            GravityFxClient.gstrip(m, cam, pts, w, al, k % 2 == 0 ? WHITE : ICE);
        }
    }

    // ------------------------------------------------------------------ 2 Pressure Gust
    private static void gust(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age, double t) {
        Vec3 d = p.d.normalize();
        double L = p.r;
        float a = (float) Mth.clamp((p.life - age) / 5.0, 0, 1);
        for (int k = 0; k < 4; k++) {   // rings of compressed air punching down the lane
            double q = (age - k * 1.5) / 6.0;
            if (q < 0 || q > 1) continue;
            Vec3 c = p.c.add(d.scale(q * L));
            double r = 0.5 + 0.9 * q;
            GravityFxClient.ring(m, cam, c, d, r, 0.12, WHITE, a * (float) (1 - q) * 0.9F);
            GravityFxClient.ring(m, cam, c, d, r * 0.6, 0.06, ICE, a * (float) (1 - q) * 0.7F);
        }
        Vec3[] f = frame(d);
        for (int i = 0; i < 9; i++) {   // streaks running with it
            double an = i * 2.399 + p.a1, rr = 0.25 + 0.7 * hash(i + p.a1);
            Vec3 o = f[0].scale(Math.cos(an) * rr).add(f[1].scale(Math.sin(an) * rr));
            double s0 = Math.min(1, age / 6.0) * L, len = 1.5 + 1.5 * hash(i * 3 + p.a1);
            Vec3 a1 = p.c.add(o).add(d.scale(Math.max(0, s0 - len))), a2 = p.c.add(o).add(d.scale(s0));
            arrow(vc, m, n, cam, a1, a2, 0.025, a, i % 3 == 0);
        }
    }

    // ------------------------------------------------------------------ 3 Plasma Point, charging
    private static void charge(Matrix4f m, Vec3 cam, FxPacket p, double age, double t) {
        double q = Math.min(1, age / p.life);
        double r = p.r * (0.25 + 0.75 * q);
        GravityFxClient.gglow(m, cam, p.c, r * 2.2, 0.35F, CYAN);
        GravityFxClient.gglow(m, cam, p.c, r * 1.2, 0.8F, WHITE);
        GravityFxClient.gglow(m, cam, p.c, r * 0.6, 1F, HOT);
        // the air crushed in on it, ring after ring
        for (int k = 0; k < 3; k++) {
            double ph = ((t * 0.08 + k / 3.0) % 1.0);
            double rr = r * (4.0 - 3.0 * ph);
            Vec3 ax = new Vec3(Math.sin(k * 2.1), 1, Math.cos(k * 1.7)).normalize();
            GravityFxClient.ring(m, cam, p.c, ax, rr, 0.06, WHITE, (float) ph * 0.8F);
        }
        // the air itself, wrung into the point: spiralling streams closing in
        for (int k = 0; k < 6; k++) {
            int N = 18;
            Vec3[] pts = new Vec3[N];
            double[] w = new double[N];
            float[] al = new float[N];
            Vec3 ax = new Vec3(Math.sin(k * 1.3), 0.6, Math.cos(k * 2.1)).normalize();
            Vec3[] f = frame(ax);
            for (int i = 0; i < N; i++) {
                double u = i / (double) (N - 1), rr = r * (0.5 + 4.0 * (1 - u)), an = k * TAU / 6 + u * 5 - t * 0.5;
                pts[i] = p.c.add(f[0].scale(Math.cos(an) * rr)).add(f[1].scale(Math.sin(an) * rr)).add(ax.scale((1 - u) * r * (k % 2 == 0 ? 1 : -1)));
                w[i] = 0.02 + 0.05 * u;
                al[i] = (float) (u * 0.8);
            }
            GravityFxClient.gstrip(m, cam, pts, w, al, k % 2 == 0 ? WHITE : CYAN);
        }
        // crackle: jagged arcs out of the core, a new shape every tick
        int seed = (int) t;
        for (int b = 0; b < 5; b++) {
            double s = seed * 7.3 + b * 13.1;
            Vec3 dir = new Vec3(hash(s) - 0.5, hash(s + 1) - 0.5, hash(s + 2) - 0.5).normalize();
            Vec3 prev = p.c;
            double len = r * (1.8 + 1.5 * hash(s + 3));
            for (int k = 1; k <= 5; k++) {
                Vec3 jitter = new Vec3(hash(s + k * 4) - 0.5, hash(s + k * 4 + 1) - 0.5, hash(s + k * 4 + 2) - 0.5).scale(r * 0.6);
                Vec3 nx = p.c.add(dir.scale(len * k / 5)).add(jitter);
                GravityFxClient.gseg(m, cam, prev, nx, 0.03, 0.9F, 0.9F, k < 3 ? WHITE : CYAN);
                prev = nx;
            }
        }
    }

    // ------------------------------------------------------------------ 4 the plasma bursting
    private static void burst(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age, double t) {
        double q = Math.min(1, age / 8.0), R = p.r;
        float a = (float) Mth.clamp(1 - age / p.life, 0, 1);
        if (age < 5) {   // a white-hot flash that swallows the view, then the heat wave
            GravityFxClient.gglow(m, cam, p.c, R * (0.8 + age * 0.5), (float) (1 - age / 5), HOT);
            GravityFxClient.gglow(m, cam, p.c, R * 2.4, (float) (1 - age / 5) * 0.35F, WHITE);
        }
        Vec3[] axes = {UP, new Vec3(1, 0.3, 0).normalize(), new Vec3(0, 0.3, 1).normalize()};
        for (int k = 0; k < 3; k++) GravityFxClient.ring(m, cam, p.c, axes[k], R * FxBase.smooth(q), 0.12, k == 0 ? WHITE : ICE, a);
        // the black shock-ring on the ground
        Vec3 g = p.u != null && p.u.lengthSqr() > 0 ? p.u.add(0, 0.05, 0) : p.c.add(0, -1, 0);
        double gr = R * 1.2 * FxBase.smooth(q);
        int N = 40;
        for (int i = 0; i < N; i++) {
            double a0 = i * TAU / N, a1 = (i + 1) * TAU / N;
            Vec3 i0 = g.add(Math.cos(a0) * gr * 0.8, 0, Math.sin(a0) * gr * 0.8), i1 = g.add(Math.cos(a1) * gr * 0.8, 0, Math.sin(a1) * gr * 0.8);
            Vec3 o0 = g.add(Math.cos(a0) * gr, 0, Math.sin(a0) * gr), o1 = g.add(Math.cos(a1) * gr, 0, Math.sin(a1) * gr);
            FxBase.quad(vc, m, n, cam, i0, i1, o1, o0, BLACK, a * 0.2F, a * 0.2F, a * 0.85F, a * 0.85F);
            FxBase.quad(vc, m, n, cam, o0, o1, i1, i0, BLACK, a * 0.85F, a * 0.85F, a * 0.2F, a * 0.2F);
        }
        GravityFxClient.ring(m, cam, g, UP, gr, 0.06, WHITE, a);
        // sparks flung out, vectors all
        for (int i = 0; i < 16; i++) {
            double s = p.a1 + i * 3.7;
            Vec3 d = new Vec3(hash(s) - 0.5, hash(s + 1) * 0.8 - 0.2, hash(s + 2) - 0.5).normalize();
            double r0 = R * 0.3 * q, r1 = R * (0.5 + 0.9 * q);
            arrow(vc, m, n, cam, p.c.add(d.scale(r0)), p.c.add(d.scale(r1)), 0.035, a, true);
        }
    }

    // ------------------------------------------------------------------ 5 Wind Vector's column
    private static void column(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age, double t) {
        float a = (float) (Mth.clamp(age / 6, 0, 1) * Mth.clamp((p.life - age) / 10, 0, 1));
        double R = p.r * 0.35, H = 4.5;
        for (int band = 0; band < 4; band++) {   // black and white bands wrung up the column
            int N = 26;
            Vec3[] pts = new Vec3[N];
            double[] w = new double[N];
            float[] al = new float[N];
            for (int i = 0; i < N; i++) {
                double u = i / (double) (N - 1), y = u * H;
                double an = band * TAU / 4 + u * 7 - t * 0.55;
                double rr = R * (0.45 + 0.75 * u);
                pts[i] = p.c.add(Math.cos(an) * rr, y, Math.sin(an) * rr);
                w[i] = 0.09 + 0.12 * u;
                al[i] = a * (float) Math.sin(u * Math.PI * 0.95 + 0.1);
            }
            if (band % 2 == 0) sstrip(vc, m, n, cam, pts, w, al, BLACK);
            else GravityFxClient.gstrip(m, cam, pts, w, al, WHITE);
        }
        // dust round its foot, and streaks pulled in
        GravityFxClient.ring(m, cam, p.c.add(0, 0.08, 0), UP, R * 1.6 + 0.2 * Math.sin(t * 0.3), 0.35, ICE, a * 0.4F);
        for (int i = 0; i < 8; i++) {
            double ph = ((t * 0.05 + i / 8.0) % 1.0), an = i * TAU / 8 + t * 0.05;
            double r0 = p.r * (1 - ph) + R, r1 = r0 - 1.2;
            Vec3 a0 = p.c.add(Math.cos(an) * r0, 0.5 + i % 3 * 0.8, Math.sin(an) * r0), a1 = p.c.add(Math.cos(an + 0.3) * Math.max(R, r1), 0.8 + i % 3 * 0.8, Math.sin(an + 0.3) * Math.max(R, r1));
            arrow(vc, m, n, cam, a0, a1, 0.025, a * (float) Math.sin(ph * Math.PI), true);
        }
    }

    // ------------------------------------------------------------------ 6 Vector Absolute's black jets
    private static void jets(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Minecraft mc, FxPacket p, double age, double t, float pt) {
        Entity e = mc.level.getEntity((int) p.v.x);
        Vec3 f = at(mc, p, pt);
        if (e == null || f == null || e.isInvisible()) return;
        boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
        float a = (float) (Mth.clamp(age / 4, 0, 1) * Mth.clamp((p.life - age) / 4, 0, 1));
        float yaw = (e instanceof net.minecraft.world.entity.LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 root = f.add(0, e.getBbHeight() * 0.75, 0).subtract(fwd.scale(0.3));
        double grow = Math.min(1, age / 6);
        boolean calm = p.a0 > 0;   // worn, not Vector Absolute: the wings rest, folded smaller, stirring slowly
        double S = calm ? 0.55 : 1;
        if (calm) t *= 0.45;
        for (int side = -1; side <= 1; side += 2) {
            int N = 9;
            Vec3[] pts = new Vec3[N];
            double[] w = new double[N];
            float[] al = new float[N];
            for (int i = 0; i < N; i++) {
                double u = i / (double) (N - 1) * grow;
                double flutter = Math.sin(t * 0.9 + u * 6 + side) * 0.25 * u;
                double jag = (hash(Math.floor(t / 2) + i * 3.1 + side) - 0.5) * 0.45 * u;   // ragged, re-torn every other tick
                pts[i] = root.add(right.scale(side * (0.2 + 3.6 * u) * S)).subtract(fwd.scale((0.4 + 1.6 * u) * S)).add(0, (0.3 + 2.4 * u - 0.8 * u * u + flutter * 1.6) * S, 0).add(fwd.scale(jag * S)).add(0, jag * 0.6 * S, 0);
                w[i] = (0.38 - 0.3 * u) * (self ? 0.6 : 1) * (calm ? 0.7 : 1);
                al[i] = a * (float) (1 - 0.35 * u);
            }
            sstrip(vc, m, n, cam, pts, w, al, BLACK);
            for (int tw = 0; tw < 2; tw++) {   // tornado strands twisting round the jet, thrashing
                Vec3[] q = new Vec3[N];
                double[] wq = new double[N];
                for (int i = 0; i < N; i++) {
                    double u = i / (double) (N - 1) * grow, an = t * 0.8 + u * 9 + tw * Math.PI + side;
                    Vec3 along = i < N - 1 ? pts[i + 1].subtract(pts[i]) : pts[i].subtract(pts[i - 1]);
                    Vec3[] fr = frame(along.lengthSqr() < 1e-6 ? UP : along.normalize());
                    double rr = (0.18 + 0.35 * u) * (self ? 0.6 : 1) * S;
                    q[i] = pts[i].add(fr[0].scale(Math.cos(an) * rr)).add(fr[1].scale(Math.sin(an) * rr));
                    wq[i] = (0.12 - 0.08 * u) * (self ? 0.6 : 1);
                }
                sstrip(vc, m, n, cam, q, wq, al, BLACK);
            }
            double[] w2 = w.clone(); for (int i = 0; i < N; i++) w2[i] = 0.035;
            GravityFxClient.gstrip(m, cam, pts, w2, al, WHITE);
            for (int s = 0; s < 3; s++) {   // shards flicked off the tip
                double ph = ((t * 0.12 + s / 3.0) % 1.0);
                Vec3 tip = pts[N - 1].add(right.scale(side * ph * 1.2)).add(0, ph * 0.8 - s * 0.3, 0).subtract(fwd.scale(ph * 0.6));
                Vec3 d = right.scale(side).add(0, 0.5, 0).normalize();
                sseg(vc, m, n, cam, tip, tip.add(d.scale(0.35)), 0.08 * (1 - ph), a * (float) (1 - ph), 0, BLACK);
            }
        }
    }

    // ------------------------------------------------------------------ 7 a step on the air
    private static void step(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        double q = age / p.life;
        float a = (float) (1 - q);
        double r = 0.8 + 1.8 * FxBase.smooth(Math.min(1, q * 2));
        Vec3 prev = null;
        for (int i = 0; i <= 6; i++) {   // a hexagon of compressed air, snapping out
            double an = i * TAU / 6 + 0.5;
            Vec3 c = p.c.add(Math.cos(an) * r, 0.05, Math.sin(an) * r);
            if (prev != null) { GravityFxClient.gseg(m, cam, prev, c, 0.1, a, a, WHITE); sseg(vc, m, n, cam, prev, c, 0.16, a * 0.6F, a * 0.6F, BLACK); }
            prev = c;
        }
        for (int i = 0; i < 9; i++) {   // the ground cracked out from the stamp, black and jagged
            double an = p.a1 + i * TAU / 9 + (hash(i + p.a1) - 0.5) * 0.4;
            Vec3 prev2 = p.c.add(Math.cos(an) * 0.3, 0.04, Math.sin(an) * 0.3);
            double grow = Math.min(1, age / 3);
            for (int k = 1; k <= 4; k++) {
                double rr = (0.3 + 0.7 * k) * grow, aj = an + (hash(i * 7 + k + p.a1) - 0.5) * 0.5;
                Vec3 nx = p.c.add(Math.cos(aj) * rr, 0.04, Math.sin(aj) * rr);
                sseg(vc, m, n, cam, prev2, nx, 0.09 * (1 - k * 0.15), a, a, BLACK);
                prev2 = nx;
            }
        }
        Vec3 d = p.d.normalize();
        for (int i = 0; i < 4; i++) {   // the vectors you kicked down and back
            double an = i * TAU / 4 + 0.8;
            Vec3 o = p.c.add(Math.cos(an) * 0.4, 0.3, Math.sin(an) * 0.4);
            arrow(vc, m, n, cam, o, o.subtract(d.scale(0.8 + q)).add(0, -0.6 - q, 0), 0.03, a, true);
        }
    }

    // ------------------------------------------------------------------ 8 the turning field round you
    private static void field(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, Minecraft mc, FxPacket p, double age, double t, float pt) {
        Vec3 f = at(mc, p, pt);
        if (f == null) return;
        Entity e = mc.level.getEntity((int) p.v.x);
        boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
        float a = (float) (Mth.clamp(age / 5, 0, 1) * Mth.clamp((p.life - age) / 6, 0, 1)) * (self ? 0.5F : 0.85F);
        Vec3 c = f.add(0, 1.0, 0);
        double R = p.r;
        for (int k = 0; k < 3; k++) {   // the air bent round you: a faint, wobbling bubble
            Vec3 ax = new Vec3(Math.sin(t * 0.02 + k * 2), 1, Math.cos(t * 0.017 + k)).normalize();
            Vec3[] fr = frame(ax);
            int N = 36;
            Vec3[] pts = new Vec3[N + 1];
            double[] w = new double[N + 1];
            float[] al = new float[N + 1];
            for (int i = 0; i <= N; i++) {
                double an = i * TAU / N, wob = 1 + 0.05 * Math.sin(an * 4 + t * 0.4 + k);
                pts[i] = c.add(fr[0].scale(Math.cos(an) * R * wob)).add(fr[1].scale(Math.sin(an) * R * wob));
                w[i] = 0.02; al[i] = a * 0.35F;
            }
            GravityFxClient.gstrip(m, cam, pts, w, al, ICE);
        }
        for (int i = 0; i < 12; i++) {   // vectors sliding over a sphere round you
            double lat = (hash(i * 1.7) - 0.5) * 2.4, lon = i * 2.399 + t * (0.05 + 0.03 * hash(i));
            double lon2 = lon + 0.35;
            Vec3 a0 = c.add(Math.cos(lat) * Math.cos(lon) * R, Math.sin(lat) * R, Math.cos(lat) * Math.sin(lon) * R);
            Vec3 a1 = c.add(Math.cos(lat) * Math.cos(lon2) * R, Math.sin(lat) * R, Math.cos(lat) * Math.sin(lon2) * R);
            arrow(vc, m, n, cam, a0, a1, 0.025, a, true);
        }
    }

    // ------------------------------------------------------------------ 9 a bundle of vectors
    private static void bundle(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, FxPacket p, double age) {
        Vec3 d = p.d.normalize();
        Vec3[] f = frame(d);
        float a = (float) Mth.clamp((p.life - age) / 4.0, 0, 1);
        int k = Math.max(1, (int) p.a0);
        double go = Math.min(1, age / 3.0);
        for (int i = 0; i < k; i++) {
            Vec3 o = p.c.add(f[0].scale((hash(p.a1 + i) - 0.5) * 2 * p.r2)).add(f[1].scale((hash(p.a1 + i + 9) - 0.5) * 2 * p.r2));
            arrow(vc, m, n, cam, o.subtract(d.scale(p.r * 0.4)), o.add(d.scale(p.r * (0.6 * go))), 0.03, a, true);
        }
    }
}
