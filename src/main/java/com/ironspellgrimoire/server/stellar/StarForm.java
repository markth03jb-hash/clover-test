package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Star Form - the Stellar Half's seventh page, Stellar Crown (90 s, 100 mana, 40 s).
 * <ul>
 *   <li>A halo of 6 stars turns round you. They are your stars like any other (Star Step lands on them, Collapse Point
 *       takes them, a new star past your limit pushes the oldest out) - when the last of them is gone, so is the form.</li>
 *   <li>Star Step costs no cooldown, up to 3 in a row; the third puts its normal 4 s on.</li>
 *   <li>Foes inside the shape your stars make (or within 4 blocks of you while fewer than 3 are out) are 30% slower.</li>
 *   <li>Polar Night (cast Stellar Crown again, once a form): the sky goes dark, 12 stars ring you 10 blocks out and lance
 *       inward (5 each), then the ring stands as a wall no foe can cross for 10 s.</li>
 * </ul>
 * The page's own cooldown waits for the form to end, like Gale Form's (GaleForm).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StarForm {
    private StarForm() {}

    public static final int HALO = 6, TIME = 400 * ModeTime.LONGER, FREE_STEPS = 3, RECAST = 20;
    public static final int POLAR_STARS = 12, WALL = 200;
    public static final double POLAR_R = 10, SLOW_R = 4;
    public static final float LANCE = 5f;
    public static final UUID SLOW = UUID.fromString("c3f1a6d2-8b4e-4d59-a7c1-6e2f9b0d3a15");

    public static final class S {
        public long until;
        public final List<Stars.Star> halo = new ArrayList<>();
        public boolean polarUsed;
        public int steps;
        public int fullCd; public long castAt;
        // Polar Night's wall
        public Vec3 wallC; public long wallUntil; public int wallFx = -1;
        public final Map<UUID, Boolean> inside = new HashMap<>();
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new S()); }

    public static boolean in(ServerPlayer p) {
        S s = STATE.get(p.getUUID());
        return s != null && s.until > p.level().getGameTime();
    }

    public static int haloSize(ServerPlayer p) { return HALO + SkyTrees.extraHalo(p); }
    public static int time(ServerPlayer p) { return TIME + SkyTrees.extraCrownTime(p); }

    /** The page: the form opens - or, already in it, Polar Night. */
    public static void crown(ServerPlayer p, float power) {
        if (in(p)) { polarNight(p); return; }
        ServerLevel sl = p.serverLevel();
        S s = st(p);
        s.until = sl.getGameTime() + time(p);
        s.polarUsed = false;
        s.steps = 0;
        s.halo.clear();
        int n = haloSize(p);
        for (int i = 0; i < n; i++) {
            Stars.Star star = Stars.place(sl, p.getUUID(), haloAt(p, i, n, sl.getGameTime()), time(p) + 40, false, 99);
            star.power = 0.8f;
            s.halo.add(star);
        }
        Stars.burst(sl, p.position().add(0, 2.2, 0), 1.8f);
        FxSend.ring(sl, Fx.GOLD, p.position().add(0, 0.1, 0), 0.4f, 3.2f, 0.06f, 14);
        sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4f, 1.2f);
        p.displayClientMessage(Component.literal("Star Form - the crown of stars is yours").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        sendForm(p, time(p));
    }

    /** Crowned Star (StarResonance): the halo fills up to {@code n} stars. */
    public static void grow(ServerPlayer p, int n) {
        if (!in(p)) return;
        S s = st(p);
        ServerLevel sl = p.serverLevel();
        List<Stars.Star> h = halo(p);
        int need = n - h.size();
        for (int i = 0; i < need; i++) {
            Stars.Star star = Stars.place(sl, p.getUUID(), haloAt(p, h.size(), n, sl.getGameTime()), (int) Math.max(40, s.until - sl.getGameTime()) + 1240, false, 99);
            star.power = 0.8f;
            s.halo.add(star);
        }
    }
    /** Crowned Star: the form lasts at least until {@code until} (while Starborn burns). */
    public static void hold(ServerPlayer p, long until) { S s = STATE.get(p.getUUID()); if (s != null && s.until != 0 && s.until < until) s.until = until; }
    public static int testHalo(ServerPlayer p) { return halo(p).size(); }
    public static long testUntil(ServerPlayer p) { S s = STATE.get(p.getUUID()); return s == null ? 0 : s.until; }

    /** Where halo star {@code i} of {@code n} stands now: a tilted ring over your shoulders, slowly turning. */
    public static Vec3 haloAt(ServerPlayer p, int i, int n, long now) {
        double a = now * 0.05 + i * Math.PI * 2 / n;
        return p.position().add(Math.cos(a) * 1.6, 2.3 + Math.sin(a * 2) * 0.15, Math.sin(a) * 1.6);
    }

    /** The halo stars still out. */
    public static List<Stars.Star> halo(ServerPlayer p) {
        S s = STATE.get(p.getUUID());
        if (s == null) return List.of();
        List<Stars.Star> out = Stars.of(p.getUUID());
        s.halo.removeIf(h -> !out.contains(h));
        return s.halo;
    }

    public static void end(ServerPlayer p, String why) {
        S s = STATE.get(p.getUUID());
        if (s == null || s.until == 0) return;
        s.until = 0;
        for (Stars.Star h : new ArrayList<>(s.halo)) Stars.remove(p.getUUID(), h);
        s.halo.clear();
        sendForm(p, 0);
        p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.GOLD), true);
        int left = (int) Math.max(0, s.fullCd - (p.level().getGameTime() - s.castAt));
        if (left > 0) try {
            var cd = MagicData.getPlayerMagicData(p).getPlayerCooldowns();
            cd.addCooldown(AddonSpellRegistry.STELLAR_CROWN.get(), left);
            cd.syncToPlayer(p);
        } catch (Throwable ignored) {}
    }

    /** The form's look on the client (the halo is the stars themselves; this adds the crown and the star mantle). */
    public static void sendForm(ServerPlayer p, int life) {
        var k = new com.ironspellgrimoire.network.FxPacket();
        k.shape = Stars.SHAPE; k.h = 10; k.id = p.getId(); k.life = life; k.c = p.position();
        FxSend.sendNear(p.serverLevel(), p.position(), k);
    }

    // ------------------------------------------------------------------ Polar Night
    public static void polarNight(ServerPlayer p) {
        S s = st(p);
        if (s.polarUsed) {
            p.displayClientMessage(Component.literal("Polar Night falls once a form.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        s.polarUsed = true;
        ServerLevel sl = p.serverLevel();
        Vec3 c = p.position();
        var k = new com.ironspellgrimoire.network.FxPacket();   // the sky darkens (StarFxClient kind 11)
        k.shape = Stars.SHAPE; k.h = 11; k.c = c; k.life = 40 + WALL; k.r = (float) POLAR_R;
        FxSend.sendNear(sl, c, k);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 0.5f);
        List<Vec3> ring = new ArrayList<>();
        for (int i = 0; i < POLAR_STARS; i++) {
            double a = i * Math.PI * 2 / POLAR_STARS;
            Vec3 at = c.add(Math.cos(a) * POLAR_R, 1.6, Math.sin(a) * POLAR_R);
            ring.add(at);
            final int ii = i;
            AstaFx.later(i, () -> { Stars.burst(sl, at, 0.6f); Stars.show(sl, at, 40 + WALL - ii, true); });
        }
        for (int i = 0; i < POLAR_STARS; i++) Stars.line(sl, ring.get(i), ring.get((i + 1) % POLAR_STARS), 0.05f, 40 + WALL);
        AstaFx.later(20, () -> {   // the lances, all inward
            if (!alive(p)) return;
            for (Vec3 from : ring) StarPages.lance(p, sl, from, c.add(0, 1.0, 0), LANCE, "stellar_crown");
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.8f, 1.6f);
        });
        AstaFx.later(30, () -> {   // and the ring stands
            if (!alive(p)) return;
            s.wallC = c; s.wallUntil = sl.getGameTime() + WALL;
            s.inside.clear();
            for (LivingEntity t : enemies(sl, p, new AABB(c, c).inflate(POLAR_R + 6, 8, POLAR_R + 6)))
                s.inside.put(t.getUUID(), hz(t.position().subtract(c)).length() < POLAR_R);
            s.wallFx = FxSend.wall(sl, Fx.GOLD, c.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), (float) POLAR_R, (float) POLAR_R + 0.2f, -180, 180, 4f, WALL, 0, 0);
        });
    }

    /** The wall holds: inside stays inside, outside stays out. */
    public static void wallTick(ServerPlayer p, S s, ServerLevel sl, long now) {
        if (s.wallC == null) return;
        if (now > s.wallUntil) { s.wallC = null; s.inside.clear(); return; }
        Vec3 c = s.wallC;
        for (LivingEntity t : enemies(sl, p, new AABB(c, c).inflate(POLAR_R + 4, 8, POLAR_R + 4))) {
            Vec3 d = hz(t.position().subtract(c));
            double r = d.length();
            Boolean in = s.inside.get(t.getUUID());
            if (in == null) { s.inside.put(t.getUUID(), r < POLAR_R); continue; }
            if (r < 1e-3) continue;
            Vec3 n = d.normalize();
            if (in && r > POLAR_R - 0.6) {
                Vec3 to = c.add(n.scale(POLAR_R - 0.8));
                t.teleportTo(to.x, t.getY(), to.z);
                t.setDeltaMovement(n.scale(-0.3));
                t.hurtMarked = true;
            } else if (!in && r < POLAR_R + 0.6) {
                Vec3 to = c.add(n.scale(POLAR_R + 0.8));
                t.teleportTo(to.x, t.getY(), to.z);
                t.setDeltaMovement(n.scale(0.3));
                t.hurtMarked = true;
            }
        }
    }

    // ------------------------------------------------------------------ the slow
    /** Inside the shape of the stars (2D, round the stars' middle), or near you with fewer than 3. */
    public static boolean caught(ServerPlayer p, List<Stars.Star> stars, Vec3 at) {
        if (stars.size() < 3) return hz(at.subtract(p.position())).length() <= SLOW_R;
        List<Vec3> pts = new ArrayList<>();
        Vec3 mid = Vec3.ZERO;
        for (Stars.Star s0 : stars) { pts.add(s0.pos); mid = mid.add(s0.pos); }
        final Vec3 m = mid.scale(1.0 / pts.size());
        pts.sort((a, b) -> Double.compare(Math.atan2(a.z - m.z, a.x - m.x), Math.atan2(b.z - m.z, b.x - m.x)));
        boolean in = false;   // even-odd over the star polygon (ordered round its middle)
        for (int i = 0, j = pts.size() - 1; i < pts.size(); j = i++) {
            Vec3 a = pts.get(i), b = pts.get(j);
            if ((a.z > at.z) != (b.z > at.z) && at.x < (b.x - a.x) * (at.z - a.z) / (b.z - a.z) + a.x) in = !in;
        }
        return in;
    }

    // ------------------------------------------------------------------ the ticking
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        S s = STATE.get(p.getUUID());
        if (s == null) return;
        tick(p, s);
    }

    public static void tick(ServerPlayer p, S s) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        wallTick(p, s, sl, now);
        if (s.until == 0) return;
        if (now >= s.until) { end(p, "Star Form ends"); return; }
        List<Stars.Star> h = halo(p);
        if (h.isEmpty()) { end(p, "Your halo is spent - Star Form ends"); return; }
        if (now % 4 == 0) for (int i = 0; i < h.size(); i++) Stars.move(h.get(i), haloAt(p, i, h.size(), now + 4), 4);
        if (now % 10 == 0) {
            List<Stars.Star> mine = Stars.of(p.getUUID());
            for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(24, 8, 24)))
                if (caught(p, mine, t.position()))
                    TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, SLOW, "Star Form", -0.3, AttributeModifier.Operation.MULTIPLY_TOTAL, 15);
        }
    }

    // ------------------------------------------------------------------ cooldowns: Star Step free x3, the page waits
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCooldown(SpellCooldownAddedEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getSpell() == AddonSpellRegistry.STELLAR_CROWN.get()) {
            S s = st(p);
            if (!in(p)) { s.fullCd = e.getEffectiveCooldown(); s.castAt = p.level().getGameTime(); }
            e.setEffectiveCooldown(RECAST);   // while it's up: Polar Night's recast
        } else if (e.getSpell() == AddonSpellRegistry.STAR_STEP.get() && in(p)) {
            S s = st(p);
            if (++s.steps < FREE_STEPS) e.setEffectiveCooldown(0);
            else s.steps = 0;   // the third: its normal 4 s
        }
    }

    /** Test hooks. */
    public static void testReset(ServerPlayer p) {
        S s = STATE.remove(p.getUUID());
        if (s == null) return;
        for (Stars.Star h : s.halo) Stars.remove(p.getUUID(), h);
        if (s.wallFx >= 0) FxSend.kill(p.serverLevel(), s.wallFx, p.position());
        sendForm(p, 0);
        var k = new com.ironspellgrimoire.network.FxPacket();   // and the night lifts
        k.shape = Stars.SHAPE; k.h = 11; k.c = p.position(); k.life = 0;
        FxSend.sendNear(p.serverLevel(), p.position(), k);
    }
    public static void testTick(ServerPlayer p) { S s = STATE.get(p.getUUID()); if (s != null) tick(p, s); }
    public static boolean testWall(ServerPlayer p) { S s = STATE.get(p.getUUID()); return s != null && s.wallC != null; }
    /** Flat (y = 0), keeping the length - FxUtil.flat normalizes. */
    public static Vec3 hz(Vec3 v) { return new Vec3(v.x, 0, v.z); }
}
