package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import java.util.HashMap;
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
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The star in the Brand (ASHFALL Arc IV). With Brand III burning:
 * <ul>
 *   <li><b>Star Spark</b>: a spell hit sets a star mark over what it hit (one on each foe at a time). 2 s later it bursts
 *       for 3 (4 once Starborn wakes).</li>
 *   <li><b>Flare Step</b> (from Arc IV ch3): sneak and press X - you blink 8 blocks where you look, leaving a streak of
 *       white fire. 6 s between.</li>
 * </ul>
 * Both work with every grimoire: nothing here touches a spell list.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StarBrand {
    private StarBrand() {}

    public static final int MARK_DELAY = 40, STEP_CD = 120;
    public static final float MARK_DMG = 3f, MARK_DMG_V = 4f;
    public static final double STEP = 8;

    private static final Map<UUID, Long> MARKED = new HashMap<>();   // foe -> when its mark bursts
    private static final Map<UUID, Long> STEPPED = new HashMap<>();

    /** Flare Step is the party's from chapter 3 of Arc IV (or any later arc). */
    public static boolean hasStep(ServerPlayer p) {
        Story.Party pt = Story.partyOf(p);
        return Story.brand(p) >= 4 || pt != null && pt.flag("flareStep");
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !(e.getSource() instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource)) return;
        if (Story.brand(p) < 3 || !Brand.burning(p)) return;
        mark(p, e.getEntity());
    }

    /** Crowned Star (Kindred Light): every foe you hit takes a halo lance. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAnyHit(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || Story.brand(p) < 5) return;
        StarResonance.onHit(p, e.getEntity(), e.getSource());
    }

    /** A star mark on t (if it hasn't one already); it bursts in 2 s. */
    public static boolean mark(ServerPlayer p, LivingEntity t) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        Long until = MARKED.get(t.getUUID());
        if (until != null && until > now) return false;
        MARKED.put(t.getUUID(), now + MARK_DELAY);
        Stars.show(sl, t.position().add(0, t.getBbHeight() + 0.5, 0), MARK_DELAY, false);
        final float dmg = Story.brand(p) >= 5 ? MARK_DMG_V : MARK_DMG;
        AstaFx.later(MARK_DELAY, () -> {
            MARKED.remove(t.getUUID());
            if (!t.isAlive() || !alive(p)) return;
            Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
            Stars.burst(sl, c, 0.8f);
            FxSend.ring(sl, Fx.FIRE, c, 0.2f, 1.2f, 0.05f, 8);
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().indirectMagic(p, p), dmg);
            if (sealed(p)) TimedModifiers.apply(t, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, SEAL, "Star Seal", -0.3,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL, SEAL_TICKS);   // Star Seal: it strikes softer
        });
        return true;
    }

    // ================================================================== Brand IV and V (Arc IV ch4 / ch6)
    public static final int HALO_EVERY = 160, SEAL_TICKS = 60;
    public static final float HALO_TAKES = 6f;
    public static final UUID SEAL = UUID.fromString("5ba1d000-0000-4000-8000-000000000001"), NOVA_SLOW = UUID.fromString("5ba1d000-0000-4000-8000-000000000002");
    private static final Map<UUID, Long> HALO = new HashMap<>();

    public static boolean shared(ServerPlayer p) { Story.Party pt = Story.partyOf(p); return Story.brand(p) >= 5 || Story.brand(p) >= 4 && (pt == null || !pt.flag("seal")); }
    public static boolean sealed(ServerPlayer p) { Story.Party pt = Story.partyOf(p); return Story.brand(p) >= 4 && pt != null && pt.flag("seal") && Brand.burning(p); }

    /** The Brand's spell power (Resonance takes Starborn's bonus away in batch 3; here it is what it was). */
    public static double power(ServerPlayer p, double base) { return base; }

    /** The Brand was lit: Starborn's form (Brand V), or Brand IV's halo, shown on the client (StarbornClient). */
    public static void lit(ServerPlayer p, int stage, int lasts) {
        if (stage >= 5) { form(p, 0, lasts); HALO.remove(p.getUUID()); }
        else if (stage == 4 && shared(p)) { form(p, 1, lasts); HALO.remove(p.getUUID()); }
    }

    public static void form(ServerPlayer p, int kind, int life) {
        var k = new com.ironspellgrimoire.network.FxPacket();
        k.shape = 113; k.h = kind; k.id = p.getId(); k.life = life; k.c = p.position();
        FxSend.sendNear(p.serverLevel(), p.position(), k);
    }

    /** Halo: while the Brand burns, one blow every 8 s is taken by the halo (up to 6 of it). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurtHalo(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Brand.burning(p) || !shared(p)) return;
        long now = p.serverLevel().getGameTime();
        if (now < HALO.getOrDefault(p.getUUID(), 0L)) return;
        HALO.put(p.getUUID(), now + HALO_EVERY);
        float took = Math.min(HALO_TAKES, e.getAmount());
        e.setAmount(e.getAmount() - took);
        Vec3 c = p.position().add(0, p.getBbHeight() + 0.35, 0);
        FxSend.ring(p.serverLevel(), Fx.GOLD, c, 0.2f, 1.4f, 0.06f, 10);
        Stars.burst(p.serverLevel(), c, 0.6f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.6f);
    }

    // ================================================================== Starborn's star moves (the Brand key while it burns)
    public static final String[] MOVES = {"Falling Light", "Constellation", "Supernova"};
    public static final int[] MOVE_CD = {300, 400, 900};
    private static final Map<UUID, long[]> MOVE_READY = new HashMap<>();
    private static final Map<UUID, Integer> NEXT = new HashMap<>();

    /** The next move in turn that's ready (skipping those still cooling). */
    public static void nextMove(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        long[] ready = MOVE_READY.computeIfAbsent(p.getUUID(), k -> new long[3]);
        int start = NEXT.getOrDefault(p.getUUID(), 0);
        for (int k = 0; k < 3; k++) {
            int m = (start + k) % 3;
            if (now < ready[m]) continue;
            ready[m] = now + MOVE_CD[m];
            NEXT.put(p.getUUID(), (m + 1) % 3);
            p.displayClientMessage(Component.literal(MOVES[m]).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
            switch (m) {
                case 0 -> fallingLight(p);
                case 1 -> constellation(p);
                default -> supernova(p);
            }
            testMoves++;
            return;
        }
        StringBuilder sb = new StringBuilder("The star is gathering - ");
        for (int m = 0; m < 3; m++) sb.append(MOVES[m]).append(' ').append((ready[m] - now + 19) / 20).append(m < 2 ? " s, " : " s");
        p.displayClientMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GRAY), true);
    }
    public static int testMoves;

    public static final double FALL_REACH = 20, CRATER = 5, NOVA_R = 8, CONST_R = 16;
    public static final float FALL_DMG = 12f, FIRE_DMG = 2f, LINE_DMG = 6f, NOVA_DMG = 25f;

    /** Falling Light: up, then down like a star where you look (20 blocks) - a crater of white fire, 12, then 2 a second for 3 s. */
    public static void fallingLight(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 aim = clip(sl, p, eye, eye.add(p.getLookAngle().scale(FALL_REACH)));
        Vec3 g = FxLib.ground(sl, aim.x, aim.y + 1, aim.z, 24);
        final Vec3 land = g != null ? g : aim;
        Vec3 from = p.position();
        Vec3 high = from.add(0, 4, 0).lerp(land.add(0, 8, 0), 0.5);
        p.setDeltaMovement(0, 0.9, 0); p.hurtMarked = true;
        FxSend.ring(sl, Fx.SILVER, from.add(0, 0.1, 0), 0.3f, 2f, 0.06f, 8);
        AstaFx.later(6, () -> {
            if (!alive(p)) return;
            FxSend.trail(sl, Fx.SILVER, high, land.add(0, 0.5, 0), 0.5f, 10);
            FxSend.beam(sl, Fx.GOLD, high, land, 0.25f, 8);
            p.teleportTo(sl, land.x, land.y, land.z, p.getYRot(), p.getXRot());
            p.resetFallDistance();
            p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true;
            FxLib.shockRing(sl, Fx.SILVER, land.add(0, 0.05, 0), 2.4f);
            FxSend.impactFrame(sl, land.add(0, 1, 0), 2, FxSend.FRAME_LIGHT, 18);
            FxSend.shake(sl, land, 0.6f, 8, 24);
            sl.playSound(null, BlockPos.containing(land), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1f, 1.5f);
            for (LivingEntity t : enemies(sl, p, new AABB(land, land).inflate(CRATER, 3, CRATER)))
                if (t.position().distanceTo(land) <= CRATER + 0.5) hit(p, t, FALL_DMG);
            for (int s = 0; s < 3; s++) {   // the crater burns white
                final int ss = s;
                AstaFx.later(20 * (s + 1), () -> {
                    for (int k = 0; k < 10; k++) {
                        double a = k * Math.PI / 5 + ss;
                        FxSend.spike(sl, Fx.SILVER, land.add(Math.cos(a) * CRATER * 0.8, 0, Math.sin(a) * CRATER * 0.8), new Vec3(0, 1, 0), 1.2f, 0.18f, 14, 2, com.ironspellgrimoire.network.FxPacket.GROUND);
                    }
                    FxSend.ring(sl, Fx.GOLD, land.add(0, 0.1, 0), (float) CRATER - 0.3f, (float) CRATER, 0.3f, 18);
                    if (!alive(p)) return;
                    for (LivingEntity t : enemies(sl, p, new AABB(land, land).inflate(CRATER, 3, CRATER)))
                        if (t.position().distanceTo(land) <= CRATER + 0.5) { t.invulnerableTime = 0; hit(p, t, FIRE_DMG); }
                });
            }
        });
    }

    /** Star-move damage: plain light (magic, so armour doesn't eat it, and not a melee blow or a spell hit). */
    public static void hit(ServerPlayer p, LivingEntity t, float dmg) {
        if (t instanceof net.minecraft.world.entity.player.Player op && !com.ironspellgrimoire.AddonConfig.mayHurt(p, op)) return;
        t.hurt(p.damageSources().indirectMagic(p, p), dmg * com.ironspellgrimoire.AddonConfig.spellDamage());
        HitFx.land(p, t, dmg);
    }

    /** Constellation: up to 5 foes within 16 are marked and joined in a ring of lines - 6 for every line a foe is on. */
    public static void constellation(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        java.util.List<LivingEntity> foes = enemies(sl, p, p.getBoundingBox().inflate(CONST_R, 6, CONST_R));
        foes.removeIf(t -> t.distanceTo(p) > CONST_R);
        foes.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        if (foes.size() > 5) foes = foes.subList(0, 5);
        final java.util.List<LivingEntity> marked = new java.util.ArrayList<>(foes);
        if (marked.isEmpty()) { p.displayClientMessage(Component.literal("No foes for a constellation.").withStyle(ChatFormatting.GRAY), true); return; }
        // sorted round their middle so the ring of lines doesn't cross itself
        Vec3 mid = Vec3.ZERO;
        for (LivingEntity t : marked) mid = mid.add(t.position());
        final Vec3 m0 = mid.scale(1.0 / marked.size());
        marked.sort(java.util.Comparator.comparingDouble(t -> Math.atan2(t.getZ() - m0.z, t.getX() - m0.x)));
        for (LivingEntity t : marked) Stars.show(sl, t.position().add(0, t.getBbHeight() + 0.5, 0), 24, true);
        int n = marked.size();
        int lines = n == 1 ? 0 : n == 2 ? 1 : n;
        for (int i = 0; i < lines; i++) {
            LivingEntity a = marked.get(i), b = marked.get((i + 1) % n);
            Stars.line(sl, a.position().add(0, a.getBbHeight() + 0.5, 0), b.position().add(0, b.getBbHeight() + 0.5, 0), 0.08f, 24);
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 1.4f);
        AstaFx.later(20, () -> {
            if (!alive(p)) return;
            for (int i = 0; i < n; i++) {
                LivingEntity t = marked.get(i);
                if (!t.isAlive()) continue;
                int on = n == 1 ? 1 : n == 2 ? 1 : 2;   // how many lines it's on (a lone foe takes one cut)
                Stars.burst(sl, t.position().add(0, t.getBbHeight() * 0.6, 0), 0.7f);
                t.invulnerableTime = 0;
                hit(p, t, LINE_DMG * on);
            }
            for (int i = 0; i < lines; i++) {
                LivingEntity a = marked.get(i), b = marked.get((i + 1) % n);
                Stars.lance(sl, a.position().add(0, 1, 0), b.position().add(0, 1, 0));
            }
        });
    }

    /** Supernova: 1.5 s of gathering light, then a burst 8 blocks round (25) - and you're 40% slower for 3 s after. */
    public static void supernova(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        int T = 30;
        for (int t = 0; t < T; t += 3) {
            final float k = t / (float) T;
            AstaFx.later(t, () -> {
                if (!alive(p)) return;
                FxSend.ring(sl, Fx.GOLD, p.position().add(0, 1, 0), (float) NOVA_R * (1 - k) + 0.5f, (float) NOVA_R * (1 - k) + 0.7f, 0.06f, 3);
                Kit.orb(sl, Fx.SILVER, p.position().add(0, 1.2, 0), Vec3.ZERO, 0.3f + 0.9f * k, 3);
            });
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 0.6f);
        AstaFx.later(T, () -> {
            if (!alive(p)) return;
            Vec3 c = p.position().add(0, 1, 0);
            Stars.burst(sl, c, 4f);
            FxSend.ring(sl, Fx.GOLD, c, 0.4f, (float) NOVA_R, 0.3f, 14);
            FxSend.ring(sl, Fx.SILVER, c.add(0, -0.9, 0), 0.4f, (float) NOVA_R + 1, 0.1f, 16);
            FxSend.impactFrame(sl, c, 4, FxSend.FRAME_LIGHT, 30);
            FxSend.shake(sl, c, 0.8f, 12, 30);
            sl.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.4f, 1.3f);
            for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(NOVA_R, 4, NOVA_R)))
                if (t.distanceTo(p) <= NOVA_R + 0.5) hit(p, t, NOVA_DMG);
            TimedModifiers.apply(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, NOVA_SLOW, "Supernova", -0.4,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL, 60);
        });
    }

    public static void flareStep(ServerPlayer p) {
        if (!hasStep(p)) { p.displayClientMessage(Component.literal("The star in your arm stirs - but won't carry you yet.").withStyle(ChatFormatting.GRAY), true); return; }
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        long ready = STEPPED.getOrDefault(p.getUUID(), 0L);
        if (now < ready) { p.displayClientMessage(Component.literal("Flare Step: " + (ready - now + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true); return; }
        Vec3 eye = p.getEyePosition();
        Vec3 hit = clip(sl, p, eye, eye.add(p.getLookAngle().scale(STEP)));
        Vec3 to = hit.subtract(p.getLookAngle().scale(0.6)).add(0, -p.getEyeHeight(), 0);
        Vec3 safe = SpaceFx.safe(sl, to, p);
        if (safe == null) safe = to;
        STEPPED.put(p.getUUID(), now + STEP_CD);
        Vec3 from = p.position();
        FxSend.trail(sl, Fx.FIRE, from.add(0, 1, 0), safe.add(0, 1, 0), 0.25f, 8);
        Stars.step(sl, from, safe);
        p.teleportTo(sl, safe.x, safe.y, safe.z, p.getYRot(), p.getXRot());
        p.resetFallDistance();
        Stars.burst(sl, safe.add(0, 1, 0), 0.8f);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    /** Test hooks. */
    public static void testReset(ServerPlayer p) { STEPPED.remove(p.getUUID()); HALO.remove(p.getUUID()); MOVE_READY.remove(p.getUUID()); NEXT.remove(p.getUUID()); StarResonance.testReset(p); }
    public static boolean testMarked(LivingEntity t) { return MARKED.containsKey(t.getUUID()); }
}
