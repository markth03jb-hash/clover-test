package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Stars of the Wind Grimoire's Stellar Half (server/Stars, FxPacket shape 111): a white-hot point with a gold glow and
 * soft rays - four long and four short - that twinkle and turn slowly, always facing you; a big star is larger and
 * wears a slow ring. Constellation lines are pale blue; lances are gold streaks with a white core; shots are small
 * darts of light; a burst is a flash with rays thrown out. Living motes of gold drift off every star.
 */
public final class StarFxClient {
    private StarFxClient() {}

    static final float[] CORE = {1F, 0.99F, 0.93F}, GOLD = {1F, 0.78F, 0.38F}, SKY = {0.45F, 0.65F, 1F}, PALE = {1F, 0.94F, 0.75F};
    private static final double TAU = Math.PI * 2;

    private static final class S {
        Vec3 from, to;
        double born, moveAt, moveEnd, until, dying = -1;
        float size;
        boolean big;
        S(FxPacket p, double now) { from = to = p.c; born = now; moveAt = moveEnd = now; until = now + p.life; size = p.r; big = p.a0 > 0; }
        Vec3 at(double now) {
            if (now >= moveEnd || moveEnd <= moveAt) return to;
            double k = (now - moveAt) / (moveEnd - moveAt);
            k = k * k * (3 - 2 * k);
            return from.add(to.subtract(from).scale(k));
        }
    }

    private static final class L {
        final FxPacket p;
        final double born;
        L(FxPacket p, double born) { this.p = p; this.born = born; }
    }

    private static final Map<Integer, S> STARS = new HashMap<>();
    private static final List<L> LIVE = new ArrayList<>();
    private static final Map<Integer, Double> FORM = new HashMap<>();   // Star Form: player id -> until
    private static long lastEmit = Long.MIN_VALUE;

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime();
        switch ((int) p.h) {
            case 0 -> { if (STARS.size() > 200) STARS.clear(); STARS.put(p.id, new S(p, now)); }
            case 1 -> { S s = STARS.get(p.id); if (s != null) s.dying = now; }
            case 6 -> { S s = STARS.get(p.id); if (s != null) { s.from = s.at(now); s.to = p.d; s.moveAt = now; s.moveEnd = now + p.life; } }
            case 8 -> {   // Stellar Spirit Dive: star dust shimmering off the wind wings, behind both shoulders
                ThreadLocalRandom r = ThreadLocalRandom.current();
                Vec3 look = p.d.lengthSqr() > 1e-4 ? p.d.normalize() : new Vec3(0, 0, 1);
                Vec3 side = new Vec3(-look.z, 0, look.x).normalize(), back = p.c.subtract(look.scale(0.5));
                for (int i = 0; i < 6; i++) {
                    double sd = (i % 2 == 0 ? 1 : -1) * r.nextDouble(0.3, 1.8);
                    Vec3 at = back.add(side.scale(sd)).add(0, r.nextDouble(-0.3, 0.9) + Math.abs(sd) * 0.25, 0);
                    DarkSmoke.moteTinted(at, look.scale(-0.04).add(0, r.nextDouble(-0.01, 0.02), 0), (float) r.nextDouble(0.03, 0.06), r.nextInt(14, 26),
                            1F, r.nextBoolean() ? 0.9F : 0.78F, r.nextBoolean() ? 0.6F : 0.35F, true);
                }
            }
            case 10 -> { if (p.life > 0) FORM.put(p.id, now + p.life); else FORM.remove(p.id); }   // Star Form on a player
            case 11 -> PolarNightClient.start(p.c, p.life);
            case 12 -> {   // Twin Sky: the star crown and mantle, and Gale Form's wings, both at once
                if (p.life > 0) { FORM.put(p.id, now + p.life); FxRenderer.SPIRIT.put(p.id, new double[]{now, now + p.life}); }
                else { FORM.remove(p.id); double[] f = FxRenderer.SPIRIT.get(p.id); if (f != null) f[1] = Math.min(f[1], now); }
            }   // Polar Night: the sky darkens
            default -> { if (LIVE.size() > 300) LIVE.remove(0); LIVE.add(new L(p, now)); }
        }
    }

    static void clear() { STARS.clear(); LIVE.clear(); }

    static void draw(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 cam, double now, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { clear(); return; }
        double t = now + pt;
        for (var ent : mc.level.entitiesForRendering()) {   // three small stars turning round every Star Double
            if (!(ent instanceof com.ironspellgrimoire.entity.StarDouble d) || !d.isAlive() || d.distanceToSqr(cam) > 64 * 64) continue;
            Vec3 c = d.getPosition(pt).add(0, 1.2, 0);
            for (int i = 0; i < 3; i++) {
                double ang = t * 0.06 + i * TAU / 3;
                star(m, cam, c.add(Math.cos(ang) * 0.95, Math.sin(t * 0.05 + i * 2) * 0.35, Math.sin(ang) * 0.95), 0.12, 0.95F, t, d.getId() * 3 + i, false);
            }
        }
        for (Iterator<Map.Entry<Integer, Double>> it = FORM.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Double> en = it.next();
            if (t > en.getValue()) { it.remove(); continue; }
            if (mc.level.getEntity(en.getKey()) instanceof net.minecraft.world.entity.player.Player pl
                    && !(pl == mc.player && mc.options.getCameraType().isFirstPerson())) starForm(m, cam, pl, pt, t);
        }
        if (STARS.isEmpty() && LIVE.isEmpty()) return;
        boolean emit = (long) now != lastEmit;
        if (emit) lastEmit = (long) now;
        for (Iterator<Map.Entry<Integer, S>> it = STARS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, S> en = it.next();
            S s = en.getValue();
            double end = s.dying >= 0 ? s.dying + 8 : s.until + 8;
            if (t > end) { it.remove(); continue; }
            float a = (float) (Mth.clamp((t - s.born) / 6, 0, 1) * Mth.clamp((end - t) / 8, 0, 1));
            Vec3 c = s.at(t);
            star(m, cam, c, s.size, a, t, en.getKey(), s.big);
            if (emit && ThreadLocalRandom.current().nextInt(s.big ? 2 : 4) == 0) {   // gold motes drifting off it
                ThreadLocalRandom r = ThreadLocalRandom.current();
                DarkSmoke.moteTinted(c.add(r.nextDouble(-0.2, 0.2), r.nextDouble(-0.2, 0.2), r.nextDouble(-0.2, 0.2)),
                        new Vec3(r.nextDouble(-0.015, 0.015), r.nextDouble(0.004, 0.02), r.nextDouble(-0.015, 0.015)), (float) r.nextDouble(0.03, 0.05), r.nextInt(20, 40), 1F, 0.82F, 0.45F, true);
            }
        }
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            L l = LIVE.get(i);
            double age = t - l.born;
            FxPacket p = l.p;
            if (age > p.life + 2) { LIVE.remove(i); continue; }
            float k = (float) Mth.clamp(age / Math.max(1, p.life), 0, 1);
            switch ((int) p.h) {
                case 2 -> {   // a constellation line: fades in, shimmers, fades out
                    float a = (float) (Mth.clamp(age / 5, 0, 1) * Mth.clamp((p.life - age) / 6, 0, 1)) * (0.75F + 0.25F * (float) Math.sin(t * 0.4 + p.c.x));
                    double w = p.r > 0 ? p.r : 0.05;
                    GravityFxClient.gseg(m, cam, p.c, p.d, w * 3, a * 0.25F, a * 0.25F, SKY);
                    GravityFxClient.gseg(m, cam, p.c, p.d, w, a * 0.9F, a * 0.9F, SKY);
                    GravityFxClient.gseg(m, cam, p.c, p.d, w * 0.35, a, a, PALE);
                }
                case 3 -> {   // a lance: a streak running from c to d, its tail behind it
                    double head = Math.min(1, k * 1.6), tail = Math.max(0, head - 0.35);
                    Vec3 hd = p.c.lerp(p.d, head), tl = p.c.lerp(p.d, tail);
                    float a = (float) (1 - Math.max(0, k - 0.6) / 0.4);
                    GravityFxClient.gseg(m, cam, tl, hd, 0.42, 0, a * 0.45F, GOLD);
                    GravityFxClient.gseg(m, cam, tl, hd, 0.2, 0, a * 0.8F, GOLD);
                    GravityFxClient.gseg(m, cam, tl, hd, 0.09, 0, a, CORE);
                    GravityFxClient.gglow(m, cam, hd, 0.6, a * 0.9F, GOLD);
                    GravityFxClient.gglow(m, cam, hd, 0.22, a, CORE);
                    if (emit && head < 1) DarkSmoke.moteTinted(hd, Vec3.ZERO, 0.05F, 16, 1F, 0.8F, 0.4F, true);
                }
                case 4 -> {   // a shot of light
                    Vec3 hd = p.c.lerp(p.d, Math.min(1, k * 1.3)), tl = p.c.lerp(p.d, Math.max(0, k * 1.3 - 0.25));
                    float a = 1 - k * 0.6F;
                    GravityFxClient.gseg(m, cam, tl, hd, 0.06, 0, a, PALE);
                    GravityFxClient.gglow(m, cam, hd, 0.16, a, GOLD);
                }
                case 5 -> {   // a burst: a flash, a ring thrown out, rays
                    float a = 1 - k;
                    double r = p.r * (0.3 + 0.7 * Math.sqrt(k));
                    GravityFxClient.gglow(m, cam, p.c, r * 0.8, a * 0.9F, GOLD);
                    GravityFxClient.gglow(m, cam, p.c, r * 0.3, a, CORE);
                    star(m, cam, p.c, p.r * 0.6 * (1 - k * 0.5), a, t, (int) (p.c.x * 13 + p.c.z * 7), true);
                    if (emit && age < 4) for (int j = 0; j < 12; j++) {
                        ThreadLocalRandom rr = ThreadLocalRandom.current();
                        Vec3 v = new Vec3(rr.nextDouble(-1, 1), rr.nextDouble(-0.4, 1), rr.nextDouble(-1, 1)).normalize().scale(rr.nextDouble(0.15, 0.4));
                        DarkSmoke.moteTinted(p.c, v, 0.06F, rr.nextInt(18, 30), 1F, 0.85F, 0.45F, true);
                    }
                }
                case 7 -> {   // a star-step: a fading streak where you went
                    float a = 1 - k;
                    GravityFxClient.gseg(m, cam, p.c.add(0, 1, 0), p.d.add(0, 1, 0), 0.35 * a, a * 0.5F, a * 0.8F, GOLD);
                    GravityFxClient.gseg(m, cam, p.c.add(0, 1, 0), p.d.add(0, 1, 0), 0.08, a * 0.8F, a, CORE);
                }
                default -> {}
            }
        }
    }

    /**
     * Star Form's own look (the halo is the stars themselves): a gold circlet floating over the head with five small
     * stars on it, and a mantle of night falling from the shoulders - pale-blue lines sown with twinkling points.
     */
    static void starForm(Matrix4f m, Vec3 cam, net.minecraft.world.entity.player.Player p, float pt, double t) {
        Vec3 base = p.getPosition(pt);
        double h = p.getBbHeight();
        double by = Math.toRadians(Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
        Vec3 fw = new Vec3(-Math.sin(by), 0, Math.cos(by)), lf = new Vec3(Math.cos(by), 0, Math.sin(by));
        Vec3 crown = base.add(0, h + 0.38 + Math.sin(t * 0.08) * 0.03, 0);
        Vec3 prev = null;
        for (int k = 0; k <= 20; k++) {
            double a = TAU * k / 20;
            Vec3 q = crown.add(fw.scale(Math.cos(a) * 0.32)).add(lf.scale(Math.sin(a) * 0.32));
            if (prev != null) GravityFxClient.gseg(m, cam, prev, q, 0.03, 0.9F, 0.9F, GOLD);
            prev = q;
        }
        for (int k = 0; k < 5; k++) {
            double a = TAU * k / 5 + t * 0.03;
            star(m, cam, crown.add(fw.scale(Math.cos(a) * 0.32)).add(lf.scale(Math.sin(a) * 0.32)).add(0, 0.08, 0), 0.07, 0.95F, t, p.getId() * 5 + k, false);
        }
        for (int r = -3; r <= 3; r++) {   // the mantle of night
            Vec3 top = base.add(0, h * 0.8, 0).add(lf.scale(r * 0.08)).subtract(fw.scale(0.17));
            Vec3 last = top;
            for (int k = 1; k <= 6; k++) {
                double s = k / 6.0, wave = Math.sin(t * 0.18 - k * 0.8 + r) * 0.05 * s;
                Vec3 q = top.add(0, -h * 0.7 * s, 0).subtract(fw.scale(0.05 + s * s * 0.3)).add(lf.scale(r * 0.035 * s + wave));
                GravityFxClient.gseg(m, cam, last, q, 0.03, 0.3F, 0.3F, SKY);
                if ((k + r) % 3 == 0) GravityFxClient.gglow(m, cam, q, 0.05, 0.6F + 0.4F * (float) Math.sin(t * 0.3 + k * 2 + r), PALE);
                last = q;
            }
        }
    }

    /** One star: core, glow, rays (four long, four short) facing you, turning slowly and twinkling. */
    static void star(Matrix4f m, Vec3 cam, Vec3 c, double size, float a, double t, int seed, boolean big) {
        if (a <= 0.01F) return;
        Vec3 view = c.subtract(cam);
        if (view.lengthSqr() < 1e-6) return;
        Vec3 v = view.normalize();
        Vec3 u = Math.abs(v.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = v.cross(u).normalize(), up = right.cross(v).normalize();
        float tw = (float) (0.8 + 0.2 * Math.sin(t * 0.37 + seed * 1.7) * Math.sin(t * 0.11 + seed));
        double spin = t * 0.01 + seed;
        GravityFxClient.gglow(m, cam, c, size * 2.4, a * 0.35F * tw, GOLD);
        GravityFxClient.gglow(m, cam, c, size * 0.9, a * 0.8F, GOLD);
        GravityFxClient.gglow(m, cam, c, size * 0.35, a, CORE);
        for (int i = 0; i < 8; i++) {
            double ang = spin + i * TAU / 8;
            double len = size * (i % 2 == 0 ? 3.4 : 1.7) * tw;
            Vec3 d = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            GravityFxClient.gseg(m, cam, c, c.add(d.scale(len)), size * 0.09, a * 0.9F, 0, PALE);
            GravityFxClient.gseg(m, cam, c, c.add(d.scale(len * 0.75)), size * 0.22, a * 0.35F, 0, GOLD);
        }
        if (big) {   // a slow ring round a big star
            int seg = 32;
            double rr = size * 2.2;
            for (int i = 0; i < seg; i++) {
                double a0 = t * 0.02 + i * TAU / seg, a1 = a0 + TAU / seg;
                if (i % 4 == 3) continue;
                Vec3 p0 = c.add(right.scale(Math.cos(a0) * rr)).add(up.scale(Math.sin(a0) * rr)), p1 = c.add(right.scale(Math.cos(a1) * rr)).add(up.scale(Math.sin(a1) * rr));
                GravityFxClient.gseg(m, cam, p0, p1, size * 0.05, a * 0.7F, a * 0.7F, GOLD);
            }
        }
    }
}
