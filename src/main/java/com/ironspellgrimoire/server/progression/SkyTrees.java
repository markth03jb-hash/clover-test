package com.ironspellgrimoire.server.progression;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Wind and Meridian Grimoires' trees at work (the nodes are in server/BookTree: WIND and MERIDIAN).
 * <ul>
 *   <li>The Gale Road (Wind): grows with the harm its pages carry. Tailwind (speed on every blow); the Blades, Spirits
 *       and Air branches; the G wheel - ways to move and keep clear, none of which strikes: Gust Step (always),
 *       Updraft, Crosswind, Sylph Ward.</li>
 *   <li>The Sun's Arc (Meridian): grows with the harm the sun deals. Gather Light (the sun meter climbs on every blow);
 *       the Day, Night and Horizon branches; the G wheel: Turn the Page (always: the other pages for 30 s, whatever the
 *       sun says), Solar Step, Morning Light, Sun Gift.</li>
 * </ul>
 * The pages' own numbers are untouched - only the learned nodes add to them. Their blows come through AstaFx.damage:
 * {@link #mult} and {@link #afterHit}; the wheels' particles are client/EdgeParticles (FxPacket shape 106, kinds 21-24).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class SkyTrees {
    private SkyTrees() {}

    public static final Set<String> WIND_PAGES = Set.of("wind_blade_shower", "sylphs_breath", "gale_white_bow", "tornado_fang", "hushed_dance", "spirit_of_zephyr",
            "spirit_of_boreas", "spirit_of_euros", "spirit_dive", "spirit_storm",
            "star_seed", "fixed_star", "star_lance", "linked_sky", "star_step", "collapse_point", "stellar_crown");   // (the Stellar Half's pages are this book's too)
    public static final Set<String> DAY = Set.of("hearth_star", "call_dayreaver", "noonwave", "haughty_flare"), NIGHT = Set.of("lamplight", "warm_hands", "last_coal");

    public static final UUID TAIL = UUID.fromString("5c7e0000-0000-4000-8000-000000000001"), CUT = UUID.fromString("5c7e0000-0000-4000-8000-000000000002"),
            GRACE = UUID.fromString("5c7e0000-0000-4000-8000-000000000003"), STEP = UUID.fromString("5c7e0000-0000-4000-8000-000000000004"),
            BOREAS = UUID.fromString("5c7e0000-0000-4000-8000-000000000005"), HUSH = UUID.fromString("5c7e0000-0000-4000-8000-000000000006"),
            FLOAT = UUID.fromString("5c7e0000-0000-4000-8000-000000000007"), BODY = UUID.fromString("5c7e0000-0000-4000-8000-000000000008"),
            RUSH = UUID.fromString("5c7e0000-0000-4000-8000-000000000009"), MORNING = UUID.fromString("5c7e0000-0000-4000-8000-00000000000a");

    public static final class S {
        public long tailUntil, pushReady, shelterUntil, afterglowUntil, mendUntil;
        public int tail;
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), u -> new S()); }
    private static boolean inner;

    public static int r(ServerPlayer p, String id) { return BookTree.rank(p, id); }

    // ------------------------------------------------------------------ the Stellar branch (StarPages asks)
    /** More stars out at once. */
    public static int extraStars(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND ? r(p, "t1") + r(p, "t4") : 0; }   // Northern Light, Heavy Sky
    /** Longer-lived stars (ticks): Long Night. */
    public static int extraHalo(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "f3") > 0 ? 1 : 0; }          // Seventh Star
    public static int extraCrownTime(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "f4") > 0 ? 200 : 0; }   // Long Crown: +10 s
    public static boolean longTwister(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "f1") > 0; }
    public static boolean steadyGale(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "f2") > 0; }
    public static boolean twinKey(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "K7") > 0; }
    public static int extraStarLife(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "t2") > 0 ? 100 : 0; }
    /** Collapse Point: more for each star (Deep Collapse). */
    public static float collapseBonus(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "t5") > 0 ? 2f : 0f; }
    /** Swift Step: Star Step's cooldown 2.5 s and its mana 8. */
    public static boolean swiftStep(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "t3") > 0; }
    /** Pole Star: a Fixed Star counts as three stars for Star Lance and Collapse Point. */
    public static boolean poleStar(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "K5") > 0; }
    /** Meteor Shower: a lance splits in two on its first hit, each at 40%. */
    public static boolean meteorShower(ServerPlayer p) { return BookTree.kind(p) == BookTree.WIND && r(p, "K6") > 0; }

    // ================================================================== the pages' blows
    public static float mult(ServerPlayer p, LivingEntity t, String id) {
        int k = BookTree.kind(p);
        if (k == BookTree.WIND && WIND_PAGES.contains(id)) {
            float m = 1f + 0.05f * r(p, "g1");
            if (r(p, "g3") > 0 && id.equals("tornado_fang")) m *= 1.25f;
            if (r(p, "g5") > 0 && id.equals("spirit_of_euros")) m *= 1.3f;
            if (r(p, "s2") > 0 && id.equals("spirit_of_zephyr")) m *= 1.25f;
            if (r(p, "s3") > 0 && WindFx.diving(p)) m *= 1.15f;
            if (r(p, "K1") > 0) m *= 1.15f;
            if (r(p, "K3") > 0 && id.equals("spirit_storm")) m *= 1.3f;
            return m;
        }
        if (k == BookTree.MERIDIAN && (DAY.contains(id) || NIGHT.contains(id) || id.equals("zenith_unbound"))) {
            boolean day = DAY.contains(id), night = NIGHT.contains(id);
            float m = 1f;
            if (day) m += 0.05f * r(p, "d1");
            if (night) m += 0.05f * r(p, "n1");
            if (r(p, "d4") > 0 && MeridianFx.meter(p) >= 0.9f) m *= 1.15f;
            if (r(p, "n2") > 0 && id.equals("lamplight")) m *= 1.25f;
            if (r(p, "h3") > 0 && id.equals("zenith_unbound")) m *= 1.25f;
            if (r(p, "h4") > 0 && st(p).afterglowUntil > p.level().getGameTime()) m *= 1.1f;
            if (r(p, "K1") > 0) m *= day ? 1.2f : night ? 0.9f : 1f;
            if (r(p, "K2") > 0) m *= night ? 1.2f : day ? 0.9f : 1f;
            if (r(p, "K4") > 0 && night) m *= 1.15f;
            return m;
        }
        return 1f;
    }

    public static void afterHit(ServerPlayer p, LivingEntity t, String id, float dmg) {
        if (inner) return;
        int k = BookTree.kind(p);
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        if (k == BookTree.WIND && WIND_PAGES.contains(id)) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            S s = st(p);   // Tailwind
            s.tail = s.tailUntil > now ? Math.min(3, s.tail + 1) : 1;
            s.tailUntil = now + 60;
            TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, TAIL, "Tailwind", 0.05 * s.tail, AttributeModifier.Operation.MULTIPLY_TOTAL, 60);
            if (r(p, "g2") > 0 && id.equals("wind_blade_shower")) again(p, t, dmg * 0.3f, id, 6, true);   // Second Shower: it cuts, it doesn't push
            if (r(p, "g4") > 0) TimedModifiers.apply(t, Attributes.ARMOR, CUT, "Cutting Wind", -2, AttributeModifier.Operation.ADDITION, 80);
            if (r(p, "s4") > 0 && id.equals("spirit_of_boreas")) TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, BOREAS, "Boreas' Return", -0.3, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
            if (r(p, "s5") > 0 && id.equals("spirit_storm")) p.heal(1f);
            if (r(p, "a5") > 0) mana(p, 2);
            return;
        }
        if (k == BookTree.MERIDIAN && (DAY.contains(id) || NIGHT.contains(id) || id.equals("zenith_unbound"))) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            MeridianFx.gather(p, 0.02f);   // Gather Light
            if (r(p, "d2") > 0 && id.equals("hearth_star")) again(p, t, dmg * 0.4f, id, 10);
            if (r(p, "d5") > 0 && id.equals("haughty_flare")) {
                LivingEntity o = null;
                for (LivingEntity c : enemies(sl, p, t.getBoundingBox().inflate(6))) if (c != t) { o = c; break; }
                if (o != null) { FxSend.beam(sl, Fx.GOLD, mid(t), mid(o), 0.12f, 6); again(p, o, 3f, id, 3); }
            }
            if (r(p, "n5") > 0 && id.equals("last_coal")) mana(p, 10);
            if (r(p, "h5") > 0) { Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1); if (d.lengthSqr() > 1e-4) Kit.push(t, d.normalize(), 0.4, 0.1); }
        }
    }

    private static void again(ServerPlayer p, LivingEntity t, float dmg, String id, int delay) { again(p, t, dmg, id, delay, false); }

    /** Targets that take no knockback until the given game time (Second Shower's second cut, however late it lands). */
    public static final Map<UUID, Long> STILL = new HashMap<>();

    private static void again(ServerPlayer p, LivingEntity t, float dmg, String id, int delay, boolean noPush) {
        AstaFx.later(delay, () -> {
            if (!t.isAlive() || !p.isAlive()) return;
            if (noPush) STILL.put(t.getUUID(), t.level().getGameTime() + 12);
            t.invulnerableTime = 0;
            inner = true;
            try { AstaFx.damage(p, t, dmg, id); } finally { inner = false; }
        });
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onKnockback(net.minecraftforge.event.entity.living.LivingKnockBackEvent e) {
        if (STILL.isEmpty()) return;
        Long until = STILL.get(e.getEntity().getUUID());
        if (until == null) return;
        if (e.getEntity().level().getGameTime() > until) { STILL.remove(e.getEntity().getUUID()); return; }
        STILL.remove(e.getEntity().getUUID());   // the second cut's own push: cancelled once
        e.setCanceled(true);
    }

    private static void mana(ServerPlayer p, float amount) {
        var md = MagicData.getPlayerMagicData(p);
        md.setMana(Math.min((float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get()), md.getMana() + amount));
    }

    /** Endless Noon: ticks more of Zenith Unbound. */
    public static int zenithBonus(ServerPlayer p) { return BookTree.kind(p) == BookTree.MERIDIAN && r(p, "K3") > 0 ? 200 : 0; }

    /** The Meridian book has just turned its pages (dawn, dusk, Zenith, Turn the Page): Dawn Rush. */
    public static void pagesTurned(ServerPlayer p) {
        if (BookTree.kind(p) == BookTree.MERIDIAN && r(p, "h2") > 0)
            TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, RUSH, "Dawn Rush", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 200);
    }

    // ================================================================== casting, blows on you, kills
    @SubscribeEvent
    public static void onCast(io.redspace.ironsspellbooks.api.events.SpellOnCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSpellId() == null) return;
        String id = e.getSpellId().substring(e.getSpellId().indexOf(':') + 1);
        int k = BookTree.kind(p);
        if (k == BookTree.WIND && r(p, "a3") > 0 && id.equals("hushed_dance"))
            TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, HUSH, "Hushed Return", 0.3, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
        if (k == BookTree.MERIDIAN && r(p, "n3") > 0 && id.equals("warm_hands")) AstaFx.later(4, () -> { if (p.isAlive()) p.heal(3f); });
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        // the Dayreaver's own blows (Reaver's Arc)
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p && BookTree.kind(p) == BookTree.MERIDIAN && r(p, "d3") > 0
                && BookTree.melee(e.getSource()) && p.getMainHandItem().is(AddonItemRegistry.DAYREAVER.get())) {
            e.setAmount(e.getAmount() * 1.1f);
            e.getEntity().setSecondsOnFire(3);
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int k = BookTree.kind(p);
        if (k != BookTree.WIND && k != BookTree.MERIDIAN) return;
        S s = st(p);
        long now = p.level().getGameTime();
        float a = e.getAmount();
        LivingEntity by = e.getSource().getEntity() instanceof LivingEntity l ? l : null;
        boolean melee = by != null && BookTree.melee(e.getSource());
        if (k == BookTree.WIND) {
            if (r(p, "a2") > 0 && e.getSource().getDirectEntity() instanceof Projectile) a *= 0.8f;
            if (r(p, "K1") > 0) a *= 1.1f;
            if (r(p, "K2") > 0 && MagicData.getPlayerMagicData(p).getMana() > p.getAttributeValue(AttributeRegistry.MAX_MANA.get()) * 0.5) a *= 0.85f;
            if (r(p, "K4") > 0 && WindFx.diving(p)) a *= 0.8f;
            boolean shelter = s.shelterUntil > now;
            if (melee && (shelter || r(p, "a4") > 0 && now >= s.pushReady)) {   // thrown back on the wind
                if (!shelter) s.pushReady = now + 60;
                Vec3 d = by.position().subtract(p.position()).multiply(1, 0, 1);
                if (d.lengthSqr() > 1e-4) Kit.push(by, d.normalize(), 1.1, 0.3);
                fx(p.serverLevel(), 22, mid(p), d.lengthSqr() > 1e-4 ? d.normalize() : Vec3.ZERO, 1.2f, 8);
            }
        } else {
            if (r(p, "n4") > 0 && MeridianFx.pages(p) == 1) a *= 0.9f;
        }
        e.setAmount(a);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || BookTree.kind(p) != BookTree.MERIDIAN || r(p, "h4") <= 0) return;
        st(p).afterglowUntil = p.level().getGameTime() + 100;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        int k = BookTree.kind(p);
        if (k != BookTree.WIND && k != BookTree.MERIDIAN) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        if (now % 20 == 0) {   // the standing stat nodes, refreshed while the book is worn
            if (k == BookTree.WIND) {
                if (r(p, "s1") > 0) TimedModifiers.apply(p, AttributeRegistry.MAX_MANA.get(), GRACE, "Sylph's Grace", 20.0 * r(p, "s1"), AttributeModifier.Operation.ADDITION, 30);
                if (r(p, "a1") > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, STEP, "Light Step", 0.05 * r(p, "a1"), AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            } else if (r(p, "h1") > 0) TimedModifiers.apply(p, Attributes.MAX_HEALTH, BODY, "Sunlit Body", 2.0 * r(p, "h1"), AttributeModifier.Operation.ADDITION, 30);
        }
        if (k == BookTree.WIND && s.shelterUntil > now) {   // Sylph Ward: projectiles torn apart before they reach you
            for (Projectile pr : sl.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(3), x -> x.getOwner() != p && x.isAlive())) {
                fx(sl, 22, pr.position(), pr.getDeltaMovement().normalize().scale(-1), 0.6f, 6);
                pr.discard();
            }
            if (now % 3 == 0) fx(sl, 23, p.position(), Vec3.ZERO, 1.6f, 6, p.getId());
        }
        if (k == BookTree.MERIDIAN && s.mendUntil > now && now % 20 == 0) p.heal(1f);   // Morning Light
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { STATE.remove(e.getEntity().getUUID()); }

    // ================================================================== the G wheel: utility only
    public static boolean wheel(ServerPlayer p, int k, int slot) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        Vec3 look = p.getLookAngle().normalize();
        if (k == BookTree.WIND) {
            switch (slot) {
                case 0 -> {   // Gust Step: carried 6 blocks wherever you look
                    p.setDeltaMovement(look.scale(1.9).add(0, look.y > -0.2 ? 0.2 : 0, 0));
                    p.hurtMarked = true;
                    p.resetFallDistance();
                    fx(sl, 21, p.position().add(0, 1, 0), look, 1f, 12, p.getId());
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.6f, 1.6f);
                    return true;
                }
                case 1 -> {   // Updraft: lifted high, then light as a leaf
                    p.setDeltaMovement(p.getDeltaMovement().multiply(0.5, 0, 0.5).add(0, 1.7, 0));
                    p.hurtMarked = true;
                    p.resetFallDistance();
                    TimedModifiers.apply(p, net.minecraftforge.common.ForgeMod.ENTITY_GRAVITY.get(), FLOAT, "Updraft", -0.75, AttributeModifier.Operation.MULTIPLY_TOTAL, 120);
                    fx(sl, 21, p.position(), new Vec3(0, 1, 0), 1.4f, 20, p.getId());
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.8f, 1.2f);
                    return true;
                }
                case 2 -> {   // Crosswind: every foe within 8 blown away (no harm - only the wind)
                    for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(8))) {
                        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
                        if (d.lengthSqr() > 1e-4) Kit.push(t, d.normalize(), 1.6, 0.45);
                    }
                    fx(sl, 22, p.position().add(0, 1, 0), Vec3.ZERO, 8f, 14);
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.2f, 0.7f);
                    return true;
                }
                case 4 -> { return SkyBlades.call(p); }   // Zephyr Edge
                default -> {   // Sylph Ward
                    s.shelterUntil = now + 80;
                    fx(sl, 23, p.position(), Vec3.ZERO, 1.6f, 80, p.getId());
                    sl.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.4f, 1.6f);
                    return true;
                }
            }
        }
        switch (slot) {
            case 0 -> {   // Turn the Page: the other pages for 30 s
                int to = MeridianFx.pages(p) == 1 ? 0 : 1;
                MeridianFx.eclipse(p, to, 600);
                p.displayClientMessage(Component.literal(to == 0 ? "You turn to the day pages - the sun answers you for now." : "You turn to the night pages - dusk comes early.")
                        .withStyle(ChatFormatting.GOLD), true);
                fx(sl, 24, p.position(), Vec3.ZERO, 1.4f, 24, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
                return true;
            }
            case 1 -> {   // Solar Step
                p.setDeltaMovement(look.multiply(1, 0.3, 1).scale(1.9).add(0, 0.15, 0));
                p.hurtMarked = true;
                p.resetFallDistance();
                fx(sl, 21, p.position().add(0, 1, 0), look, 1f, 12, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.5f, 1.6f);
                return true;
            }
            case 2 -> {   // Morning Light
                s.mendUntil = now + 80;
                TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, MORNING, "Morning Light", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 80);
                fx(sl, 24, p.position(), Vec3.ZERO, 1f, 80, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
                return true;
            }
            default -> {   // Sun Gift
                MeridianFx.glow(p, 400);
                fx(sl, 24, p.position(), Vec3.ZERO, 2f, 30, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.5f);
                return true;
            }
        }
    }

    /** What the wheel's middle shows: Wind {shelter ticks, tailwind stacks}; Meridian {pages 0/1, forced ticks}. */
    public static int[] extra(ServerPlayer p, int k) {
        long now = p.level().getGameTime();
        S s = st(p);
        if (k == BookTree.WIND) return new int[]{(int) Math.max(0, s.shelterUntil - now), s.tailUntil > now ? s.tail : 0};
        return new int[]{MeridianFx.pages(p), MeridianFx.eclipsed(p) >= 0 ? 1 : 0};
    }

    public static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life) { EdgeTrees.fx(sl, kind, c, u, r, life, -1); }
    public static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life, int follow) { EdgeTrees.fx(sl, kind, c, u, r, life, follow); }

    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
}
