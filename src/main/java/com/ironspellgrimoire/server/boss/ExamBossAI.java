package com.ironspellgrimoire.server.boss;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.rift.*;

import static com.ironspellgrimoire.server.boss.BossKit.*;
import static com.ironspellgrimoire.server.fx.FxUtil.*;

import com.ironspellgrimoire.entity.ExamBoss;
import com.ironspellgrimoire.entity.ExamMark;
import com.ironspellgrimoire.registry.AddonEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToIntBiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Magic Knight Exam's own bosses (entity/ExamBoss). Every blow is shown first; nothing breaks a block; each stays in
 * the Exam Hall.
 * <ul>
 *   <li><b>The Gauntlet Proctor</b> (defence and movement): Shield Wall (3 s - projectiles from in front of it are
 *       stopped), Lance Charge (a marked line, then it charges down it and the lane burns for 2 s), Grading Strikes
 *       (two cuts in front, then a slam all round), and at half health Second Trial - four pillars of light; it can't be
 *       hurt until they're broken.</li>
 *   <li><b>The Archivist</b> (spellcasting): Margin Notes (glyph circles round you go off 1 s later), Recite (its next
 *       attack is in the school of magic you last hit it with - a marked line), Page Storm (rings of paper blades
 *       spreading out from it), and at half health Closed Book - three tomes orbit it; it can't be hurt until they're
 *       shot open.</li>
 *   <li><b>The Seventh Seal</b> (the final test): every seventh of its health a seal breaks and one of the Exam's laws
 *       joins the fight (low gravity, mana burn, leaden, frail, fervour, echo); Verdict (an X of light over you),
 *       Seal Toll (each seal left fires at you in turn) and Final Mark (a circle of light appears - be in it within 2 s,
 *       or take a heavy blow).</li>
 * </ul>
 */
public final class ExamBossAI {
    private ExamBossAI() {}

    private static final ChatFormatting[] COL = {ChatFormatting.GOLD, ChatFormatting.BLUE, ChatFormatting.WHITE};
    public static final String[] LAWS = {"Low Gravity", "Mana Burn", "Leaden", "Frail", "Fervour", "Echo"};
    public static final UUID GRAV = UUID.fromString("e4a40000-0000-4000-8000-000000000001"), LEAD = UUID.fromString("e4a40000-0000-4000-8000-000000000002"),
            FRAIL = UUID.fromString("e4a40000-0000-4000-8000-000000000003"), FERV = UUID.fromString("e4a40000-0000-4000-8000-000000000004"),
            FERV_D = UUID.fromString("e4a40000-0000-4000-8000-000000000005");

    public static final class S {
        public long shieldUntil;
        public String school = "";
        public final List<UUID> marks = new ArrayList<>();
        public int laws;   // the Seventh Seal: how many laws are in force
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ExamBoss b) { return STATE.computeIfAbsent(b.getUUID(), k -> new S()); }

    public static int pal(ExamBoss b) { return b.kind() == 0 ? Fx.GOLD : b.kind() == 1 ? Fx.WATER : Fx.SILVER; }
    public static float dmg(ExamBoss b, float k) { return (float) b.getAttributeValue(Attributes.ATTACK_DAMAGE) * k; }
    public static void line(ExamBoss b, String s) { say(b, ExamBoss.NAMES[b.kind()], COL[b.kind()], s); }

    /** A blow from it - the Seventh Seal's Echo law lands it again, at half, a second later. */
    public static void strike(ExamBoss b, Player p, float d) {
        hurt(b, p, d);
        if (b.kind() == 2 && st(b).laws >= 6) AstaFx.later(20, () -> { if (ok(b) && p.isAlive()) { p.invulnerableTime = 0; hurt(b, p, d * 0.5f); } });
    }

    // ================================================================== the tick
    public static void tick(ExamBoss b) {
        ServerLevel sl = (ServerLevel) b.level();
        if (b.tickCount > 40 && b.level().getNearestPlayer(b, 64) == null) { clearMarks(b); b.discard(); return; }
        Player t = target(b);
        if (t == null) { b.getNavigation().stop(); return; }
        int k = b.kind();
        S s = st(b);
        if (b.tickCount == 20) line(b, switch (k) {
            case 0 -> "Candidate. Show me you can stand your ground - and when to leave it.";
            case 1 -> "Every spell you cast is written down. Let us read your work aloud.";
            default -> "Seven seals. Seven laws. Break them all, and you are a Knight.";
        });
        if (b.home != null && b.position().distanceToSqr(b.home) > (Rifts.HALF - 3) * (Rifts.HALF - 3)) {   // it keeps to the Hall
            Vec3 back = SpaceFx.safe(sl, b.home, b);
            if (back != null) SpaceFx.move(b, back, b.getYRot());
        }
        b.getLookControl().setLookAt(t, 30, 30);
        long now = sl.getGameTime();
        if (k == 0 && b.extra() == 1 && now > s.shieldUntil) b.setExtra(0);
        marksTick(b, sl, s);
        if (k == 2 && b.tickCount % 20 == 0) laws(b, sl, s);
        if (b.tickCount % 10 == 0) BossFx.ring(sl, pal(b), b.position().add(0, 0.05, 0), 1.0f, 1.15f, 0.04f, 10);
        if (b.busy > 0) { b.busy--; return; }
        keep(b, t, k == 1 ? 9 : k == 0 ? 3 : 5);
        List<ToIntBiFunction<ExamBoss, Player>> pool = new ArrayList<>();
        switch (k) {
            case 0 -> { pool.add(ExamBossAI::shieldWall); pool.add(ExamBossAI::lanceCharge); pool.add(ExamBossAI::gradingStrikes); pool.add(ExamBossAI::lanceCharge); }
            case 1 -> { pool.add(ExamBossAI::marginNotes); pool.add(ExamBossAI::recite); pool.add(ExamBossAI::pageStorm); }
            default -> { pool.add(ExamBossAI::verdict); pool.add(ExamBossAI::sealToll); pool.add(ExamBossAI::finalMark); pool.add(ExamBossAI::verdict); }
        }
        int took = pool.get(ThreadLocalRandom.current().nextInt(pool.size())).applyAsInt(b, t);
        b.busy = took + (b.phase() == 1 ? 22 : 14);
    }

    // ================================================================== the Gauntlet Proctor
    public static int shieldWall(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        face(b, dirTo(b, t));
        st(b).shieldUntil = sl.getGameTime() + 60;
        b.setExtra(1);
        FxSend.wall(sl, Fx.GOLD, b.position().add(0, 1.2, 0), dirTo(b, t), new Vec3(0, 1, 0), 1.6f, 1.8f, -60, 60, 2.6f, 60, 0, 0);
        sl.playSound(null, b.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.2f, 0.6f);
        return 50;
    }

    public static int lanceCharge(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_DASH);
        b.getNavigation().stop();
        int T = 18;
        charge(b, Fx.GOLD, T);
        Vec3 d = dirTo(b, t);
        face(b, d);
        Vec3 a = b.position(), c = a.add(d.scale(16));
        Vec3 end = clip(sl, b, a.add(0, 1, 0), c.add(0, 1, 0)).add(0, -1, 0);
        warnLine(sl, a.add(0, 0.1, 0), end.add(0, 0.1, 0), 1.6f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            for (int i = 1; i <= 8; i++) {
                final Vec3 at = a.lerp(end, i / 8.0);
                AstaFx.later(i, () -> { if (ok(b)) { b.teleportTo(at.x, at.y, at.z); BossFx.trail(sl, Fx.GOLD, at.add(0, 1, 0), at.add(d.scale(-1.5)).add(0, 1, 0), 0.4f, 6); } });
            }
            for (Player p : along(b, a.add(0, 0.8, 0), end.add(0, 0.8, 0), 1.4)) { strike(b, p, dmg(b, 1.2f)); p.setDeltaMovement(rightOf(d).scale(0.9).add(0, 0.35, 0)); p.hurtMarked = true; }
            BossFx.beam(sl, Fx.FIRE, a.add(0, 0.15, 0), end.add(0, 0.15, 0), 0.6f, 40);   // the lane burns
            for (int i = 10; i <= 40; i += 10) AstaFx.later(8 + i, () -> {
                if (!b.isAlive()) return;
                for (Player p : along(b, a.add(0, 0.5, 0), end.add(0, 0.5, 0), 0.9)) strike(b, p, dmg(b, 0.25f));
            });
            sl.playSound(null, b.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.HOSTILE, 1.2f, 0.8f);
        });
        return T + 14;
    }

    public static int gradingStrikes(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.getNavigation().stop();
        Vec3 d = dirTo(b, t);
        face(b, d);
        warnCircle(sl, b.position().add(0, 0.05, 0), 4.5f, 26);
        for (int n = 0; n < 2; n++) {
            final int nn = n;
            AstaFx.later(8 + n * 8, () -> {
                if (!ok(b)) return;
                b.setPose(P_SLASH);
                Vec3 c = b.position(), dd = rotY(d, nn == 0 ? 0.35 : -0.35);
                BossFx.slash(sl, Fx.GOLD, c.add(0, 1.1, 0), dd, new Vec3(0, 1, 0), 4.2f, 0.7f, 6, 1.4f, 1f);
                for (Player p : near(b, c.add(0, 1, 0), 4.4)) {
                    Vec3 o = flat(p.position().subtract(c));
                    if (o.normalize().dot(dd) > Math.cos(Math.toRadians(70))) strike(b, p, dmg(b, 0.8f));
                }
                sl.playSound(null, b.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.1f, 0.8f);
            });
        }
        AstaFx.later(26, () -> {
            if (!ok(b)) return;
            b.setPose(P_RAISE);
            Vec3 c = b.position();
            FxLib.shockRing(sl, Fx.GOLD, c.add(0, 0.05, 0), 2.2f);
            FxSend.shake(sl, c, 0.5f, 8, 20);
            for (Player p : near(b, c.add(0, 0.5, 0), 4.5)) { strike(b, p, dmg(b, 1.2f)); p.setDeltaMovement(p.getDeltaMovement().add(0, 0.5, 0)); p.hurtMarked = true; }
            sl.playSound(null, b.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.0f, 0.6f);
        });
        return 34;
    }

    // ================================================================== the Archivist
    public static int marginNotes(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Vec3> spots = new ArrayList<>();
        for (Player p : near(b, b.position(), 24)) {
            spots.add(p.position());
            for (int i = 0; i < 2; i++) spots.add(p.position().add(r.nextDouble(-3.5, 3.5), 0, r.nextDouble(-3.5, 3.5)));
        }
        int T = 20;
        for (Vec3 s : spots) warnCircle(sl, s.add(0, 0.05, 0), 1.8f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            for (Vec3 s : spots) {
                FxSend.ring(sl, Fx.WATER, s.add(0, 0.1, 0), 0.3f, 1.9f, 0.12f, 10);
                BossFx.orb(sl, Fx.GOLD, s.add(0, 0.8, 0), new Vec3(0, 0.08, 0), 0.5f, 10);
                for (Player p : near(b, s.add(0, 0.6, 0), 1.9)) strike(b, p, dmg(b, 1.0f));
            }
            sl.playSound(null, b.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 1.6f, 0.6f);
        });
        return T + 8;
    }

    public static int recite(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        String school = st(b).school;
        int pal = schoolPal(school);
        int T = 16;
        charge(b, pal, T);
        Vec3 d = dirTo(b, t);
        face(b, d);
        Vec3 a = b.position().add(0, 1.3, 0), c = a.add(d.scale(16));
        warnLine(sl, a.add(0, -1.2, 0), c.add(0, -1.2, 0), 1.2f, T);
        if (!school.isEmpty()) line(b, "Recite: " + school + ". Your own words, read back to you.");
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            BossFx.beam(sl, pal, a, c, 0.5f, 8);
            for (Player p : along(b, a, c, 1.2)) strike(b, p, dmg(b, 1.3f));
            sl.playSound(null, b.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.2f, 1.2f);
        });
        return T + 6;
    }

    public static int schoolPal(String s) {
        return switch (s) {
            case "fire" -> Fx.FIRE; case "ice" -> Fx.ICE; case "lightning" -> Fx.LIGHTNING; case "holy" -> Fx.GOLD; case "ender" -> Fx.VOID;
            case "blood" -> Fx.CRIMSON; case "evocation" -> Fx.MIRROR; case "nature" -> Fx.WIND; case "eldritch" -> Fx.DARK;
            default -> Fx.WATER;
        };
    }

    public static int pageStorm(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_SPIN);
        b.getNavigation().stop();
        Vec3 c = b.position();
        java.util.Set<UUID> hit = new java.util.HashSet<>();
        warnCircle(sl, c.add(0, 0.05, 0), 3f, 12);
        for (int i = 0; i <= 30; i += 2) {
            final double rad = 2 + i * 0.4;
            AstaFx.later(12 + i, () -> {
                if (!ok(b)) return;
                FxSend.ring(sl, Fx.GOLD, c.add(0, 1.0, 0), (float) rad - 0.3f, (float) rad, 0.2f, 3);
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3 + rad * 0.5;
                    BossFx.orb(sl, Fx.GOLD, c.add(Math.cos(a) * rad, 1.0, Math.sin(a) * rad), Vec3.ZERO, 0.18f, 3);
                }
                for (Player p : near(b, c.add(0, 1, 0), rad + 1)) {
                    double dist = flat(p.position().subtract(c)).length();
                    if (Math.abs(Math.hypot(p.getX() - c.x, p.getZ() - c.z) - rad) < 0.9 && hit.add(p.getUUID())) strike(b, p, dmg(b, 0.7f));
                }
            });
        }
        sl.playSound(null, b.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 2f, 1.4f);
        return 46;
    }

    // ================================================================== the Seventh Seal
    public static int verdict(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_SLASH);
        b.getNavigation().stop();
        int T = 22;
        charge(b, Fx.SILVER, T);
        Vec3 c = t.position();
        Vec3 d1 = new Vec3(1, 0, 1).normalize(), d2 = new Vec3(1, 0, -1).normalize();
        for (Vec3 d : new Vec3[]{d1, d2}) warnLine(sl, c.subtract(d.scale(7)).add(0, 0.1, 0), c.add(d.scale(7)).add(0, 0.1, 0), 1.2f, T);
        AstaFx.later(T, () -> {
            if (!ok(b)) return;
            java.util.Set<UUID> hit = new java.util.HashSet<>();
            for (Vec3 d : new Vec3[]{d1, d2}) {
                Vec3 a = c.subtract(d.scale(7)).add(0, 1, 0), e = c.add(d.scale(7)).add(0, 1, 0);
                BossFx.slash(sl, Fx.SILVER, c.add(0, 1, 0), d, new Vec3(0, 1, 0), 7f, 0.8f, 8, 0f, 1.2f);
                for (Player p : along(b, a, e, 1.2)) if (hit.add(p.getUUID())) strike(b, p, dmg(b, 1.3f));
            }
            FxSend.impactFrame(sl, c.add(0, 1, 0), 2, FxSend.FRAME_LIGHT, 18);
            sl.playSound(null, BlockPos(c), SoundEvents.TRIDENT_THUNDER, SoundSource.HOSTILE, 0.9f, 1.4f);
        });
        return T + 10;
    }

    public static int sealToll(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_CAST);
        b.getNavigation().stop();
        int n = Math.max(1, b.extra());
        for (int i = 0; i < n; i++) {
            AstaFx.later(i * 8, () -> {
                if (!ok(b) || !t.isAlive()) return;
                Vec3 at = t.position();
                warnCircle(sl, at.add(0, 0.05, 0), 1.6f, 12);
                Vec3 from = b.position().add(0, b.getBbHeight() + 0.8, 0);
                AstaFx.later(12, () -> {
                    if (!ok(b)) return;
                    BossFx.beam(sl, Fx.SILVER, from, at.add(0, 0.5, 0), 0.3f, 6);
                    FxSend.ring(sl, Fx.SILVER, at.add(0, 0.1, 0), 0.3f, 1.7f, 0.1f, 8);
                    for (Player p : near(b, at.add(0, 0.6, 0), 1.6)) strike(b, p, dmg(b, 0.5f));
                });
            });
        }
        sl.playSound(null, b.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.4f, 0.7f);
        return n * 8 + 14;
    }

    public static int finalMark(ExamBoss b, Player t) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setPose(P_RAISE);
        b.getNavigation().stop();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(6, 8);
        Vec3 safe = t.position().add(Math.cos(a) * d, 0, Math.sin(a) * d);
        if (b.home != null && safe.distanceTo(b.home) > Rifts.HALF - 4) safe = b.home.add(t.position().subtract(b.home).scale(-0.4));
        final Vec3 sv = safe;
        int T = 40;
        FxSend.ring(sl, Fx.GOLD, sv.add(0, 0.08, 0), 1.9f, 2.1f, 0.3f, T);
        BossFx.beam(sl, Fx.GOLD, sv, sv.add(0, 6, 0), 0.3f, T);
        BossFx.orb(sl, Fx.SILVER, t.position().add(0, t.getBbHeight() + 0.6, 0), Vec3.ZERO, 0.5f, T);
        if (t instanceof ServerPlayer sp) sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Final Mark - get into the circle of light!").withStyle(ChatFormatting.GOLD), true);
        AstaFx.later(T, () -> {
            if (!ok(b) || !t.isAlive()) return;
            if (Math.hypot(t.getX() - sv.x, t.getZ() - sv.z) <= 2.1) { FxSend.ring(sl, Fx.GOLD, sv.add(0, 0.1, 0), 0.3f, 2.4f, 0.1f, 8); return; }
            BossFx.beam(sl, Fx.SILVER, t.position().add(0, 12, 0), t.position(), 0.8f, 8);
            FxSend.impactFrame(sl, t.position().add(0, 1, 0), 3, FxSend.FRAME_LIGHT, 16);
            strike(b, t, dmg(b, 1.5f));
        });
        return T + 6;
    }

    /** The laws the broken seals have let loose, on everyone in the Hall. */
    public static void laws(ExamBoss b, ServerLevel sl, S s) {
        if (s.laws <= 0) return;
        Vec3 c = b.home != null ? b.home : b.position();
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(c, c).inflate(Rifts.HALF, 12, Rifts.HALF))) {
            if (p.isSpectator() || p.isCreative()) continue;
            if (s.laws >= 1) TimedModifiers.apply(p, net.minecraftforge.common.ForgeMod.ENTITY_GRAVITY.get(), GRAV, "Seal: Low Gravity", -0.6, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            if (s.laws >= 2) try { var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p); md.setMana(Math.max(0, md.getMana() - 2)); } catch (Throwable ignored) {}
            if (s.laws >= 3) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, LEAD, "Seal: Leaden", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            if (s.laws >= 4) TimedModifiers.apply(p, Attributes.ARMOR, FRAIL, "Seal: Frail", -4, AttributeModifier.Operation.ADDITION, 30);
        }
        if (s.laws >= 5) {
            TimedModifiers.apply(b, Attributes.MOVEMENT_SPEED, FERV, "Seal: Fervour", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            TimedModifiers.apply(b, Attributes.ATTACK_DAMAGE, FERV_D, "Seal: Fervour", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
        }
    }

    // ================================================================== phases, marks, damage
    public static void phase(ExamBoss b, int phase) {
        ServerLevel sl = (ServerLevel) b.level();
        S s = st(b);
        switch (b.kind()) {
            case 0 -> {
                line(b, "Second Trial. Break the pillars - while I am still standing in your way.");
                spawnMarks(b, sl, ExamMark.PILLAR, 4, 9);
            }
            case 1 -> {
                line(b, "Closed Book. You will have to open it.");
                spawnMarks(b, sl, ExamMark.TOME, 3, 4);
            }
            default -> {
                s.laws = Math.min(6, phase - 1);
                b.setExtra(7 - s.laws);
                String law = LAWS[s.laws - 1];
                line(b, "The " + ordinal(s.laws) + " seal breaks. " + law + ".");
                FxSend.ring(sl, Fx.SILVER, b.position().add(0, b.getBbHeight() + 0.8, 0), 0.4f, 6f, 0.1f, 14);
                FxSend.impactFrame(sl, b.position().add(0, 1.5, 0), 2, FxSend.FRAME_LIGHT, 20);
                sl.playSound(null, b.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6f, 0.6f);
            }
        }
    }

    public static String ordinal(int n) { return new String[]{"", "first", "second", "third", "fourth", "fifth", "sixth", "seventh"}[Math.max(0, Math.min(7, n))]; }

    public static void spawnMarks(ExamBoss b, ServerLevel sl, int kind, int n, double r) {
        S s = st(b);
        clearMarks(b);
        Vec3 c = b.home != null ? b.home : b.position();
        float hp = (kind == ExamMark.PILLAR ? 14f : 8f) * (1 + 0.2f * (b.rank - 1));
        for (int i = 0; i < n; i++) {
            ExamMark m = AddonEntities.EXAM_MARK.get().create(sl);
            if (m == null) continue;
            double a = i * Math.PI * 2 / n + Math.PI / 4;
            Vec3 at = kind == ExamMark.PILLAR ? c.add(Math.cos(a) * r, 0, Math.sin(a) * r) : b.position().add(Math.cos(a) * r, 2.6, Math.sin(a) * r);
            m.moveTo(at.x, at.y, at.z, 0, 0);
            m.setKind(kind);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
            m.setHealth(hp);
            m.getPersistentData().putBoolean(Rifts.SHADE_TAG, true);
            sl.addFreshEntity(m);
            s.marks.add(m.getUUID());
            FxSend.ring(sl, pal(b), at.add(0, 0.1, 0), 0.2f, 1.4f, 0.06f, 10);
        }
        b.guarded = !s.marks.isEmpty();
    }

    /** Its marks: the tomes orbit it; when the last one breaks, it can be hurt again. */
    public static void marksTick(ExamBoss b, ServerLevel sl, S s) {
        if (s.marks.isEmpty()) { b.guarded = false; return; }
        int alive = 0, i = 0;
        for (UUID u : s.marks) {
            Entity e = sl.getEntity(u);
            if (!(e instanceof ExamMark m) || !m.isAlive()) continue;
            alive++;
            if (m.kind() == ExamMark.TOME) {
                double a = b.tickCount * 0.05 + i * Math.PI * 2 / 3;
                m.teleportTo(b.getX() + Math.cos(a) * 4, b.getY() + 2.6 + Math.sin(b.tickCount * 0.1 + i) * 0.3, b.getZ() + Math.sin(a) * 4);
            }
            i++;
        }
        if (alive == 0) {
            s.marks.clear();
            b.guarded = false;
            line(b, b.kind() == 0 ? "...Passed. Now, the rest of the trial." : "Opened. Then read on.");
            FxSend.ring(sl, pal(b), b.position().add(0, 1, 0), 0.4f, 5f, 0.1f, 12);
        }
    }

    public static void clearMarks(ExamBoss b) {
        S s = STATE.get(b.getUUID());
        if (s == null || !(b.level() instanceof ServerLevel sl)) return;
        for (UUID u : s.marks) { Entity e = sl.getEntity(u); if (e != null) e.discard(); }
        s.marks.clear();
    }

    /** The Proctor's Shield Wall stops projectiles and spell bolts from in front of it. */
    public static float taken(ExamBoss b, DamageSource src) {
        if (b.kind() == 0 && b.extra() == 1 && src.getDirectEntity() instanceof Projectile pr) {
            Vec3 to = flat(pr.position().subtract(b.position()));
            if (to.normalize().dot(flat(b.getLookAngle()).normalize()) > 0.2) {
                if (b.level() instanceof ServerLevel sl) FxSend.ring(sl, Fx.GOLD, pr.position(), 0.2f, 0.9f, 0.05f, 6);
                return 0f;
            }
        }
        return 1f;
    }

    public static void onHurt(ExamBoss b, DamageSource src, float amount) {
        if (src.getEntity() instanceof Player p && valid(b, p)) b.focus = p.getUUID();
        if (b.kind() == 1 && src instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource sds && sds.spell() != null)
            st(b).school = sds.spell().getSchoolType().getId().getPath();   // the Archivist reads what you cast
    }

    public static void dying(ExamBoss b, int t) {
        ServerLevel sl = (ServerLevel) b.level();
        if (t == 1) {
            clearMarks(b);
            line(b, switch (b.kind()) {
                case 0 -> "Your guard holds. Go on.";
                case 1 -> "A fair hand. I have written it down.";
                default -> "The last seal is yours. Rise, Knight.";
            });
            STATE.remove(b.getUUID());
        }
        if (t % 6 == 0) FxSend.ring(sl, pal(b), b.position().add(0, 1, 0), 0.2f, 1.6f + t * 0.03f, 0.06f, 8);
    }

    private static net.minecraft.core.BlockPos BlockPos(Vec3 v) { return net.minecraft.core.BlockPos.containing(v); }

    /** Test hooks. */
    public static List<UUID> testMarks(ExamBoss b) { return st(b).marks; }
    public static int testLaws(ExamBoss b) { return st(b).laws; }
}
