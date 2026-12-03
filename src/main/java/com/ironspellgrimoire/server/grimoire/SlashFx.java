package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.progression.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The Slash Grimoire - cutting magic that cuts anything (after the anime's green, grinning blade-captain; every name and
 * look here is original). Lines of green edge with a white-hot core hang in the air for a heartbeat - then the world
 * splits along them. Drawn by client/SlashFxClient (FxPacket shape 110).
 *
 *  1 Hairline         (phantom_slash)     - one hair-thin line across 20 blocks ahead; the air holds still, then everything on it splits
 *  2 Mantis Crescent  (crescent_cut)      - a wide green crescent flies 22 blocks through everything; it leaves its cuts hanging,
 *                                           and they open again half a second later
 *  3 Behind You       (shadow_step_slash) - you are behind the foe you aim at (18 blocks) before it turns; an X opens on it
 *  4 Mincing Sphere   (thousand_cuts)     - a ball of countless cuts where you aim: 16 slices in 1.6 s, drawing foes into it
 *  5 Reaper's Cross   (cross_reaper)      - you draw a giant X in the air ahead; then it tears outward through everything
 *  6 Hidden Wounds    (bleeding_edge)     - everything in a wide cone ahead carries a glowing scar; 2 s later they all burst open
 *  7 Cutting Carnival (ripper_frenzy)     - 15 s: you're a grinning blur - much faster, your blows open an extra cut, and cuts
 *                                           flicker round you, slicing whatever comes close
 *  8 Grim Harvest     (bloody_massacre)   - you dart through up to ten foes within 16, leaving lines in the air - back where you
 *                                           began, every cut opens at once, harder the more there were
 *
 * Passive "Open Wounds": every cut bleeds, and whatever is nearly dead takes 30% more (Moves.RIPPER).
 * Numbers (cooldown s / mana / power, in AddonSpellRegistry): 3/15/9, 6/25/12, 8/30/14, 12/40/3, 14/50/20, 16/45/8, 45/80/6, 75/120/18.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "iron_spell_grimoire")
public final class SlashFx {
    private SlashFx() {}
    private static final int R = Moves.RIPPER, S = Fx.SILVER, D = Fx.CRIMSON;

    // ================================================================== the client shapes (SlashFxClient, shape 110)
    private static com.ironspellgrimoire.network.FxPacket pk(int kind, Vec3 c, int life) {
        com.ironspellgrimoire.network.FxPacket p = new com.ironspellgrimoire.network.FxPacket();
        p.shape = (byte) 110; p.id = FxSend.nextId(); p.h = kind; p.c = c; p.life = life; p.v = new Vec3(-1, 0, 0);
        p.a1 = (float) (Math.random() * 1000);
        return p;
    }
    private static void send(ServerLevel sl, com.ironspellgrimoire.network.FxPacket p) { FxSend.sendNear(sl, p.c, p); }

    /** 0 a line of edge a to b: it hangs {@code hold} ticks, then splits apart (w = how thick). */
    public static void edge(ServerLevel sl, Vec3 a, Vec3 b, int hold, float w) { var p = pk(0, a, hold + 9); p.u = b; p.sweep = hold; p.r = w; send(sl, p); }
    /** 1 a crescent flying from c along d (up = its plane), r wide, speed blocks a tick, for life ticks. */
    public static void crescent(ServerLevel sl, Vec3 c, Vec3 d, Vec3 up, float r, float speed, int life) { var p = pk(1, c, life); p.d = d; p.u = up; p.r = r; p.speed = speed; send(sl, p); }
    /** 2 an X on c facing d, r big: faint for {@code delay} ticks, then it opens. */
    public static void cross(ServerLevel sl, Vec3 c, Vec3 d, float r, int delay) { var p = pk(2, c, delay + 10); p.d = d; p.r = r; p.sweep = delay; send(sl, p); }
    /** 3 a sphere of countless cuts at c, radius r. */
    public static void sphere(ServerLevel sl, Vec3 c, float r, int life) { var p = pk(3, c, life); p.r = r; send(sl, p); }
    /** 4 a giant X drawn in the air at c facing d, r long: drawn over {@code charge} ticks, then it tears. */
    public static void bigCross(ServerLevel sl, Vec3 c, Vec3 d, float r, int charge) { var p = pk(4, c, charge + 14); p.d = d; p.r = r; p.sweep = charge; send(sl, p); }
    /** 5 a glowing scar on an entity that bursts open after {@code burst} ticks. */
    public static void scar(ServerLevel sl, LivingEntity t, int burst) { var p = pk(5, t.position(), burst + 8); p.v = new Vec3(t.getId(), 0, 0); p.sweep = burst; p.r = t.getBbHeight(); send(sl, p); }
    /** 5 (held) a scar that only glows - Mark Prey: it never bursts. */
    public static void mark(ServerLevel sl, LivingEntity t, int life) { var p = pk(5, t.position(), life); p.v = new Vec3(t.getId(), 0, 0); p.sweep = life + 100; p.r = t.getBbHeight(); send(sl, p); }
    /** 6 the Carnival on a player: cuts flickering round them, afterimages behind. */
    public static void carnival(ServerLevel sl, ServerPlayer pl, int life) { var p = pk(6, pl.position(), life); p.v = new Vec3(pl.getId(), 0, 0); send(sl, p); }
    /** 7 a dart from a to b: a smear of afterimage. */
    public static void dart(ServerLevel sl, Vec3 a, Vec3 b) { var p = pk(7, a, 10); p.u = b; send(sl, p); }

    /** One hair-thin line of edge from a to b (the older shared look, kept for the awakening and the ultimate). */
    public static void line(ServerLevel sl, Vec3 a, Vec3 b, float w, int life) {
        FxSend.trail(sl, R, a, b, w, life);
        FxSend.trail(sl, S, a, b, w * 0.3f, Math.max(2, life - 1));
    }

    /** A cut across a point, along a direction, of the given half-length. */
    public static void cut(ServerLevel sl, Vec3 c, Vec3 along, float half, float w, int life) {
        Vec3 a = along.normalize();
        edge(sl, c.subtract(a.scale(half)), c.add(a.scale(half)), Math.max(1, life / 3), w * 10f);
    }

    private static Vec3 tilt(Vec3 rt, double k) { return rt.add(0, k, 0).normalize(); }

    // ================================================================== 1. Hairline
    public static void phantomSlash(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 dir = p.getLookAngle(), rt = rightOf(dir), eye = p.getEyePosition().add(0, -0.3, 0);
        Vec3 end = clip(sl, p, eye, eye.add(dir.scale(20)));
        Vec3 a = eye.add(dir.scale(1.2)).add(rt.scale(-0.4)), b = end.add(rt.scale(0.4));
        final int HOLD = 4;
        edge(sl, a, b, HOLD, 1f);   // the line hangs...
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 2.0f);
        AstaFx.later(HOLD, () -> {   // ...then everything on it splits
            if (!alive(p)) return;
            for (LivingEntity t : Kit.along(sl, p, eye, end, 1.2)) {
                Moves.hit(p, t, power * 1.3f, "phantom_slash", R);
                cut(sl, mid(t), tilt(rt, 0.4), 0.9f, 0.08f, 6);
            }
            FxSend.impactFrame(sl, eye.add(end.subtract(eye).scale(0.5)), 1, FxSend.FRAME_RIPPER_GREEN, 22);
            sound(sl, end, SoundEvents.PLAYER_ATTACK_CRIT, 0.8f, 1.9f);
            sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.5f);
        });
    }

    // ================================================================== 2. Mantis Crescent
    public static void crescentCut(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 dir = p.getLookAngle().normalize(), up = rightOf(dir).cross(dir).normalize();
        Vec3 start = p.getEyePosition().add(dir.scale(1.2)).add(0, -0.3, 0);
        Vec3 end = clip(sl, p, start, start.add(dir.scale(22)));
        double L = end.distanceTo(start);
        final float SPEED = 2.2f, W = 2.6f;
        int life = (int) Math.ceil(L / SPEED) + 2;
        crescent(sl, start, dir, rightOf(dir), W, SPEED, life);
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
        Set<UUID> hit = new HashSet<>();
        for (int k = 0; k < life; k++) {
            final int kk = k;
            AstaFx.later(k, () -> {
                if (!alive(p)) return;
                Vec3 c = start.add(dir.scale(Math.min(L, kk * SPEED)));
                for (LivingEntity t : Kit.near(sl, p, c, W)) {
                    if (!hit.add(t.getUUID())) continue;
                    Moves.hit(p, t, power * 1.2f, "crescent_cut", R);
                    Kit.push(t, dir, 0.5, 0.2);
                    Vec3 m = mid(t);
                    edge(sl, m.add(rightOf(dir).scale(-1.1)).add(up.scale(0.3)), m.add(rightOf(dir).scale(1.1)).add(up.scale(-0.3)), 10, 0.8f);   // it hangs there...
                    AstaFx.later(10, () -> {   // ...and opens again
                        if (!alive(p) || !t.isAlive()) return;
                        t.invulnerableTime = 0;
                        Moves.hit(p, t, power * 0.5f, "crescent_cut", R);
                    });
                }
            });
        }
    }

    // ================================================================== 3. Behind You
    public static void shadowStepSlash(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        LivingEntity t = aimed(p, 18, 22);
        Vec3 from = p.position();
        if (t == null) {   // nothing to step to: a blur forward, a cut at the end
            Vec3 d = flat(p.getLookAngle());
            Vec3 to = clip(sl, p, from.add(0, 0.5, 0), from.add(0, 0.5, 0).add(d.scale(8))).subtract(d.scale(0.5)).add(0, -0.5, 0);
            dart(sl, from.add(0, 1, 0), to.add(0, 1, 0));
            SpaceFx.move(p, to, p.getYRot());
            p.resetFallDistance();
            cross(sl, to.add(0, 1.2, 0).add(d.scale(1.2)), d, 1.2f, 2);
            for (LivingEntity e : Kit.near(sl, p, to.add(0, 1, 0).add(d.scale(1.2)), 2.5)) Moves.hit(p, e, power, "shadow_step_slash", R);
            sound(sl, to, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.6f);
            return;
        }
        Vec3 behind = SpaceFx.safe(sl, t.position().subtract(flat(t.getLookAngle()).scale(1.5)), p);
        if (behind == null) behind = SpaceFx.safe(sl, t.position().add(flat(t.position().subtract(from)).scale(1.5)), p);
        if (behind == null) return;
        final Vec3 bh = behind;
        Vec3 face = mid(t).subtract(bh);
        dart(sl, from.add(0, 1, 0), bh.add(0, 1, 0));
        SpaceFx.move(p, bh, (float) Math.toDegrees(Math.atan2(-face.x, face.z)));
        p.resetFallDistance();
        sound(sl, bh, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 2.0f);
        cross(sl, mid(t), flat(face), 1.3f, 4);
        BladeTrees.steppedBehind(p);   // (Ghost Step)
        AstaFx.later(4, () -> {   // it hasn't turned yet - and it's already cut
            if (!alive(p) || !t.isAlive()) return;
            Moves.hit(p, t, power * 1.6f, "shadow_step_slash", R);
            FxSend.impactFrame(sl, mid(t), 2, FxSend.FRAME_RIPPER_GREEN, 24);
            sound(sl, mid(t), SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 1.5f);
        });
    }

    // ================================================================== 4. Mincing Sphere
    public static void thousandCuts(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        LivingEntity t0 = aimed(p, 20, 14);
        Vec3 c = t0 != null ? mid(t0) : clip(sl, p, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(14)));
        final float RAD = 3.0f;
        final int N = 16, EVERY = 2, LIFE = N * EVERY + 4;
        sphere(sl, c, RAD, LIFE);
        sound(sl, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.9f);
        for (int k = 0; k < N; k++) {
            final int kk = k;
            AstaFx.later(2 + k * EVERY, () -> {
                if (!alive(p)) return;
                for (LivingEntity e : Kit.near(sl, p, c, RAD + 0.5)) {
                    e.invulnerableTime = 0;
                    Moves.hit(p, e, power, "thousand_cuts", R);
                    if (!isBossLike(e)) { Vec3 in = c.subtract(mid(e)); if (in.lengthSqr() > 0.6) Kit.push(e, in.normalize(), 0.12, 0.02); }
                }
                if (kk % 3 == 0) sound(sl, c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.6f + kk * 0.03f);
            });
        }
    }

    private static boolean isBossLike(LivingEntity e) { return e.getMaxHealth() >= 150; }

    // ================================================================== 5. Reaper's Cross
    public static void crossReaper(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 dir = flat(p.getLookAngle());
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, 0, 1);
        final Vec3 d = dir.normalize(), rt = rightOf(d);
        final Vec3 c = p.position().add(0, 1.4, 0).add(d.scale(3));
        final int CHARGE = 10;
        final float SIZE = 3.2f, REACH = 12f;
        bigCross(sl, c, d, SIZE, CHARGE);
        Moves.stance(p, 0, 0, -0.5, 0.6, 0, CHARGE);
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.6f);
        AstaFx.later(CHARGE / 2, () -> { if (alive(p)) sound(sl, c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.8f); });
        AstaFx.later(CHARGE, () -> {   // it tears outward: everything in the box ahead is cut twice over
            if (!alive(p)) return;
            Set<UUID> hit = new HashSet<>();
            for (LivingEntity t : Kit.near(sl, p, c.add(d.scale(REACH * 0.5)), REACH * 0.5 + 3)) {
                Vec3 o = mid(t).subtract(c);
                double along = o.dot(d), side = Math.abs(o.dot(rt)), h = Math.abs(o.y);
                if (along < -1 || along > REACH || side > SIZE + along * 0.25 || h > SIZE + 1 || !hit.add(t.getUUID())) continue;
                Moves.hit(p, t, power * 1.3f, "cross_reaper", R);
                Kit.push(t, d, 1.1, 0.35);
            }
            FxSend.impactFrame(sl, c, 3, FxSend.FRAME_RIPPER_GREEN, 30);
            FxSend.shake(sl, c, 0.6f, 8, 24);
            sound(sl, c, SoundEvents.PLAYER_ATTACK_CRIT, 1.3f, 0.9f);
            sound(sl, c, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.5f);
        });
    }

    // ================================================================== 6. Hidden Wounds
    public static void bleedingEdge(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 d = flat(p.getLookAngle());
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        d = d.normalize();
        final int BURST = 40;
        List<LivingEntity> marked = new ArrayList<>();
        for (LivingEntity t : Kit.near(sl, p, p.position().add(0, 1, 0), 14)) {
            Vec3 to = t.position().subtract(p.position());
            if (flat(to).normalize().dot(d) < 0.45) continue;   // a wide cone
            marked.add(t);
            Moves.hit(p, t, power * 0.3f, "bleeding_edge", R);   // a thin cut you hardly feel
            scar(sl, t, BURST);
        }
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.9f);
        edge(sl, p.getEyePosition().add(d.scale(1.5)).add(rightOf(d).scale(-2.5)), p.getEyePosition().add(d.scale(1.5)).add(rightOf(d).scale(2.5)), 3, 0.7f);
        AstaFx.later(BURST, () -> {   // ...and they open, all at once
            if (!alive(p)) return;
            for (LivingEntity t : marked) {
                if (!t.isAlive()) continue;
                t.invulnerableTime = 0;
                Moves.hit(p, t, power * (t.getHealth() < t.getMaxHealth() * 0.5f ? 2.4f : 1.8f), "bleeding_edge", R);
            }
            if (!marked.isEmpty()) sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.8f);
        });
    }

    // ================================================================== 7. Cutting Carnival (mode)
    public static final String CARNIVAL = "ripper_frenzy";
    public static void ripperFrenzy(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        int T = 300 + BladeTrees.carnivalBonus(p);
        Moves.stance(p, 0, 0, 0.35, 0, 0.6, T);
        carnival(sl, p, T);
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 1.8f);
        sound(sl, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.6f, 1.6f);
        p.getPersistentData().putFloat("isg_carnival_p", power);
        Moves.mode(p, CARNIVAL, T, 10, pl -> {   // cuts flicker round you, slicing whatever comes close
            ServerLevel s2 = pl.serverLevel();
            for (LivingEntity e : Kit.near(s2, pl, pl.position().add(0, 1, 0), 3.5)) {
                e.invulnerableTime = 0;
                Moves.hit(pl, e, power * 0.4f, "ripper_frenzy", R);
                cut(s2, mid(e), new Vec3(1, s2.random.nextDouble() - 0.5, s2.random.nextDouble() - 0.5), 0.8f, 0.07f, 5);
            }
        });
    }

    /** Cutting Carnival: your own blows open an extra cut, at 40%. */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onCarnivalHit(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || !Moves.inMode(p, CARNIVAL)) return;
        if (!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        LivingEntity t = e.getEntity();
        float extra = e.getAmount() * 0.4f;
        ServerLevel sl = p.serverLevel();
        AstaFx.later(3, () -> {
            if (!alive(p) || !t.isAlive()) return;
            t.invulnerableTime = 0;
            AstaFx.damage(p, t, extra, "ripper_frenzy");
            cut(sl, mid(t), new Vec3(1, 0.6, 0.2), 0.9f, 0.08f, 6);
        });
    }

    // ================================================================== 8. Grim Harvest
    /** Through up to ten foes within 16, one after another, leaving lines in the air; back where you began, every cut
     *  opens at once - harder the more there were. Surpassing Limits: Endless Night (in the Carnival: Ripper's Horizon). */
    public static void bloodyMassacre(ServerPlayer p, float power) {
        if (LimitBreak.active(p)) {
            if (Moves.inMode(p, CARNIVAL)) ripperHorizon(p, power);
            else AwakenFx.endlessNight(p, power);
            return;
        }
        ServerLevel sl = p.serverLevel();
        Vec3 origin = p.position();
        List<LivingEntity> foes = new ArrayList<>(Kit.near(sl, p, origin, 16));
        foes.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        if (foes.size() > 10) foes = foes.subList(0, 10);
        final List<LivingEntity> targets = foes;
        int n = targets.size();
        sound(sl, origin, SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 1.6f);
        if (n == 0) {
            Vec3 d = flat(p.getLookAngle());
            Vec3 to = clip(sl, p, origin.add(0, 0.5, 0), origin.add(0, 0.5, 0).add(d.scale(12))).subtract(d.scale(0.5)).add(0, -0.5, 0);
            dart(sl, origin.add(0, 1, 0), to.add(0, 1, 0));
            SpaceFx.move(p, to, p.getYRot());
            return;
        }
        final Vec3[] prev = {origin.add(0, 1, 0)};
        for (int i = 0; i < n; i++) {
            final LivingEntity t = targets.get(i);
            final int ii = i;
            AstaFx.later(4 + i * 2, () -> {
                if (!alive(p) || !t.isAlive()) return;
                Vec3 dest = SpaceFx.safe(sl, t.position().add(Math.cos(ii * 2.4) * 1.6, 0, Math.sin(ii * 2.4) * 1.6), p);
                if (dest == null) return;
                Vec3 face = mid(t).subtract(dest);
                dart(sl, prev[0], dest.add(0, 1, 0));
                SpaceFx.move(p, dest, (float) Math.toDegrees(Math.atan2(-face.x, face.z)));
                prev[0] = dest.add(0, 1, 0);
                Vec3 m = mid(t);
                int wait = 4 + (n - ii) * 2 + 6;
                edge(sl, m.add(-1.2, 0.9, -0.3), m.add(1.2, -0.9, 0.3), wait, 0.9f);   // these hang until the end
                edge(sl, m.add(-1.2, -0.9, 0.3), m.add(1.2, 0.9, -0.3), wait, 0.9f);
                sound(sl, dest, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.4f + ii * 0.05f);
            });
        }
        int end = 4 + n * 2 + 6;
        final float each = power * (1f + 0.1f * (n - 1));
        AstaFx.later(end, () -> {
            if (!alive(p)) return;
            Vec3 back = SpaceFx.safe(sl, origin, p);
            if (back != null) { dart(sl, prev[0], back.add(0, 1, 0)); SpaceFx.move(p, back, p.getYRot()); }
            for (LivingEntity t : targets) {
                if (!t.isAlive()) continue;
                t.invulnerableTime = 0;
                Moves.hit(p, t, each, "bloody_massacre", R);
            }
            FxSend.impactFrame(sl, origin.add(0, 1, 0), 5, FxSend.FRAME_RIPPER_GREEN, 44);
            FxSend.shake(sl, origin, 0.9f, 12, 44);
            sound(sl, origin, SoundEvents.PLAYER_ATTACK_CRIT, 1.4f, 0.8f);
            sound(sl, origin, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.2f);
        });
    }

    // ================================================================== Ultimate: Ripper's Horizon
    /**
     * Bloody Massacre cast while Ripper Frenzy is running AND in Surpassing Limits: Jack's ultimate, staged like Yami's
     * Event Horizon but in green. Both arms go up and HOLD while hair-thin green cuts pour into the raised edge, the
     * ground splits and space starts to fracture; then one cut - a single colossal green slash stands upright, rolls
     * forward and grows, splitting space along its whole path with green rifts left hanging where it passed.
     */
    private static final int HZ_CHARGE = 56, HZ_CUT = 57;

    private static void green(ServerLevel sl, Vec3 a, Vec3 b, float w, int life) {
        FxSend.trail(sl, Fx.TREE, a, b, w, life);
        FxSend.trail(sl, S, a, b, w * 0.3f, Math.max(2, life - 1));
    }

    public static void ripperHorizon(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        final int GR = Fx.TREE;
        final float dmg = power * 3.2f;
        final int seed0 = (int) (sl.getGameTime() * 31 + p.getId());
        AnimSend.play(p, AnimSend.RIPPER_HORIZON);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Ripper's Horizon")
                .withStyle(net.minecraft.ChatFormatting.GREEN, net.minecraft.ChatFormatting.BOLD), true);
        TimedModifiers.apply(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, TimedModifiers.HORIZON_CHARGE,
                "Ripper's Horizon charge", -0.8, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL, HZ_CUT + 4);
        sound(sl, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1f, 0.6f);
        sound(sl, p.position(), SoundEvents.BEACON_ACTIVATE, 0.8f, 0.7f);

        // ---------------------------------------------------------------- the charge
        for (int t = 6; t < HZ_CHARGE; t += 2) {
            final int tt = t;
            AstaFx.later(t, () -> {
                if (!alive(p)) return;
                float k = (tt - 6) / (float) (HZ_CHARGE - 6);
                double yr = Math.toRadians(p.getYRot());
                Vec3 fw = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
                Vec3 g = FxLib.floor(sl, p.position()).add(0, 0.05, 0);
                Vec3 hilt = p.position().add(0, 0.9, 0).subtract(fw.scale(0.25)), tip = g.add(fw.scale(1.8 + 1.2 * k));
                FxSend.trail(sl, GR, hilt, tip, 0.3f + 0.55f * k, 3);                 // the edge held low, wrapped in green, its point on the ground
                FxSend.trail(sl, S, hilt, tip, 0.04f + 0.04f * k, 3);
                if (tt % 4 == 0) {   // hair-thin green cuts drawn in from all round, converging on the point
                    for (int i = 0; i < 2; i++) {
                        double a = tt * 0.7 + i * Math.PI;
                        Vec3 from = tip.add(Math.cos(a) * (4.5 + k * 2), 0.3 + Math.abs(Math.sin(tt + i)) * 1.6, Math.sin(a) * (4.5 + k * 2));
                        green(sl, from, tip.add(from.subtract(tip).scale(0.25)), 0.09f + k * 0.05f, 4);
                    }
                }
                if (tt % 8 == 0) FxSend.ring(sl, GR, p.position().add(0, 0.05, 0), 7f - k * 4f, 0.3f + k * 0.3f, 0.12f, 7);
                if (tt % 6 == 0) FxSend.shake(sl, p.position(), 0.15f + k * 0.3f, 6, 18);
            });
        }

        // ---------------------------------------------------------------- the cut
        AstaFx.later(HZ_CUT, () -> {
            TimedModifiers.remove(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, TimedModifiers.HORIZON_CHARGE);
            if (!alive(p)) return;
            Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
            final boolean aimed = Math.abs(look.y) > 0.12;
            Vec3 flatDir = new Vec3(look.x, 0, look.z).lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : new Vec3(look.x, 0, look.z).normalize();
            Vec3 dir = aimed ? look.normalize() : flatDir;
            Vec3 start = aimed ? eye.add(0, -0.3, 0) : FxLib.floor(sl, p.position());
            Vec3 rt = rightOf(dir), up = aimed ? rt.cross(dir).normalize() : new Vec3(0, 1, 0);
            final double reach = 80;
            final float speed = 3.6f;
            Vec3 end = start.add(dir.scale(reach));
            final Vec3 o = start.add(dir.scale(1.5)).add(aimed ? Vec3.ZERO : up.scale(1.2));
            FxSend.shake(sl, p.position(), 1.5f, 22, 70);
            Fx.flash(sl, o, 3.0f);
            sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.6f, 0.5f);
            sound(sl, p.position(), SoundEvents.GENERIC_EXPLODE, 1.2f, 0.6f);

            // everything in the colossal band is cut as the blade passes
            final boolean[] framed = {false};
            Vec3 midp = start.add(dir.scale(reach * 0.5));
            for (LivingEntity t : Kit.near(sl, p, midp, reach * 0.5 + 14)) {
                Vec3 m = mid(t), seg = end.subtract(start);
                double f = Math.max(0, Math.min(1, m.subtract(start).dot(seg) / seg.lengthSqr()));
                Vec3 on = start.add(seg.scale(f)), off = m.subtract(on);
                double along = on.distanceTo(start);
                if (Math.abs(off.dot(rt)) > 5.5 + along * 0.2 || Math.abs(off.dot(up)) > 11) continue;
                AstaFx.later((int) (along / speed), () -> {
                    if (!t.isAlive() || !alive(p)) return;
                    AstaFx.damage(p, t, dmg, "bloody_massacre");
                    Fx.impact(sl, GR, mid(t), 2.0f);
                    if (!framed[0]) { framed[0] = true; FxSend.impactFrame(sl, mid(t), 6, FxSend.FRAME_RIPPER_GREEN, 48); }
                    t.setDeltaMovement(t.getDeltaMovement().add(dir.add(0, 0.35, 0).normalize().scale(1.7)));
                    t.hurtMarked = true;
                });
            }
            AstaFx.later(10, () -> { if (!framed[0] && alive(p)) { framed[0] = true; FxSend.impactFrame(sl, o.add(dir.scale(10)), 5, FxSend.FRAME_RIPPER_GREEN, 48); } });

            // the upward cut: crescents lying low on the ground tip up one after another until the blade stands tall
            for (int i = 0; i < 6; i++) {
                final int ii = i;
                AstaFx.later(i, () -> {
                    double lean = Math.PI / 2 * ii / 5.0;   // 0 = flat on the ground, 90 deg = upright
                    Vec3 uu = aimed ? up : rt.scale(Math.cos(lean)).add(new Vec3(0, 1, 0).scale(Math.sin(lean)));
                    FxSend.slash(sl, GR, o.add(dir.scale(0.4 * ii)), dir, uu, 4.0f + ii * 0.5f, 14f + ii * 3f, 6, 0f, 2.0f);
                    FxSend.slash(sl, S, o.add(dir.scale(0.4 * ii)), dir, uu, 4.0f + ii * 0.5f, 12f + ii * 3f, 5, 0f, 0.3f);
                });
            }

            // ONE colossal green slash, upright, rolling forward and growing; a thin white-hot core inside it
            int life = (int) (reach / speed) + 2;
            AstaFx.later(5, () -> {
                FxSend.slash(sl, GR, o, dir, up, 8.0f, 42f, life, speed, 2.6f);
                FxSend.slash(sl, S, o, dir, up, 8.0f, 40f, life, speed, 0.4f);
                FxSend.slash(sl, GR, o.add(dir.scale(-1.2)), dir, up, 5.5f, 30f, life - 2, speed, 1.6f);   // an echo of the cut behind it
            });
            FxSend.wall(sl, GR, o.add(dir.scale(2)), dir, up, 3.5f, 4.5f, -180, 180, 0.3f, life, 0, speed);

            // the ground it passed over stays cut: a long green scar laid along the floor behind the blade
            for (double k = 0; k < reach; k += 4) {
                final double kk = k;
                AstaFx.later((int) (k / speed) + 5, () -> {
                    Vec3 a0 = FxLib.floor(sl, start.add(dir.scale(kk))).add(0, 0.06, 0);
                    Vec3 a1 = FxLib.floor(sl, start.add(dir.scale(kk + 4.4))).add(0, 0.06, 0);
                    FxSend.trail(sl, GR, a0, a1, 1.1f, 60);
                    FxSend.trail(sl, S, a0, a1, 0.18f, 50);
                    FxSend.shake(sl, a0, 0.3f, 4, 30);
                });
            }
        });
    }
}
