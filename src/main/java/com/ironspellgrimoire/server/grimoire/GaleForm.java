package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Gale Form: the Wind Grimoire's Spirit Dive, reworked (the same page, cost, cooldown and time).
 * <ul>
 *   <li>It drains 3 mana a second; it ends when your mana runs out, or its time does.</li>
 *   <li>Every third wind page you cast in it fires twice - the second time at 60%.</li>
 *   <li>Dodge: double-tap a direction - you dash 5 blocks that way and leave a push-gust that throws foes within 3 back
 *       (no harm; 1.5 s between dodges).</li>
 *   <li>Skybreaker: cast Spirit Dive again while in it - you spiral down to where you look (up to 25 blocks) and leave a
 *       tornado for 3 s: it pulls foes within 6 in (2 every half second), then throws them up (10). 20 s between;
 *       60 of its 100 mana come back.</li>
 * </ul>
 * Spirit Dive's own cooldown waits until the form ends: while you're in it the page shows Skybreaker's 20 s, and when
 * the form closes the rest of the page's real cooldown (counted from when you cast it) is put back.
 * The looks are on the client (client/FxForms.spiritForm: a wind mantle, two energy wings, a wind-spirit's shape over
 * your shoulders); the stars the wings leave behind once the Stellar Half is open are StellarCombos'.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class GaleForm {
    private GaleForm() {}

    public static final int DRAIN = 3, DODGE_CD = 30, SKY_CD = 400, TWISTER = 60;
    public static final double DODGE = 1.55, SKY_REACH = 25, PULL_R = 6;
    public static final float PULL_DMG = 2f, THROW_DMG = 10f, ECHO = 0.6f;

    public static final class S {
        public int casts;
        public long dodgeReady, castAt;
        public int fullCd;   // the page's real cooldown, put back when the form ends
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new S()); }

    public static boolean in(ServerPlayer p) { return WindFx.diving(p); }

    // ------------------------------------------------------------------ every third wind page, twice
    /** A wind page was cast (spells/WindSpell): the third in the form fires again at 60%. True if it's the echo's turn. */
    public static boolean third(ServerPlayer p, String id) {
        if (!in(p) || !SkyTrees.WIND_PAGES.contains(id) || StellarCombos.isStar(id) || id.equals("spirit_dive")) return false;
        S s = st(p);
        if (++s.casts % 3 != 0) return false;
        ServerLevel sl = p.serverLevel();
        FxSend.ring(sl, Fx.WIND, p.position().add(0, 1.0, 0), 0.4f, 2.2f, 0.06f, 10);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.6f, 1.9f);
        return true;
    }

    // ------------------------------------------------------------------ the dodge
    /** Double-tapped a direction (client/GaleFormClient): 0 forward, 1 back, 2 left, 3 right. */
    public static void dodge(ServerPlayer p, int dir) {
        if (!in(p)) return;
        S s = st(p);
        long now = p.level().getGameTime();
        if (now < s.dodgeReady) return;
        s.dodgeReady = now + DODGE_CD;
        Vec3 f = flat(p.getLookAngle());
        if (f.lengthSqr() < 1e-4) f = new Vec3(0, 0, 1);
        f = f.normalize();
        Vec3 r = new Vec3(-f.z, 0, f.x);
        Vec3 d = switch (dir) { case 1 -> f.scale(-1); case 2 -> r.scale(-1); case 3 -> r; default -> f; };
        ServerLevel sl = p.serverLevel();
        Vec3 from = p.position();
        for (LivingEntity t : enemies(sl, p, new AABB(from, from).inflate(3))) {   // the push-gust left behind: no harm, only wind
            Vec3 away = hz(t.position().subtract(from));
            if (away.lengthSqr() > 1e-4 && away.length() <= 3.2) Kit.push(t, away.normalize(), 1.2, 0.35);
        }
        p.setDeltaMovement(d.scale(DODGE).add(0, 0.12, 0));
        p.hurtMarked = true;
        p.resetFallDistance();
        FxSend.ring(sl, Fx.WIND, from.add(0, 0.6, 0), 0.3f, 3f, 0.08f, 10);
        FxSend.trail(sl, Fx.WIND, from.add(0, 1, 0), from.add(d.scale(5)).add(0, 1, 0), 0.08f, 8);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.7f, 1.7f);
    }

    // ------------------------------------------------------------------ Skybreaker
    /** Spirit Dive cast again in the form. */
    public static void skybreaker(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        skybreaker(p, clip(p.serverLevel(), p, eye, eye.add(p.getLookAngle().scale(SKY_REACH))));
    }

    public static void skybreaker(ServerPlayer p, Vec3 aim) {
        ServerLevel sl = p.serverLevel();
        Vec3 land = ZenonAI.ground(sl, aim);
        final Vec3 end = land;
        Vec3 start = p.position();
        try { var md = MagicData.getPlayerMagicData(p); md.setMana(md.getMana() + 60); } catch (Throwable ignored) {}
        int T = 12;
        for (int k = 1; k <= T; k++) {   // the spiral down
            final int kk = k;
            AstaFx.later(k, () -> {
                if (!alive(p)) return;
                double t = kk / (double) T, a = t * Math.PI * 4, rad = 2.2 * (1 - t);
                Vec3 at = start.lerp(end, t).add(Math.cos(a) * rad, Math.sin(Math.PI * t) * 2.5, Math.sin(a) * rad);
                Vec3 prev = p.position();
                p.teleportTo(sl, at.x, at.y, at.z, p.getYRot(), p.getXRot());
                p.resetFallDistance();
                FxSend.trail(sl, Fx.WIND, prev.add(0, 1, 0), at.add(0, 1, 0), 0.12f, 8);
            });
        }
        AstaFx.later(T + 1, () -> {
            if (!alive(p)) return;
            p.setDeltaMovement(0, 0.2, 0); p.hurtMarked = true;
            FxLib.shockRing(sl, Fx.WIND, end.add(0, 0.05, 0), 2f);
            sl.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8f, 1.5f);
            twister(p, sl, end);
        });
    }

    /** The tornado Skybreaker leaves: it pulls foes in (2 every half second), then throws them up (10). */
    public static void twister(ServerPlayer p, ServerLevel sl, Vec3 c) {
        final int TWISTER = SkyTrees.longTwister(p) ? 100 : GaleForm.TWISTER;   // Long Twister: 5 s
        for (int age = 0; age <= TWISTER; age++) {
            final int a = age;
            AstaFx.later(a, () -> {
                WindFx.tornadoPacket(sl, c, 2.4f, 7f, a, Vec3.ZERO);
                if (!alive(p) || (a % 2 != 0 && a != TWISTER)) return;
                List<LivingEntity> near = enemies(sl, p, new AABB(c, c).inflate(PULL_R, 6, PULL_R));
                for (LivingEntity t : near) {
                    Vec3 in = hz(c.subtract(t.position()));
                    if (in.length() > PULL_R + 0.5) continue;
                    if (a < TWISTER) {
                        if (in.lengthSqr() > 0.25) t.setDeltaMovement(t.getDeltaMovement().scale(0.5).add(in.normalize().scale(0.28)).add(0, 0.05, 0));
                        t.hurtMarked = true;
                        if (a % 10 == 0) AstaFx.damage(p, t, PULL_DMG, "spirit_dive");
                    } else {   // and up they go
                        t.setDeltaMovement(t.getDeltaMovement().add(0, 1.25, 0));
                        t.hurtMarked = true;
                        AstaFx.damage(p, t, THROW_DMG, "spirit_dive");
                    }
                }
                if (a == TWISTER) sl.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.2f, 0.6f);
            });
        }
    }

    // ------------------------------------------------------------------ the page's cooldown waits for the form
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCooldown(SpellCooldownAddedEvent.Pre e) {
        if (e.getSpell() != AddonSpellRegistry.SPIRIT_DIVE.get() || !(e.getEntity() instanceof ServerPlayer p)) return;
        S s = st(p);
        if (!in(p)) { s.fullCd = e.getEffectiveCooldown(); s.castAt = p.level().getGameTime(); s.casts = 0; }   // the form opening
        e.setEffectiveCooldown(SKY_CD);   // while it's open: Skybreaker's 20 s
    }

    /** The form closed (WindFx): the page's real cooldown, less the time already gone since it was cast. */
    public static void closed(ServerPlayer p) {
        S s = st(p);
        int left = (int) Math.max(0, s.fullCd - (p.level().getGameTime() - s.castAt));
        s.casts = 0;
        if (left <= 0) return;
        try {
            var cd = MagicData.getPlayerMagicData(p).getPlayerCooldowns();
            cd.addCooldown(AddonSpellRegistry.SPIRIT_DIVE.get(), left);
            cd.syncToPlayer(p);
        } catch (Throwable ignored) {}
    }

    /** 3 mana a second; out of mana, out of the form. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        drain(p);
    }

    /** One second of the form: 3 mana. */
    public static void drain(ServerPlayer p) {
        if (!in(p) || p.isCreative()) return;
        var md = MagicData.getPlayerMagicData(p);
        float left = md.getMana() - (SkyTrees.steadyGale(p) ? 2 : DRAIN);
        md.setMana(Math.max(0, left));
        if (left <= 0) {
            WindFx.endDive(p);
            p.displayClientMessage(Component.literal("Your mana ran out - the wind lets you go.").withStyle(ChatFormatting.GREEN), true);
        }
    }

    /** Test hooks. */
    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
    /** Flat (y = 0), keeping the length - FxUtil.flat normalizes. */
    public static Vec3 hz(Vec3 v) { return new Vec3(v.x, 0, v.z); }
}
