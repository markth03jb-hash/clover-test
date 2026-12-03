package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;

/**
 * Starborn (Brand V) meeting your grimoire's own power (ASHFALL Arc IV, batch 3). Checked while the Brand burns:
 * <ul>
 *   <li><b>Resonance</b> - Starborn lit while a mode runs. The wings take that grimoire's own form (StarbornClient kinds
 *       2-7: Anti-Star Union, Moonless Dawn, Star Gale, Storm Star, Lion Sun, Marrow Star), Starborn's +45% becomes +20%
 *       on top of the mode's own boost, and the next Brand-key press is that grimoire's finisher (once a Starborn).</li>
 *   <li><b>Kindred Light</b> - Starborn joined with a star form: Crowned Star (Star Form: 12 halo stars, a lance (5) at
 *       every foe you hit, the form lasts while Starborn burns), Open Heaven (Twin Sky: Heaven's Gale twice, five star
 *       shots a swing), Two Suns (Eclipse Union: a second sun drops a flare (12, 4 blocks) every 4 s; Nyx's crescents
 *       leave star marks). These keep the +45%.</li>
 * </ul>
 */
public final class StarResonance {
    private StarResonance() {}

    public static final int ASTA = 2, YAMI = 3, YUNO = 4, LUCK = 5, LEONA = 6, ZENON = 7, CROWNED = 8, HEAVEN = 9, SUNS = 10;
    public static final String[] NAMES = {"Starborn", "Halo", "Anti-Star Union", "Moonless Dawn", "Star Gale", "Storm Star", "Lion Sun", "Marrow Star",
            "Crowned Star", "Open Heaven", "Two Suns"};
    public static final String[] FINISHERS = {"", "", "Anti-Star Cleave", "Zone Collapse", "Starwind Spiral", "Falling Bolts", "Sunfall Pyre", "Ossuary Stars"};
    public static final double RES_POWER = 0.20, STAR_POWER = 0.45;
    public static final int CROWN = 12, SUN_EVERY = 80, LANCE_GAP = 10;
    public static final float CLEAVE = 30f, COLLAPSE = 20f, SPIRAL = 4f, BOLT = 5f, PYRE = 24f, PYRE_BURN = 3f, OSSUARY = 4f, FLARE = 12f;

    private static final Map<UUID, Integer> LOOK = new HashMap<>();
    private static final Map<UUID, Integer> FORCE = new HashMap<>();   // screenshots only: as if that mode ran
    public static void testForce(ServerPlayer p, int k) { if (k < 0) FORCE.remove(p.getUUID()); else FORCE.put(p.getUUID(), k); }
    private static final Map<UUID, Long> FINISHED = new HashMap<>();   // the burn (its end time) a finisher was spent in
    private static final Map<UUID, Long> SUN_AT = new HashMap<>();
    private static final Map<UUID, Long> LANCED = new HashMap<>();     // foe -> last Crowned Star lance

    /** What the star meets right now (0 = nothing: plain Starborn). Kindred Light first: Twin Sky holds Gale Form too. */
    public static int look(ServerPlayer p) {
        Integer f = FORCE.get(p.getUUID());
        if (f != null) return f;
        if (TwinSky.in(p)) return HEAVEN;
        if (StarForm.in(p)) return CROWNED;
        if (TwinsFx.eclipse(p)) return SUNS;
        if (AstaFx.inDevilUnion(p)) return ASTA;
        if (BoneFx.inUnion(p)) return ZENON;
        List<String> a = ModeHud.active(p);
        if (a.contains("thunder_god_mode")) return LUCK;
        if (HellfireFx.inZone(p) || a.contains("hellfire_incarnate")) return LEONA;
        if (DarkFx.inZone(p)) return YAMI;
        if (GaleForm.in(p) || a.contains("mana_zone")) return YUNO;
        return 0;
    }

    public static boolean resonant(int k) { return k >= ASTA && k <= ZENON; }
    public static boolean starborn(ServerPlayer p) { return Story.brand(p) >= 5 && Brand.burning(p); }
    /** The look Starborn has now (tick-updated), or -1 if it isn't burning. */
    public static int current(ServerPlayer p) { return starborn(p) ? LOOK.getOrDefault(p.getUUID(), 0) : -1; }
    public static boolean is(ServerPlayer p, int k) { return starborn(p) && look(p) == k; }

    /** Starborn was just lit: look again at once. */
    public static void lit(ServerPlayer p) { LOOK.remove(p.getUUID()); tick(p); }
    public static void out(ServerPlayer p) { LOOK.remove(p.getUUID()); }

    /** While Starborn burns (Brand's tick, every 8 ticks): follow the modes and forms as they start and end. */
    public static void tick(ServerPlayer p) {
        if (!starborn(p)) { LOOK.remove(p.getUUID()); return; }
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        int left = Brand.left(p);
        int k = look(p);
        Integer was = LOOK.get(p.getUUID());
        if (was == null || was != k) {
            LOOK.put(p.getUUID(), k);
            StarBrand.form(p, k, left);
            TimedModifiers.apply(p, AttributeRegistry.SPELL_POWER.get(), Brand.POWER, "Ember Surge", resonant(k) ? RES_POWER : STAR_POWER,
                    AttributeModifier.Operation.MULTIPLY_BASE, left);
            if (k != 0 && was != null || k != 0 && was == null) {
                String sub = resonant(k) ? (spent(p) ? "Resonance" : "Resonance - Brand key: " + FINISHERS[k]) : "Kindred Light";
                p.displayClientMessage(Component.literal(NAMES[k].toUpperCase() + "  ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal(sub).withStyle(ChatFormatting.YELLOW)), true);
                Stars.burst(sl, p.position().add(0, 1.4, 0), 1.6f);
                sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.3f, 0.8f);
            }
            if (k == CROWNED) StarForm.grow(p, CROWN);
        }
        if (k == CROWNED) StarForm.hold(p, now + left);
        if (k == SUNS && now >= SUN_AT.getOrDefault(p.getUUID(), 0L)) { SUN_AT.put(p.getUUID(), now + SUN_EVERY); sunFlare(p); }
    }

    public static boolean spent(ServerPlayer p) { return FINISHED.getOrDefault(p.getUUID(), -1L) == Brand.st(p)[0]; }

    /** The Brand key while Starborn resonates: the grimoire's finisher, once a Starborn. False if there's none to fire. */
    public static boolean finisher(ServerPlayer p) {
        int k = look(p);
        if (!resonant(k) || spent(p)) return false;
        FINISHED.put(p.getUUID(), Brand.st(p)[0]);
        p.displayClientMessage(Component.literal(FINISHERS[k]).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        switch (k) {
            case ASTA -> cleave(p);
            case YAMI -> collapse(p);
            case YUNO -> spiral(p);
            case LUCK -> bolts(p);
            case LEONA -> pyre(p);
            default -> ossuary(p);
        }
        testFinishers++;
        return true;
    }
    public static int testFinishers;

    public static List<LivingEntity> near(ServerPlayer p, double r) {
        List<LivingEntity> l = enemies(p.serverLevel(), p, p.getBoundingBox().inflate(r, 6, r));
        l.removeIf(t -> t.distanceTo(p) > r);
        l.sort(Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        return l;
    }

    /** Asta: a black blade with a gold rift down a 10-block line (30), and what it cuts loses its blessings. */
    public static void cleave(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Vec3 d = flat(p.getLookAngle()), from = p.position().add(0, 1, 0), to = clip(sl, p, from, from.add(d.scale(10)));
        FxSend.slash(sl, Fx.DARK, from.add(d.scale(1.5)), d, new Vec3(0, 1, 0), 2.6f, 3.2f, 10, 1.6f, 0.5f);
        AstaFx.later(3, () -> {
            FxSend.beam(sl, Fx.DARK, from, to, 0.5f, 16);
            FxSend.beam(sl, Fx.GOLD, from, to, 0.15f, 18);
            FxSend.cracks(sl, Fx.GOLD, to, d, new Vec3(0, 1, 0), 2.4f, 30, true, p.getId());
            FxSend.impactFrame(sl, to, 2, true, 20);
            sl.playSound(null, BlockPos.containing(to), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 0.8f, 1.4f);
            if (!alive(p)) return;
            for (LivingEntity t : enemies(sl, p, p.getBoundingBox().expandTowards(d.scale(10)).inflate(1.5)))
                if (distToLine(mid(t), from, to) <= 1.6) {
                    StarBrand.hit(p, t, CLEAVE);
                    new ArrayList<>(t.getActiveEffects()).stream().filter(e -> e.getEffect().isBeneficial()).forEach(e -> t.removeEffect(e.getEffect()));
                }
        });
    }

    /** Yami: the zone folds shut - every foe inside it is cut (20). */
    public static void collapse(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        FxSend.ring(sl, Fx.YAMI, p.position().add(0, 0.2, 0), 14f, 0.5f, 0.6f, 14);
        sl.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 1.5f);
        List<LivingEntity> in = near(p, 14);
        for (int i = 0; i < in.size(); i++) {
            LivingEntity t = in.get(i);
            AstaFx.later(8 + i * 2, () -> {
                if (!alive(p) || !t.isAlive()) return;
                Vec3 c = mid(t), dd = rightOf(t.position().subtract(p.position()).normalize());
                FxSend.slash(sl, Fx.YAMI, c, dd, new Vec3(0, 1, 0), 1.4f, 1.8f, 8, 1.2f, 0.4f);
                FxSend.trail(sl, Fx.SILVER, c.subtract(dd.scale(1.6)), c.add(dd.scale(1.6)), 0.06f, 8);
                StarBrand.hit(p, t, COLLAPSE);
            });
        }
    }

    /** Yuno: a spiral of star-wind round you - six cuts (4 each) to foes within 6, the first lifts them. */
    public static void spiral(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        for (int i = 0; i < 6; i++) {
            final int ii = i;
            AstaFx.later(i * 4, () -> {
                if (!alive(p)) return;
                Vec3 c = p.position().add(0, 0.6 + ii * 0.4, 0);
                FxSend.ring(sl, Fx.WIND, c, 1.5f + ii * 0.8f, 2.2f + ii * 0.8f, 0.3f, 10);
                Stars.burst(sl, c.add(Math.cos(ii) * 3, 0, Math.sin(ii) * 3), 0.5f);
                for (LivingEntity t : near(p, 6)) {
                    t.invulnerableTime = 0;
                    StarBrand.hit(p, t, SPIRAL);
                    if (ii == 0) { t.setDeltaMovement(t.getDeltaMovement().add(0, 0.7, 0)); t.hurtMarked = true; }
                }
            });
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.9f, 1.6f);
    }

    /** Luck: eight bolts fall on up to five foes within 16 (5 each). */
    public static void bolts(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        List<LivingEntity> foes = near(p, 16);
        if (foes.size() > 5) foes = new ArrayList<>(foes.subList(0, 5));
        final List<LivingEntity> fs = foes;
        for (int i = 0; i < 8; i++) {
            final int ii = i;
            AstaFx.later(i * 3, () -> {
                if (!alive(p)) return;
                LivingEntity t = fs.isEmpty() ? null : fs.get(ii % fs.size());
                Vec3 at = t != null && t.isAlive() ? t.position() : p.position().add(p.getLookAngle().scale(4 + ii));
                LightningFx.bolt(sl, at.add(0, 14, 0), at, 0.18f, 8, 3);
                Stars.burst(sl, at.add(0, 0.5, 0), 0.6f);
                sl.playSound(null, BlockPos.containing(at), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6f, 1.4f);
                if (t != null && t.isAlive()) { t.invulnerableTime = 0; StarBrand.hit(p, t, BOLT); }
            });
        }
    }

    /** Mereoleona: a small sun drops on you - 24 to foes within 6, and they burn 3 a second for 4 s. */
    public static void pyre(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Vec3 c = p.position();
        FxSend.beam(sl, Fx.FUEGO, c.add(0, 16, 0), c, 1.4f, 14);
        AstaFx.later(6, () -> {
            if (!alive(p)) return;
            FxSend.ring(sl, Fx.FIRE, c.add(0, 0.1, 0), 0.4f, 6f, 0.8f, 16);
            FxSend.ring(sl, Fx.LION, c.add(0, 0.5, 0), 0.3f, 5f, 0.4f, 14);
            FxSend.impactFrame(sl, c.add(0, 1, 0), 3, FxSend.FRAME_LIGHT, 24);
            FxSend.shake(sl, c, 0.7f, 10, 24);
            sl.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2f, 0.8f);
            List<LivingEntity> hit = new ArrayList<>(near(p, 6));
            for (LivingEntity t : hit) StarBrand.hit(p, t, PYRE);
            for (int s = 1; s <= 4; s++) AstaFx.later(20 * s, () -> {
                if (!alive(p)) return;
                for (LivingEntity t : hit) if (t.isAlive()) {
                    t.invulnerableTime = 0;
                    StarBrand.hit(p, t, PYRE_BURN);
                    Kit.orb(sl, Fx.FIRE, mid(t), new Vec3(0, 0.08, 0), 0.4f, 10);
                }
            });
        });
    }

    /** Zenon: ten bone spikes rain on foes within 10 (4 each), each tipped with a star. */
    public static void ossuary(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        List<LivingEntity> foes = near(p, 10);
        for (int i = 0; i < 10; i++) {
            final int ii = i;
            AstaFx.later(i * 2, () -> {
                if (!alive(p)) return;
                LivingEntity t = foes.isEmpty() ? null : foes.get(ii % foes.size());
                double a = ii * 0.63;
                Vec3 at = t != null && t.isAlive() ? t.position() : p.position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5);
                BoneFx.spikeUp(sl, at, new Vec3(0, 1, 0), 2.2f, 0.28f, 30, 3);
                Stars.show(sl, at.add(0, 2.4, 0), 20, false);
                if (t != null && t.isAlive()) { t.invulnerableTime = 0; StarBrand.hit(p, t, OSSUARY); }
            });
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1f, 0.6f);
    }

    /** Two Suns: the second sun drops a flare on the foe nearest you (12 within 4 of it). */
    public static void sunFlare(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        List<LivingEntity> foes = near(p, 16);
        if (foes.isEmpty()) return;
        Vec3 at = foes.get(0).position();
        Vec3 sun = p.position().add(1.6, 2.6, 0);
        FxSend.beam(sl, Fx.FUEGO, sun, at.add(0, 0.5, 0), 0.4f, 10);
        FxSend.ring(sl, Fx.GOLD, at.add(0, 0.1, 0), 0.3f, 4f, 0.5f, 12);
        Stars.burst(sl, at.add(0, 0.8, 0), 1.2f);
        sl.playSound(null, BlockPos.containing(at), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1f, 1.3f);
        for (LivingEntity t : enemies(sl, p, new net.minecraft.world.phys.AABB(at, at).inflate(4, 3, 4)))
            if (t.position().distanceTo(at) <= 4.3) { t.invulnerableTime = 0; StarBrand.hit(p, t, FLARE); }
        testFlares++;
    }
    public static int testFlares;

    /** Crowned Star: every foe you hit takes a lance (5) from a halo star (one per foe every half second). */
    public static void onHit(ServerPlayer p, LivingEntity t, net.minecraft.world.damagesource.DamageSource src) {
        if (!is(p, CROWNED)) return;
        if (src.getDirectEntity() == p && src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)) return;   // the lance itself
        long now = p.serverLevel().getGameTime();
        if (now - LANCED.getOrDefault(t.getUUID(), -100L) < LANCE_GAP) return;
        LANCED.put(t.getUUID(), now);
        SkyBlades.haloLance(p, t);
        testLances++;
    }
    public static int testLances;

    /** Two Suns: what Nyx's crescents strike wears a star mark. */
    public static void nyxHit(ServerPlayer p, LivingEntity t) { if (is(p, SUNS)) StarBrand.mark(p, t); }

    public static double distToLine(Vec3 q, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double k = Math.max(0, Math.min(1, q.subtract(a).dot(ab) / Math.max(1e-6, ab.lengthSqr())));
        return q.distanceTo(a.add(ab.scale(k)));
    }

    /** Tests: fire kind k's finisher straight away (as if that mode ran). */
    public static void testFinisher(ServerPlayer p, int k) {
        switch (k) { case ASTA -> cleave(p); case YAMI -> collapse(p); case YUNO -> spiral(p); case LUCK -> bolts(p); case LEONA -> pyre(p); default -> ossuary(p); }
    }
    public static void testReset(ServerPlayer p) { FORCE.remove(p.getUUID()); LOOK.remove(p.getUUID()); FINISHED.remove(p.getUUID()); SUN_AT.remove(p.getUUID()); }
}
