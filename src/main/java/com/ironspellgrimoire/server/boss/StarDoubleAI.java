package com.ironspellgrimoire.server.boss;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.boss.BossKit.*;
import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.entity.StarDouble;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Star Double's fight (the Wind Grimoire's Stellar chapter): your shape in night and starlight, fighting with stars.
 * <ul>
 *   <li>Star Seeds: three stars set round you (four below half); every star it has out shoots a small dart of light at
 *       you every two seconds - the dart flies, so a step aside dodges it (3 each).</li>
 *   <li>Star Lances: a line drawn from every star to you, then a lance down each (6 each).</li>
 *   <li>Star Step: it steps to one of its stars.</li>
 *   <li>Below half: up to eight stars, and it acts faster.</li>
 * </ul>
 * Every move is shown before it lands. Nothing breaks blocks.
 */
public final class StarDoubleAI {
    private StarDoubleAI() {}

    private static final String WHO = "Star Double";
    private static final ChatFormatting COL = ChatFormatting.GOLD;
    public static final float SHOT = 3f, LANCE = 6f;
    public static final int STAR_LIFE = 400;

    public static int max(StarDouble b) { return b.phase() >= 2 ? 8 : 6; }

    public static void tick(StarDouble b) {
        ServerLevel sl = (ServerLevel) b.level();
        Player t = target(b);
        shots(b, sl, t);
        if (t == null) { b.getNavigation().stop(); return; }
        if (b.tickCount == 20) say(b, WHO, COL, "You've only ever looked at the wind. Look up.");
        b.getLookControl().setLookAt(t, 30, 30);
        if (b.busy > 0) { b.busy--; return; }
        keep(b, t, 9);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<java.util.function.ToIntBiFunction<StarDouble, Player>> pool = new ArrayList<>();
        int n = Stars.count(b.getUUID());
        if (n < max(b)) { pool.add(StarDoubleAI::seeds); pool.add(StarDoubleAI::seeds); }
        if (n >= 2) { pool.add(StarDoubleAI::lances); pool.add(StarDoubleAI::lances); }
        if (n >= 1 && (b.distanceTo(t) < 5 || r.nextInt(3) == 0)) pool.add(StarDoubleAI::step);
        if (pool.isEmpty()) pool.add(StarDoubleAI::seeds);
        int took = pool.get(r.nextInt(pool.size())).applyAsInt(b, t);
        b.busy = took + (b.phase() == 1 ? 26 : 16);
    }

    /** Every star it has out shoots a dart of light at you every two seconds; the dart flies, so a step aside dodges it. */
    public static void shots(StarDouble b, ServerLevel sl, Player t) {
        if (t == null || !ok(b)) return;
        long now = sl.getGameTime();
        for (Stars.Star s : Stars.of(b.getUUID())) {
            if (now < s.nextShot) continue;
            s.nextShot = now + 40;
            if (s.pos.distanceTo(t.position()) > 20) continue;
            Vec3 aim = t.position().add(0, 1, 0);
            Stars.shot(sl, s.pos, aim);
            AstaFx.later(7, () -> {
                if (!ok(b)) return;
                for (Player p : near(b, aim, 1.2)) hurt(b, p, SHOT);
            });
        }
    }

    public static int seeds(StarDouble b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int T = 12, k = b.phase() >= 2 ? 4 : 3;
        charge(b, Fx.GOLD, T);
        Vec3 hand = b.position().add(0, 1.6, 0);
        for (int i = 0; i < k; i++) {
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(4, 8);
            Vec3 g = ground(sl, t.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            Vec3 at = g.add(0, r.nextDouble(2.5, 4), 0);
            int tt = T + i * 3;
            AstaFx.later(tt, () -> {
                if (!ok(b)) return;
                Stars.shot(sl, hand, at);
                Stars.Star s = Stars.place(sl, b.getUUID(), at, STAR_LIFE, false, max(b));
                s.nextShot = sl.getGameTime() + 30;
            });
        }
        AstaFx.later(T, () -> sl.playSound(null, b.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.6f, 1.6f));
        return T + k * 3 + 4;
    }

    public static int lances(StarDouble b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        int T = 16;
        charge(b, Fx.GOLD, T);
        Vec3 aim = t.position().add(0, 1, 0);
        List<Stars.Star> stars = new ArrayList<>(Stars.of(b.getUUID()));
        for (Stars.Star s : stars) {
            Vec3 from = s.pos, dir = aim.subtract(from).normalize(), to = from.add(dir.scale(Math.max(6, from.distanceTo(aim) + 4)));
            Stars.line(sl, from, to, 0.03f, T);   // the line it will run down
            AstaFx.later(T, () -> {
                if (!ok(b)) return;
                Stars.lance(sl, from, to);
                for (Player p : along(b, from, to, 1.0)) hurt(b, p, LANCE);
            });
        }
        AstaFx.later(T, () -> sl.playSound(null, b.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 1.4f, 1.5f));
        return T + 6;
    }

    public static int step(StarDouble b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Stars.Star> stars = Stars.of(b.getUUID());
        if (stars.isEmpty()) return 4;
        Stars.Star pick = stars.get(r.nextInt(stars.size()));
        int T = 8;
        b.setPose(P_DASH);
        warnCircle(sl, ground(sl, pick.pos), 1.4f, T);
        Vec3 from = b.position();
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            Vec3 to = SpaceFx.safe(sl, ground(sl, pick.pos), b);
            if (to == null) return;
            Stars.step(sl, from, to);
            Vec3 face = flat(t.position().subtract(to));
            SpaceFx.move(b, to, (float) Math.toDegrees(Math.atan2(-face.x, face.z)));
            Stars.burst(sl, to.add(0, 1, 0), 1.2f);
            sl.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 1.6f);
        });
        return T + 4;
    }

    public static void onHurt(StarDouble b, DamageSource src, float amount) {
        if (src.getEntity() instanceof Player p && valid(b, p)) b.focus = p.getUUID();
    }

    public static void phase(StarDouble b, int phase) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setTransforming(40);
        b.setPose(P_ROAR);
        say(b, WHO, COL, "Half a sky is still a sky. Here is the rest of it.");
        Vec3 c = b.position();
        AstaFx.later(20, () -> {
            Stars.burst(sl, c.add(0, 1.5, 0), 4f);
            FxSend.impactFrame(sl, c.add(0, 1.5, 0), 4, FxSend.FRAME_GOLD, 28);
            sl.playSound(null, b.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4f, 1.2f);
        });
    }

    public static void dying(StarDouble b, int t) {
        ServerLevel sl = (ServerLevel) b.level();
        if (t == 1) {
            say(b, WHO, COL, "...Then carry both skies. Wind by day, stars by night.");
            for (Stars.Star s : new ArrayList<>(Stars.of(b.getUUID()))) Stars.move(s, b.position().add(0, 1.2, 0), 16);
        }
        if (t == 18) { Stars.clear(b.getUUID()); Stars.burst(sl, b.position().add(0, 1.2, 0), 3f); }
    }
}
