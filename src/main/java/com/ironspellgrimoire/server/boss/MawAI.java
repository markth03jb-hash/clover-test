package com.ironspellgrimoire.server.boss;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.stellar.*;
import com.ironspellgrimoire.server.story.*;

import com.ironspellgrimoire.entity.Reacher;
import com.ironspellgrimoire.entity.StarlessMaw;
import com.ironspellgrimoire.registry.AddonEntities;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Starless Maw's fight, and its Reachers' (ASHFALL Arc IV ch5-6). Numbers as approved on the batch-3 sheet:
 * <ul>
 *   <li><b>Swallow</b> (all phases): it breathes in for 2 s - everyone is dragged toward the mouth - then bites (14)
 *       whoever is within 6 of it. Void motes: a marked circle under a mage, 6 a second and a half later.</li>
 *   <li><b>Starless Sky</b> (at 2/3): it puts out every light - each mage's Brand goes out and can't burn for 6 s. Then
 *       the star wakes in them (StoryArc4.starWakes: Brand V). From here, eaten stars rain (8 in marked circles).</li>
 *   <li><b>Hunger</b> (at 1/3): it eats the edge of the stone ring by ring - the safe circle closes from 22 to 11 over
 *       40 s; outside it you take 4 a second. (Shown with FX; no block changes.)</li>
 *   <li>Its weak point is the white core: hits from in front of the mouth do 50% more. Reachers rise round the
 *       ring every 15 s (at most 4).</li>
 * </ul>
 */
public final class MawAI {
    private MawAI() {}

    public static final float BITE = 14f, MOTE = 6f, RAIN = 8f, HUNGER = 4f, GRAB = 4f, GRAB_MANA = 8f;
    public static final int DOUSE = 120, HUNGER_TICKS = 800, SAFE0 = 22, SAFE1 = 11;

    public static Vec3 core(StarlessMaw b) { return b.position().add(0, b.getBbHeight() * 0.5, 0); }
    public static Vec3 facing(StarlessMaw b) { return Vec3.directionFromRotation(0, b.getYRot()); }

    public static Story.Party party(StarlessMaw b) { return b.level() instanceof ServerLevel sl ? Story.byId(sl.getServer(), b.party) : null; }
    public static Vec3 centre(StarlessMaw b) {
        Story.Party pt = party(b);
        return pt != null ? StoryStage.at(pt.id, StoryStage.HEART, 0, 0, 0) : b.home != null ? b.home.add(0, -3.5, 16) : b.position();
    }

    public static List<ServerPlayer> players(StarlessMaw b) {
        List<ServerPlayer> out = new ArrayList<>();
        Vec3 c = centre(b);
        for (ServerPlayer p : ((ServerLevel) b.level()).getEntitiesOfClass(ServerPlayer.class, new AABB(c, c).inflate(40, 20, 40)))
            if (p.isAlive() && !p.isSpectator() && !p.isCreative()) out.add(p);
        return out;
    }

    /** The white core: hits from in front of the mouth do 50% more. */
    public static float taken(StarlessMaw b, DamageSource src) {
        Entity a = src.getEntity();
        if (a == null) return 1f;
        Vec3 to = a.position().subtract(b.position());
        to = new Vec3(to.x, 0, to.z);
        if (to.lengthSqr() < 1e-4) return 1f;
        return to.normalize().dot(facing(b)) > 0.85 ? 1.5f : 1f;
    }

    public static void tick(StarlessMaw b) {
        ServerLevel sl = (ServerLevel) b.level();
        long now = sl.getGameTime();
        Vec3 c = centre(b);
        if (b.home != null && b.position().distanceToSqr(b.home) > 0.01) b.setPos(b.home.x, b.home.y, b.home.z);
        Vec3 look = c.subtract(b.position());
        b.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z))); b.setYHeadRot(b.getYRot()); b.setYBodyRot(b.getYRot());
        if (now % 6 == 0) {   // eaten stars spiral in
            ThreadLocalRandom r = ThreadLocalRandom.current();
            double a = r.nextDouble(Math.PI * 2);
            Vec3 from = core(b).add(Math.cos(a) * 5, r.nextDouble(-3, 3), Math.sin(a) * 5);
            Kit.orb(sl, Fx.SILVER, from, core(b).subtract(from).scale(0.06), 0.18f, 18);
        }
        if (b.phase() >= 3) hungerFx(b, sl, c, now);
        Story.Party pt = party(b);
        if (pt != null && Story.talking(pt)) return;   // it waits while the story speaks
        List<ServerPlayer> ps = players(b);
        if (ps.isEmpty()) return;
        int ph = b.phase();
        if (now < b.pullUntil) for (ServerPlayer p : ps) {   // Swallow: breathing in
            Vec3 d = core(b).subtract(p.position());
            if (d.length() > 1.5) { p.setDeltaMovement(p.getDeltaMovement().add(d.normalize().scale(0.09))); p.hurtMarked = true; }
        }
        if (--b.swallowCd <= 0) { b.swallowCd = ph >= 3 ? 130 : 170; swallow(b, sl); }
        if (--b.boltCd <= 0) { b.boltCd = ph >= 3 ? 30 : ph == 2 ? 40 : 50; mote(b, sl, ps.get(ThreadLocalRandom.current().nextInt(ps.size())).position()); }
        if (ph >= 2 && --b.rainCd <= 0) { b.rainCd = 180; for (ServerPlayer p : ps) rain(b, sl, p.position()); }
        if (--b.reachCd <= 0) { b.reachCd = 300; reachers(b, sl, c, 2); }
        if (ph >= 3) hunger(b, sl, c, ps, now);
    }

    public static void swallow(StarlessMaw b, ServerLevel sl) {
        b.pullUntil = sl.getGameTime() + 40;
        for (int i = 0; i < 4; i++) {
            final int ii = i;
            AstaFx.later(i * 10, () -> FxSend.ring(sl, Fx.VOID, core(b), 9f - ii * 2, 0.6f, 0.2f, 10));
        }
        sl.playSound(null, b.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 0.5f);
        b.setPose(1);
        AstaFx.later(40, () -> {
            if (!b.isAlive()) return;
            b.setPose(2);
            Vec3 m = core(b).add(facing(b).scale(2));
            FxSend.ring(sl, Fx.VOID, m, 0.5f, 6f, 1.5f, 10);
            FxSend.shake(sl, m, 0.7f, 10, 30);
            sl.playSound(null, BlockPos.containing(m), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 2f, 0.4f);
            for (ServerPlayer p : players(b)) if (p.position().add(0, 1, 0).distanceTo(m) <= 6) { p.invulnerableTime = 0; p.hurt(b.damageSources().mobAttack(b), BITE); }
            AstaFx.later(10, () -> { if (b.isAlive()) b.setPose(0); });
        });
    }

    /** A void mote: a marked circle, then 6 inside it. */
    public static void mote(StarlessMaw b, ServerLevel sl, Vec3 at) {
        Vec3 g = FxLib.ground(sl, at.x, at.y + 1, at.z, 6);
        final Vec3 c = g != null ? g : at;
        FxSend.ring(sl, Fx.VOID, c.add(0, 0.05, 0), 2.3f, 2.5f, 0.05f, 30);
        FxSend.trail(sl, Fx.VOID, core(b), c.add(0, 1, 0), 0.2f, 30);
        AstaFx.later(30, () -> {
            if (!b.isAlive()) return;
            Kit.orb(sl, Fx.VOID, c.add(0, 0.5, 0), Vec3.ZERO, 1.6f, 10);
            FxSend.ring(sl, Fx.VOID, c.add(0, 0.1, 0), 0.3f, 2.5f, 0.5f, 10);
            for (ServerPlayer p : players(b)) if (p.position().distanceTo(c) <= 2.5) { p.invulnerableTime = 0; p.hurt(b.damageSources().indirectMagic(b, b), MOTE); }
        });
    }

    /** Eaten stars rain back down (phase 2+): a marked circle round each mage, 8 inside it. */
    public static void rain(StarlessMaw b, ServerLevel sl, Vec3 near) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 at = near.add(r.nextDouble(-3, 3), 0, r.nextDouble(-3, 3));
        Vec3 g = FxLib.ground(sl, at.x, at.y + 2, at.z, 8);
        final Vec3 c = g != null ? g : at;
        FxSend.ring(sl, Fx.SILVER, c.add(0, 0.05, 0), 2.3f, 2.5f, 0.05f, 30);
        Stars.show(sl, c.add(0, 14, 0), 30, false);
        AstaFx.later(30, () -> {
            if (!b.isAlive()) return;
            FxSend.beam(sl, Fx.SILVER, c.add(0, 14, 0), c, 0.4f, 8);
            Stars.burst(sl, c.add(0, 0.5, 0), 1.2f);
            for (ServerPlayer p : players(b)) if (p.position().distanceTo(c) <= 2.5) { p.invulnerableTime = 0; p.hurt(b.damageSources().indirectMagic(b, b), RAIN); }
        });
    }

    /** Hunger (phase 3): the edge is eaten ring by ring; outside the safe circle you take 4 a second. */
    public static void hungerFx(StarlessMaw b, ServerLevel sl, Vec3 c, long now) {
        if (b.hungerAt == 0) b.hungerAt = now;
        double safe = safe(b, now);
        if (now % 10 == 0) {
            FxSend.ring(sl, Fx.VOID, c.add(0, 0.1, 0), (float) safe, (float) safe + 0.4f, 1.2f, 12);
            for (int k = 0; k < 6; k++) {
                double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2), rr = safe + 1 + ThreadLocalRandom.current().nextDouble(Math.max(0.5, SAFE0 - safe));
                Kit.orb(sl, Fx.VOID, c.add(Math.cos(a) * rr, 0.4, Math.sin(a) * rr), new Vec3(0, 0.05, 0), 0.6f, 14);
            }
        }
    }

    public static void hunger(StarlessMaw b, ServerLevel sl, Vec3 c, List<ServerPlayer> ps, long now) {
        double safe = safe(b, now);
        if (now % 20 == 0) for (ServerPlayer p : ps) {
            if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= safe) continue;
            p.invulnerableTime = 0;
            p.hurt(b.damageSources().indirectMagic(b, b), HUNGER);
            p.displayClientMessage(Component.literal("The Maw is eating the edge - get to the middle!").withStyle(ChatFormatting.DARK_PURPLE), true);
        }
    }

    public static double safe(StarlessMaw b, long now) {
        if (b.hungerAt == 0) return SAFE0;
        return SAFE0 - (SAFE0 - SAFE1) * Math.min(1.0, (now - b.hungerAt) / (double) HUNGER_TICKS);
    }

    public static void reachers(StarlessMaw b, ServerLevel sl, Vec3 c, int n) {
        int have = sl.getEntitiesOfClass(Reacher.class, new AABB(c, c).inflate(30, 10, 30), Reacher::isAlive).size();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Story.Party pt = party(b);
        for (int i = 0; i < n && have < 4; i++, have++) {
            double a = r.nextDouble(Math.PI * 2), rr = 6 + r.nextDouble(11);
            Vec3 at = c.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
            spawnReacher(sl, pt, StoryStage.HEART, at);
        }
    }

    public static Reacher spawnReacher(ServerLevel sl, Story.Party pt, int place, Vec3 at) {
        Reacher m = AddonEntities.REACHER.get().create(sl);
        if (m == null) return null;
        Vec3 g = FxLib.ground(sl, at.x, at.y + 4, at.z, 10);
        Vec3 p = g != null ? g : at;
        m.moveTo(p.x, p.y, p.z, ThreadLocalRandom.current().nextFloat() * 360, 0);
        if (pt != null) { StoryArc1.tag(m, pt, place); m.getPersistentData().putInt("isg_bout", pt.id); }
        sl.addFreshEntity(m);
        FxSend.ring(sl, Fx.VOID, p.add(0, 0.05, 0), 0.2f, 1.4f, 0.05f, 16);
        sl.playSound(null, BlockPos.containing(p), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.6f, 0.6f);
        return m;
    }

    public static void phase(StarlessMaw b, int ph) {
        ServerLevel sl = (ServerLevel) b.level();
        b.setTransforming(40);
        if (ph == 2) {   // Starless Sky: every light goes out
            FxSend.ring(sl, Fx.VOID, core(b), 0.5f, 30f, 3f, 30);
            FxSend.impactFrame(sl, core(b), 6, false, 60);
            sl.playSound(null, b.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2f, 0.4f);
            for (ServerPlayer p : players(b)) {
                Brand.douse(p, DOUSE);
                p.displayClientMessage(Component.literal("STARLESS SKY - your light goes out").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
            }
            Story.Party pt = party(b);
            if (pt != null) StoryArc4.starWakes(sl.getServer(), pt);
        } else if (ph == 3) {   // Hunger
            b.hungerAt = sl.getGameTime();
            FxSend.shake(sl, core(b), 0.9f, 30, 60);
            sl.playSound(null, b.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2f, 0.4f);
            for (ServerPlayer p : players(b)) p.displayClientMessage(Component.literal("HUNGER - it begins to eat the edge of the stone").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
        }
    }

    public static void dying(StarlessMaw b, int t) {
        ServerLevel sl = (ServerLevel) b.level();
        if (t % 8 == 0) { Stars.burst(sl, core(b).add(ThreadLocalRandom.current().nextDouble(-3, 3), ThreadLocalRandom.current().nextDouble(-2, 2), 0), 1.5f); FxSend.ring(sl, Fx.SILVER, core(b), 0.5f, 4f + t * 0.1f, 0.4f, 12); }
        if (t == 1) sl.playSound(null, b.blockPosition(), SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 2f, 0.4f);
        if (t == 60) {   // it gives back the stars it ate
            for (int k = 0; k < 24; k++) {
                double a = k * Math.PI / 12;
                FxSend.beam(sl, Fx.SILVER, core(b), core(b).add(Math.cos(a) * 20, 18, Math.sin(a) * 20), 0.15f, 30);
            }
            FxSend.impactFrame(sl, core(b), 6, FxSend.FRAME_LIGHT, 60);
            Story.Party pt = party(b);
            if (pt != null) StoryArc4.mawFell(sl.getServer(), pt);
        }
    }

    // ------------------------------------------------------------------ the Reachers
    public static void reach(Reacher r) {
        ServerLevel sl = (ServerLevel) r.level();
        if (r.tickCount % 12 == 0) Kit.orb(sl, Fx.VOID, r.position().add(0, 0.1, 0), new Vec3(0, 0.03, 0), 0.5f, 14);
        ServerPlayer near = null;
        double best = 3.5;
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, r.getBoundingBox().inflate(4)))
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceTo(r) < best) { best = p.distanceTo(r); near = p; }
        if (near == null) { if (r.holding() != -1) r.setHolding(-1); r.grabCd = Math.max(r.grabCd, 10); return; }
        if (r.holding() != near.getId()) r.setHolding(near.getId());
        if (--r.grabCd > 0) return;
        r.grabCd = 30;
        near.invulnerableTime = 0;
        near.hurt(r.damageSources().mobAttack(r), GRAB);
        testGrabs++;
        MagicData d = MagicData.getPlayerMagicData(near);
        d.setMana(Math.max(0, d.getMana() - GRAB_MANA));
        FxSend.trail(sl, Fx.VOID, r.position().add(0, 2.6, 0), near.position().add(0, 1, 0), 0.15f, 8);
        sl.playSound(null, near.blockPosition(), SoundEvents.SCULK_CLICKING, SoundSource.HOSTILE, 1f, 0.6f);
    }

    public static int testGrabs;

    /** Reachers shy from the Brand's light: a mage whose Brand burns hits them 50% harder. */
    public static float reacherTaken(Reacher r, DamageSource src) {
        return src.getEntity() instanceof ServerPlayer p && Brand.burning(p) ? 1.5f : 1f;
    }
}
