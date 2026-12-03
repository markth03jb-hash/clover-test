package com.ironspellgrimoire.server.boss;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.rift.*;

import static com.ironspellgrimoire.server.boss.BossKit.*;
import static com.ironspellgrimoire.server.fx.FxUtil.*;

import com.ironspellgrimoire.entity.RiftLord;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToIntBiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Rift Lords' fights (1.134.0) - made for the rift's rooms: they stay in their room, every blow is shown first
 * (a marked line, circle or ring), and nothing breaks blocks. Violet and black, the rift's own light.
 * <ul>
 *   <li><b>The Hollow Warden</b>: Shatterline (a slam down a marked line), Void Lash (a wide sweep in front - step
 *       back or behind), Undertow (a hook of the rift drags you to it), and from half health Fracture Ring (spikes
 *       burst in a ring round it with one gap - find it).</li>
 *   <li><b>The Prism Weaver</b>: Shard Fan (glass down seven lines), Lattice (a grid of light lines, then they fire),
 *       Refract (it blinks across the room, leaving shards where it stood), and from half health Prism Turn (four
 *       beams sweeping round it - keep moving with them).</li>
 *   <li><b>The Rift Sovereign</b>: Gravity Well (it pulls you in, then bursts - get out at the last moment), Collapse
 *       (circles of falling dark under and round you), Blink Cleave (it steps behind you and cuts), from two-thirds
 *       Starless Sky (circles rain over the whole room) and at the last Unmaking (the room fills with the rift's light
 *       - only the ring of calm round it is safe).</li>
 * </ul>
 */
public final class RiftLordAI {
    private RiftLordAI() {}

    private static final ChatFormatting[] COL = {ChatFormatting.DARK_PURPLE, ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE};

    public static int palette(int k) { return k == 0 ? Fx.DARK : k == 1 ? Fx.MIRROR : Fx.VOID; }
    public static int accent(int k) { return k == 0 ? Fx.VOID : k == 1 ? Fx.SILVER : Fx.CRIMSON; }
    private static float dmg(RiftLord b, float d) { return d * (1f + 0.15f * (b.rank - 1)) * (1f + 0.1f * b.kind()); }
    private static void line(RiftLord b, String s) { say(b, RiftLord.NAMES[b.kind()], COL[b.kind()], s); }

    public static void tick(RiftLord b) {
        ServerLevel sl = (ServerLevel) b.level();
        if (b.tickCount > 40 && b.level().getNearestPlayer(b, 64) == null) { b.discard(); return; }   // its rift is empty
        Player t = target(b);
        if (t == null) { b.getNavigation().stop(); return; }
        int k = b.kind(), pal = palette(k);
        if (b.tickCount == 20) line(b, switch (k) {
            case 0 -> "The way on is through me. It always was.";
            case 1 -> "Look closely. Everything here is a reflection of you.";
            default -> "You walked into my heart. Let us see if you can walk out.";
        });
        // it keeps to its room
        if (b.home != null && b.position().distanceToSqr(b.home) > (Rifts.HALF - 3) * (Rifts.HALF - 3)) {
            Vec3 back = SpaceFx.safe(sl, b.home.add(0, 0, 0), b);
            if (back != null) { BossFx.trail(sl, pal, b.position().add(0, 1, 0), back.add(0, 1, 0), 0.3f, 8); SpaceFx.move(b, back, b.getYRot()); }
        }
        b.getLookControl().setLookAt(t, 30, 30);
        if (b.tickCount % 10 == 0) BossFx.ring(sl, pal, b.position().add(0, 0.05, 0), 1.0f, 1.15f, 0.04f, 10);
        if (b.tickCount % 4 == 0) BossFx.orb(sl, accent(k), b.position().add(0, 1.2 + Math.sin(b.tickCount * 0.2) * 0.4, 0).add(rotY(new Vec3(0.7, 0, 0), b.tickCount * 0.25)), Vec3.ZERO, 0.12f, 6);
        if (b.busy > 0) { b.busy--; return; }
        keep(b, t, k == 1 ? 9 : k == 0 ? 3 : 6);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<ToIntBiFunction<RiftLord, Player>> pool = new ArrayList<>();
        int ph = b.phase();
        switch (k) {
            case 0 -> {
                pool.add(RiftLordAI::shatterline); pool.add(RiftLordAI::voidLash); pool.add(RiftLordAI::undertow);
                if (ph >= 2) { pool.add(RiftLordAI::fractureRing); pool.add(RiftLordAI::shatterline); }
            }
            case 1 -> {
                pool.add(RiftLordAI::shardFan); pool.add(RiftLordAI::lattice); pool.add(RiftLordAI::refract);
                if (ph >= 2) pool.add(RiftLordAI::prismTurn);
            }
            default -> {
                pool.add(RiftLordAI::gravityWell); pool.add(RiftLordAI::collapse); pool.add(RiftLordAI::blinkCleave);
                if (ph >= 2) pool.add(RiftLordAI::starless);
                if (ph >= 3 && r.nextInt(3) == 0) pool.add(RiftLordAI::unmaking);
            }
        }
        int took = pool.get(r.nextInt(pool.size())).applyAsInt(b, t);
        b.busy = took + (ph == 1 ? 24 : ph == 2 ? 16 : 12);
    }

    // ================================================================== the Hollow Warden
    /** Shatterline: it brings its fist down and the floor splits along a marked line. */
    public static int shatterline(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        int T = 18;
        BossKit.charge(b, Fx.VOID, T);
        Vec3 d = dirTo(b, t);
        face(b, d);
        Vec3 a = b.position(), c = a.add(d.scale(18));
        warnLine(sl, a.add(0, 0.1, 0), c.add(0, 0.1, 0), 1.8f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            b.setPose(P_SLASH);
            for (int s = 1; s <= 9; s++) {
                final Vec3 at = a.add(d.scale(s * 2));
                AstaFx.later(s, () -> { if (ok(b)) FxSend.spike(sl, Fx.VOID, at, new Vec3(0, 1, 0), 1.8f, 0.3f, 10, 2, com.ironspellgrimoire.network.FxPacket.GROUND); });
            }
            for (Player p : along(b, a.add(0, 0.8, 0), c.add(0, 0.8, 0), 1.6)) { hurt(b, p, dmg(b, 9f)); p.setDeltaMovement(p.getDeltaMovement().add(0, 0.55, 0)); p.hurtMarked = true; }
            FxSend.shake(sl, a, 0.6f, 8, 24);
            sl.playSound(null, b.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.1f, 0.5f);
        });
        return T + 12;
    }

    /** Void Lash: a wide sweep in front of it - step back, or round behind. */
    public static int voidLash(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_SLASH);
        b.getNavigation().stop();
        int T = 14;
        BossKit.charge(b, Fx.DARK, T);
        Vec3 d = dirTo(b, t);
        face(b, d);
        Vec3 c = b.position();
        for (int i = -3; i <= 3; i++) { Vec3 di = rotY(d, i * 0.32); warnLine(sl, c.add(0, 0.1, 0), c.add(di.scale(6.5)).add(0, 0.1, 0), 0.8f, T); }
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            BossFx.slash(sl, Fx.VOID, c.add(0, 1.1, 0), d, new Vec3(0, 1, 0), 6.2f, 0.9f, 8, 1.6f, 1.2f);
            BossFx.slash(sl, Fx.DARK, c.add(0, 1.0, 0), d, new Vec3(0, 1, 0), 5.4f, 0.6f, 8, 1.4f, 0.8f);
            for (Player p : near(b, c.add(0, 1, 0), 6.8)) {
                Vec3 o = flat(p.position().subtract(c));
                if (o.lengthSqr() > 1e-4 && o.normalize().dot(d) > Math.cos(Math.toRadians(62))) { hurt(b, p, dmg(b, 10f)); p.setDeltaMovement(o.normalize().scale(0.9).add(0, 0.3, 0)); p.hurtMarked = true; }
            }
            sl.playSound(null, b.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 0.6f);
        });
        return T + 8;
    }

    /** Undertow: a hook of the rift catches you and drags you to it. */
    public static int undertow(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_THROW);
        b.getNavigation().stop();
        int T = 16;
        BossKit.charge(b, Fx.VOID, T);
        Vec3 a = b.position().add(0, 1.2, 0), d = dirTo(b, t);
        Vec3 c = a.add(d.scale(Math.min(16, b.distanceTo(t) + 3)));
        face(b, d);
        warnLine(sl, a.add(0, -1.1, 0), c.add(0, -1.1, 0), 1.3f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            BossFx.beam(sl, Fx.VOID, a, c, 0.2f, 10);
            for (Player p : along(b, a, c, 1.4)) {
                hurt(b, p, dmg(b, 5f));
                Vec3 pull = flat(b.position().subtract(p.position()));
                if (pull.lengthSqr() > 4) { p.setDeltaMovement(pull.normalize().scale(Math.min(2.2, pull.length() * 0.22)).add(0, 0.35, 0)); p.hurtMarked = true; }
            }
            sl.playSound(null, b.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.6f, 0.5f);
        });
        return T + 10;
    }

    /** Fracture Ring: spikes burst out in a ring round it, with one gap - find it. */
    public static int fractureRing(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_ROAR);
        b.getNavigation().stop();
        int T = 30;
        BossKit.charge(b, Fx.VOID, T);
        Vec3 c = b.position();
        double gap = ThreadLocalRandom.current().nextDouble(Math.PI * 2), half = 0.42;
        float R = 9f;
        warnCircle(sl, c, R, T);
        Vec3 g = c.add(Math.cos(gap) * R * 0.7, 0, Math.sin(gap) * R * 0.7);
        for (int s = 0; s < T; s += 5) AstaFx.later(s, () -> { if (ok(b)) BossFx.ring(sl, Fx.SILVER, g.add(0, 0.05, 0), 1.8f, 2.1f, 0.08f, 5); });
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2 / 28;
                if (Math.abs(Math.atan2(Math.sin(a - gap), Math.cos(a - gap))) < half) continue;
                for (double rr = 2.5; rr <= R; rr += 2.2) FxSend.spike(sl, Fx.VOID, c.add(Math.cos(a) * rr, 0.05, Math.sin(a) * rr), new Vec3(0, 1, 0), 1.6f, 0.25f, 10, 2, com.ironspellgrimoire.network.FxPacket.GROUND);
            }
            for (Player p : near(b, c.add(0, 1, 0), R + 1)) {
                Vec3 o = flat(p.position().subtract(c));
                double a = Math.atan2(o.z, o.x);
                boolean safe = o.length() < 2 || Math.abs(Math.atan2(Math.sin(a - gap), Math.cos(a - gap))) < half;
                if (!safe) { hurt(b, p, dmg(b, 13f)); p.setDeltaMovement(p.getDeltaMovement().add(0, 0.7, 0)); p.hurtMarked = true; }
            }
            FxSend.shake(sl, c, 0.9f, 12, 28);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2f, 0.7f);
        });
        return T + 14;
    }

    // ================================================================== the Prism Weaver
    /** Shard Fan: glass down seven lines. */
    public static int shardFan(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        int T = 16;
        BossKit.charge(b, Fx.MIRROR, T);
        Vec3 d = dirTo(b, t);
        face(b, d);
        Vec3 from = b.position().add(0, 1.3, 0);
        for (int i = -3; i <= 3; i++) {
            Vec3 di = rotY(d, i * 0.17), to = from.add(di.scale(20));
            warnLine(sl, from.add(0, -1.2, 0), to.add(0, -1.2, 0), 1.0f, T);
            AstaFx.later(T + Math.abs(i), () -> {
                if (!ok(b)) return;
                BossFx.beam(sl, Fx.MIRROR, from, to, 0.12f, 6);
                BossFx.trail(sl, Fx.SILVER, from, to, 0.25f, 8);
                for (Player p : along(b, from, to, 0.9)) hurt(b, p, dmg(b, 6f));
            });
        }
        AstaFx.later(T, () -> sl.playSound(null, b.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.6f, 0.8f));
        return T + 10;
    }

    /** Lattice: a grid of light lines over where you stand - then they fire. Stand between them. */
    public static int lattice(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        int T = 26;
        BossKit.charge(b, Fx.SILVER, T);
        Vec3 c = ground(sl, t.position());
        double turn = ThreadLocalRandom.current().nextDouble(Math.PI);
        Vec3 ax = rotY(new Vec3(1, 0, 0), turn), az = new Vec3(-ax.z, 0, ax.x);
        List<Vec3[]> lines = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            lines.add(new Vec3[]{c.add(az.scale(i * 3.2)).add(ax.scale(-12)), c.add(az.scale(i * 3.2)).add(ax.scale(12))});
            lines.add(new Vec3[]{c.add(ax.scale(i * 3.2)).add(az.scale(-12)), c.add(ax.scale(i * 3.2)).add(az.scale(12))});
        }
        for (Vec3[] l : lines) warnLine(sl, l[0].add(0, 0.1, 0), l[1].add(0, 0.1, 0), 1.0f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            for (Vec3[] l : lines) {
                BossFx.beam(sl, Fx.MIRROR, l[0].add(0, 0.8, 0), l[1].add(0, 0.8, 0), 0.15f, 8);
                for (Player p : along(b, l[0].add(0, 0.8, 0), l[1].add(0, 0.8, 0), 0.8)) hurt(b, p, dmg(b, 7f));
            }
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.4f, 1.4f);
        });
        return T + 10;
    }

    /** Refract: it blinks across the room, and the shards it leaves where it stood burst. */
    public static int refract(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_DASH);
        Vec3 from = b.position();
        Vec3 home = b.home != null ? b.home : from;
        Vec3 away = flat(home.subtract(t.position()));
        Vec3 aim = home.add((away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1, 0, 0)).scale(Rifts.HALF * 0.55));
        Vec3 to = SpaceFx.safe(sl, aim, b);
        if (to == null) return 6;
        warnCircle(sl, from, 3.2f, 14);
        BossFx.trail(sl, Fx.SILVER, from.add(0, 1, 0), to.add(0, 1, 0), 0.3f, 8);
        SpaceFx.move(b, to, b.getYRot());
        AstaFx.later(14, () -> {
            if (!ok(b)) return;
            BossFx.ring(sl, Fx.MIRROR, from.add(0, 0.1, 0), 0.3f, 3.4f, 0.12f, 10);
            for (int i = 0; i < 6; i++) BossFx.orb(sl, Fx.SILVER, from.add(0, 1, 0), rotY(new Vec3(0.3, 0.15, 0), i * Math.PI / 3), 0.25f, 10);
            for (Player p : near(b, from.add(0, 1, 0), 3.4)) hurt(b, p, dmg(b, 8f));
            sl.playSound(null, from.x, from.y, from.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.4f, 0.8f);
        });
        return 18;
    }

    /** Prism Turn: four beams from it, sweeping round - keep moving with them. */
    public static int prismTurn(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_SPIN);
        b.getNavigation().stop();
        int T = 20, L = 60;
        BossKit.charge(b, Fx.MIRROR, T);
        Vec3 c = b.position().add(0, 1.0, 0);
        double start = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        for (int i = 0; i < 4; i++) { Vec3 d = rotY(new Vec3(1, 0, 0), start + i * Math.PI / 2); warnLine(sl, c.add(0, -0.9, 0), c.add(d.scale(14)).add(0, -0.9, 0), 1.0f, T); }
        for (int s = 0; s < L; s += 2) {
            final int ss = s;
            AstaFx.later(T + s, () -> {
                if (!ok(b)) return;
                for (int i = 0; i < 4; i++) {
                    Vec3 d = rotY(new Vec3(1, 0, 0), start + i * Math.PI / 2 + ss * 0.035), e = c.add(d.scale(14));
                    BossFx.beam(sl, Fx.MIRROR, c, e, 0.14f, 3);
                    if (ss % 6 == 0) for (Player p : along(b, c, e, 0.9)) hurt(b, p, dmg(b, 4f));
                }
            });
        }
        AstaFx.later(T, () -> sl.playSound(null, b.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4f, 1.2f));
        return T + L + 6;
    }

    // ================================================================== the Rift Sovereign
    /** Gravity Well: it pulls you in - then bursts. Pull away at the last moment. */
    public static int gravityWell(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        int T = 34;
        Vec3 c = b.position();
        warnCircle(sl, c, 5.5f, T);
        for (int s = 0; s < T; s += 2) AstaFx.later(s, () -> {
            if (!ok(b)) return;
            BossFx.ring(sl, Fx.VOID, c.add(0, 0.1, 0), 9f, 9.3f, 0.06f, 3);
            for (Player p : near(b, c.add(0, 1, 0), 16)) {
                Vec3 in = flat(c.subtract(p.position()));
                if (in.lengthSqr() > 1) { p.setDeltaMovement(p.getDeltaMovement().add(in.normalize().scale(0.055))); p.hurtMarked = true; }
            }
        });
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            BossFx.ring(sl, Fx.CRIMSON, c.add(0, 0.1, 0), 0.5f, 6f, 0.3f, 12);
            BossFx.beam(sl, Fx.VOID, c, c.add(0, 14, 0), 1.0f, 10);
            for (Player p : near(b, c.add(0, 1, 0), 5.5)) {
                hurt(b, p, dmg(b, 14f));
                Vec3 o = flat(p.position().subtract(c));
                if (o.lengthSqr() > 1e-4) { p.setDeltaMovement(o.normalize().scale(1.2).add(0, 0.5, 0)); p.hurtMarked = true; }
            }
            FxSend.shake(sl, c, 0.8f, 10, 28);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2f, 0.5f);
        });
        return T + 12;
    }

    /** Collapse: circles of falling dark - one under you, the rest round it. */
    public static int collapse(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int T = 18, n = 6 + b.rank;
        BossKit.charge(b, Fx.VOID, 10);
        for (int i = 0; i < n; i++) {
            Vec3 g = ground(sl, t.position().add(i == 0 ? 0 : r.nextDouble(-8, 8), 0, i == 0 ? 0 : r.nextDouble(-8, 8)));
            int tt = T + i * 2;
            warnCircle(sl, g, 2.2f, tt);
            AstaFx.later(tt, () -> {
                if (!ok(b)) return;
                BossFx.beam(sl, Fx.VOID, g.add(0, 12, 0), g, 0.9f, 8);
                BossFx.ring(sl, Fx.CRIMSON, g.add(0, 0.05, 0), 0.3f, 2.4f, 0.06f, 10);
                for (Player p : near(b, g.add(0, 1, 0), 2.3)) hurt(b, p, dmg(b, 9f));
            });
        }
        AstaFx.later(T, () -> sl.playSound(null, b.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1f, 0.5f));
        return T + n * 2 + 6;
    }

    /** Blink Cleave: it steps out of the air behind you and cuts. */
    public static int blinkCleave(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_DASH);
        b.getNavigation().stop();
        Vec3 behind = t.position().subtract(flat(t.getLookAngle()).normalize().scale(2.5));
        int T = 14;
        warnCircle(sl, t.position(), 3.4f, T);
        AstaFx.later(T - 6, () -> { if (ok(b)) BossFx.ring(sl, Fx.CRIMSON, behind.add(0, 0.1, 0), 0.4f, 1.4f, 0.1f, 8); });
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            Vec3 to = SpaceFx.safe(sl, behind, b);
            if (to == null) return;
            BossFx.trail(sl, Fx.VOID, b.position().add(0, 1, 0), to.add(0, 1, 0), 0.35f, 8);
            SpaceFx.move(b, to, b.getYRot());
            b.setPose(P_SLASH);
            for (int k = 0; k < 3; k++) BossFx.slash(sl, k == 1 ? Fx.CRIMSON : Fx.VOID, to.add(0, 1, 0), rotY(new Vec3(1, 0, 0), k * Math.PI / 3), new Vec3(0, 1, 0), 3.2f, 0.5f, 6, 1.4f, 0.8f);
            for (Player p : near(b, to.add(0, 1, 0), 3.4)) hurt(b, p, dmg(b, 11f));
            sl.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.4f, 0.7f);
        });
        return T + 10;
    }

    /** Starless Sky: marked circles rain over the whole room. */
    public static int starless(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 home = b.home != null ? b.home : b.position();
        int n = 18 + b.rank * 2;
        BossKit.charge(b, Fx.VOID, 14);
        for (int i = 0; i < n; i++) {
            double R = Rifts.HALF - 3;
            Vec3 g = ground(sl, home.add(r.nextDouble(-R, R), 0, r.nextDouble(-R, R)));
            int tt = 22 + i * 2;
            warnCircle(sl, g, 2.0f, tt);
            AstaFx.later(tt, () -> {
                if (!ok(b)) return;
                BossFx.beam(sl, Fx.VOID, g.add(0, 16, 0), g, 0.7f, 6);
                for (Player p : near(b, g.add(0, 1, 0), 2.1)) hurt(b, p, dmg(b, 8f));
            });
        }
        return 22 + n * 2 + 8;
    }

    /** Unmaking: the rift's light fills the room - only the ring of calm round the Sovereign is safe. */
    public static int unmaking(RiftLord b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_ROAR);
        b.getNavigation().stop();
        line(b, "Be unmade.");
        int T = 46;
        Vec3 c = b.position();
        float in = 2.5f, out = 6.5f;
        for (int s = 0; s < T; s += 4) AstaFx.later(s, () -> {
            if (!ok(b)) return;
            BossFx.ring(sl, Fx.SILVER, c.add(0, 0.05, 0), in, out, 0.06f, 4);   // the calm
            BossFx.ring(sl, Fx.CRIMSON, c.add(0, 0.05, 0), out + 0.2f, Rifts.HALF, 0.04f, 4);
        });
        BossKit.charge(b, Fx.CRIMSON, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            BossFx.ring(sl, Fx.VOID, c.add(0, 0.2, 0), out, Rifts.HALF, 0.5f, 14);
            FxSend.impactFrame(sl, c.add(0, 1.5, 0), 4, FxSend.FRAME_FINRAL, 30);
            for (Player p : near(b, c.add(0, 1, 0), Rifts.HALF + 2)) {
                double d = flat(p.position().subtract(c)).length();
                if (d < in || d > out) hurt(b, p, dmg(b, 18f));
            }
            FxSend.shake(sl, c, 1.1f, 14, 40);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 0.8f, 1.4f);
        });
        return T + 16;
    }

    // ================================================================== phases, hurt, death
    public static void onHurt(RiftLord b, DamageSource src, float amount) {
        if (src.getEntity() instanceof Player p && valid(b, p)) b.focus = p.getUUID();
    }

    public static void phase(RiftLord b, int phase) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setTransforming(36);
        b.setPose(P_ROAR);
        int k = b.kind();
        line(b, k == 0 ? "Cracked. Not broken." : k == 1 ? "You've seen one face. Here is the other." : phase == 2 ? "The rift remembers every step you took in it." : "Then there is nothing left but the rift.");
        Vec3 c = b.position();
        AstaFx.later(18, () -> {
            BossFx.ring(sl, palette(k), c.add(0, 0.1, 0), 0.5f, 12f, 0.3f, 16);
            BossFx.beam(sl, accent(k), c, c.add(0, 18, 0), 1.2f, 16);
            FxSend.impactFrame(sl, c.add(0, 1.5, 0), 4, FxSend.FRAME_FINRAL, 28);
            sl.playSound(null, b.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 0.8f, 1.4f);
        });
    }

    public static void dying(RiftLord b, int t) {
        ServerLevel sl = (ServerLevel) b.level();
        int k = b.kind();
        if (t == 1) line(b, k == 0 ? "...Go on, then. The door's open." : k == 1 ? "So that is what you look like." : "The rift... closes on me instead.");
        if (t < 60 && t % 3 == 0) BossFx.orb(sl, accent(k), b.position().add(0, 0.5 + t / 25.0, 0), rotY(new Vec3(0.12, 0.05, 0), t * 0.7), 0.3f, 10);
        if (t == 60) BossFx.ring(sl, palette(k), b.position().add(0, 0.1, 0), 0.4f, 6f, 0.2f, 14);
    }
}
