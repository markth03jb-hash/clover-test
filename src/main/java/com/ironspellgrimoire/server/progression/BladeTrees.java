package com.ironspellgrimoire.server.progression;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Treasure and Slash Grimoires' trees at work (the nodes are in server/BookTree: TREASURE and SLASH).
 * <ul>
 *   <li>The Vault (Treasure): Open Ripples (mana back on every blow); the Arsenal, Chains and Vault branches; the G wheel
 *       - none of which strikes: Vault Step (always), Chain Grapple, Ripple Ward, Gold Lift.</li>
 *   <li>The Edge (Slash): Clean Lines (deeper into the badly hurt); the Precision, Wounds and Blur branches; the G wheel:
 *       Sheathe (always), Blur Step, Mark Prey, Sidestep.</li>
 * </ul>
 * Their blows come through AstaFx.damage: {@link #mult} and {@link #afterHit}; TreasureFx and SlashFx call the small
 * hooks below. The Treasure wheel draws with TreasureFx's own shapes, the Slash wheel with SlashFx's (shape 110).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class BladeTrees {
    private BladeTrees() {}

    public static final Set<String> TR_PAGES = Set.of("vault_volley", "gilded_spear", "vault_chains", "blade_wall", "blade_rain", "seeking_blades", "treasure_barrage",
            "vault_aegis", "kings_vault", "vault_breaker");
    public static final Set<String> ARSENAL = Set.of("vault_volley", "gilded_spear", "seeking_blades", "treasure_barrage");
    public static final Set<String> SL_PAGES = Set.of("phantom_slash", "crescent_cut", "shadow_step_slash", "thousand_cuts", "cross_reaper", "bleeding_edge", "ripper_frenzy", "bloody_massacre");

    public static final UUID FRAME = UUID.fromString("5c7e0000-0000-4000-8000-000000000201"), PURSE = UUID.fromString("5c7e0000-0000-4000-8000-000000000202"),
            SKIN = UUID.fromString("5c7e0000-0000-4000-8000-000000000203"), FEET = UUID.fromString("5c7e0000-0000-4000-8000-000000000204"),
            BLUR = UUID.fromString("5c7e0000-0000-4000-8000-000000000205"), MARK = UUID.fromString("5c7e0000-0000-4000-8000-000000000206"),
            SHEATHE = UUID.fromString("5c7e0000-0000-4000-8000-000000000207"), LIGHT = UUID.fromString("5c7e0000-0000-4000-8000-000000000208");

    public static final class S { public long wardUntil, missUntil, markUntil, lastCast = Long.MIN_VALUE / 2; public int interest; }
    private static boolean variety;   // Weapon Variety's own blows don't roll again
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), u -> new S()); }

    public static int r(ServerPlayer p, String id) { return BookTree.rank(p, id); }
    private static boolean tr(ServerPlayer p) { return BookTree.kind(p) == BookTree.TREASURE; }
    private static boolean sl(ServerPlayer p) { return BookTree.kind(p) == BookTree.SLASH; }

    // ================================================================== the pages' blows
    /** The Treasure Grimoire's pages hit 30% harder than they were first set (1.134.0, the owner's pick). */
    public static final float TREASURE_BUFF = 1.3f;

    public static float mult(ServerPlayer p, LivingEntity t, String id) {
        int k = BookTree.kind(p);
        if (TR_PAGES.contains(id) && k != BookTree.TREASURE) return TREASURE_BUFF;
        if (k == BookTree.TREASURE && TR_PAGES.contains(id)) {
            float m = TREASURE_BUFF;
            if (ARSENAL.contains(id)) m += 0.05f * r(p, "a1");
            if (r(p, "a2") > 0 && id.equals("gilded_spear")) m *= 1.25f;
            if (r(p, "a3") > 0 && id.equals("seeking_blades")) m *= 1.25f;
            if (r(p, "a4") > 0 && id.equals("treasure_barrage")) m *= 1.2f;
            if (r(p, "a5") > 0 && TreasureFx.kings(p)) m *= 1.1f;
            if (r(p, "c2") > 0 && id.equals("vault_chains")) m *= 1.25f;
            if (r(p, "c3") > 0 && id.equals("blade_wall")) m *= 1.25f;
            if (r(p, "c5") > 0 && id.equals("blade_rain")) m *= 1.25f;
            if (r(p, "v4") > 0 && id.equals("vault_breaker")) m *= 1.2f;
            if (r(p, "c6") > 0 && !id.equals("vault_chains") && TreasureFx.chained(t)) m *= 1.15f;   // Heavy Links
            if (r(p, "K5") > 0) m *= 1f + 0.04f * VaultRelics.count(p);   // Hoarder's Curse
            return m;
        }
        if (k == BookTree.SLASH && SL_PAGES.contains(id)) {
            float m = 1f + 0.05f * r(p, "e1");
            boolean hurt = t.getHealth() < t.getMaxHealth() * 0.5f;
            if (hurt) m *= 1.1f;   // Clean Lines
            if (r(p, "e2") > 0 && id.equals("phantom_slash")) m *= 1.25f;
            if (r(p, "e3") > 0 && id.equals("crescent_cut")) m *= 1.25f;
            if (r(p, "e4") > 0 && id.equals("cross_reaper")) m *= 1.25f;
            if (r(p, "e5") > 0 && id.equals("bloody_massacre")) m *= 1.2f;
            if (r(p, "b2") > 0 && id.equals("thousand_cuts")) m *= 1.25f;
            if (r(p, "b3") > 0 && id.equals("bleeding_edge")) m *= 1.25f;
            if (r(p, "b4") > 0 && hurt) m *= 1.15f;
            if (r(p, "s2") > 0 && id.equals("shadow_step_slash")) m *= 1.25f;
            if (r(p, "K1") > 0) m *= 1.15f;
            if (r(p, "K2") > 0 && t.getHealth() < t.getMaxHealth() * 0.3f) m *= 1.25f;
            return m;
        }
        return 1f;
    }

    public static void afterHit(ServerPlayer p, LivingEntity t, String id, float dmg) {
        int k = BookTree.kind(p);
        if (k == BookTree.TREASURE && TR_PAGES.contains(id)) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            mana(p, 1 + (r(p, "v5") > 0 ? 2 : 0));   // Open Ripples (Treasury: more)
            if (r(p, "a6") > 0 && !variety && ARSENAL.contains(id) && t.isAlive() && p.getRandom().nextFloat() < 0.3f) weaponVariety(p, t, id, dmg);
            return;
        }
        if (k == BookTree.SLASH && SL_PAGES.contains(id)) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            if (r(p, "s4") > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, BLUR, "Afterblur", 0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
            if (r(p, "s5") > 0) mana(p, 2);
        }
    }

    /** Weapon Variety: the blade that hit was an axe (cleaves a second foe), a mace (knocks back) or a rapier (pierces: +10%). */
    private static void weaponVariety(ServerPlayer p, LivingEntity t, String id, float dmg) {
        ServerLevel sl = p.serverLevel();
        variety = true;
        try {
            switch (p.getRandom().nextInt(3)) {
                case 0 -> {
                    LivingEntity o = null;
                    for (LivingEntity e : enemies(sl, p, t.getBoundingBox().inflate(3))) if (e != t && (o == null || e.distanceToSqr(t) < o.distanceToSqr(t))) o = e;
                    if (o != null) {
                        TreasureFx.weapon(sl, t.position().add(0, t.getBbHeight() * 0.6, 0), o.position().add(0, o.getBbHeight() * 0.6, 0), TreasureFx.AXE, 0.9f, 0, 6);
                        AstaFx.damage(p, o, dmg * 0.5f, id);
                    }
                }
                case 1 -> {
                    if (!IceFx.boss(t)) {
                        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
                        if (d.lengthSqr() > 1e-4) { t.push(d.normalize().x * 0.8, 0.25, d.normalize().z * 0.8); t.hurtMarked = true; }
                    }
                    sl.playSound(null, t.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.6f);
                }
                default -> {
                    t.invulnerableTime = 0;
                    AstaFx.damage(p, t, dmg * 0.1f, id);
                }
            }
        } finally { variety = false; }
    }

    private static void mana(ServerPlayer p, float amount) {
        var md = MagicData.getPlayerMagicData(p);
        md.setMana(Math.min((float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get()), md.getMana() + amount));
    }

    // ================================================================== small hooks (TreasureFx, SlashFx)
    /** Deep Vault: more portals held open. */
    public static int morePortals(ServerPlayer p) { return tr(p) && r(p, "v2") > 0 ? 2 : 0; }
    /** Long Ripples: ticks more the portals stay open. */
    public static int longerRipples(ServerPlayer p) { return tr(p) && r(p, "v3") > 0 ? 80 : 0; }
    /** Golden Hoard: how much each open portal adds. */
    public static float perPortal(ServerPlayer p) { return tr(p) && r(p, "K1") > 0 ? 0.08f : 0.05f; }
    /** Gilded Guard: the Aegis softer still. */
    public static float aegisGuard(ServerPlayer p) { return tr(p) && r(p, "c4") > 0 ? 0.9f : 1f; }
    /** Answering Steel: weapons the Aegis answers with. */
    public static int aegisBlades(ServerPlayer p) { return tr(p) && r(p, "K4") > 0 ? 2 : 1; }
    /** King's Hoard: ticks more of King's Vault. */
    public static int kingsBonus(ServerPlayer p) { return tr(p) && r(p, "K3") > 0 ? 200 : 0; }
    /** Echoing Volley: Vault Volley fires a second round. */
    public static boolean echoingVolley(ServerPlayer p) { return tr(p) && r(p, "a7") > 0; }
    /** Chain Web: Vault Chains also binds the nearest other foe. */
    public static boolean chainWeb(ServerPlayer p) { return tr(p) && r(p, "c7") > 0; }
    /** Interest: portals stored while you weren't casting (one per 10 s, up to 2) - used up by the cast that asks. */
    public static int takeInterest(ServerPlayer p) {
        if (!tr(p) || r(p, "v6") <= 0) return 0;
        S s = st(p);
        int n = s.interest;
        s.interest = 0;
        return n;
    }
    /** Longer / Endless Carnival: ticks more of Cutting Carnival. */
    public static int carnivalBonus(ServerPlayer p) { return sl(p) ? (r(p, "s3") > 0 ? 100 : 0) + (r(p, "K3") > 0 ? 200 : 0) : 0; }
    /** Ghost Step: Behind You has just landed. */
    public static void steppedBehind(ServerPlayer p) { if (sl(p) && r(p, "K4") > 0) st(p).missUntil = p.level().getGameTime() + 40; }

    // ================================================================== blows on you, kills, the standing nodes
    /** Interest counts the quiet time between Treasure casts. */
    @SubscribeEvent
    public static void onCast(io.redspace.ironsspellbooks.api.events.SpellOnCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSpellId() == null || !tr(p)) return;
        String id = e.getSpellId().substring(e.getSpellId().indexOf(':') + 1);
        if (!TR_PAGES.contains(id)) return;
        S s = st(p);
        long now = p.level().getGameTime();
        s.interest = (int) Math.min(2, Math.max(0, (now - s.lastCast) / 200));
        s.lastCast = now;
    }

    /** Sidestep and Ghost Step: the next blow misses. */
    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !sl(p) || !(e.getSource().getEntity() instanceof LivingEntity a) || a == p) return;
        S s = st(p);
        if (s.missUntil <= p.level().getGameTime()) return;
        e.setCanceled(true);
        s.missUntil = 0;
        SlashFx.dart(p.serverLevel(), p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(rightOf(flat(p.getLookAngle())).scale(0.8)));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide() || !(e.getEntity() instanceof ServerPlayer p)) return;
        if (sl(p) && r(p, "K1") > 0) e.setAmount(e.getAmount() * 1.1f);   // Thousand Lines
        if (tr(p) && r(p, "K2") > 0 && TreasureFx.kings(p)) e.setAmount(e.getAmount() * 0.85f);   // Iron Wall
        if (tr(p) && r(p, "K5") > 0) e.setAmount(e.getAmount() * (1f + 0.02f * VaultRelics.count(p)));   // Hoarder's Curse
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p && sl(p) && r(p, "b5") > 0) p.heal(2f);   // Red Harvest
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        int k = BookTree.kind(p);
        if (k != BookTree.TREASURE && k != BookTree.SLASH) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        if (now % 20 == 0) {
            if (k == BookTree.TREASURE) {
                if (r(p, "c1") > 0) TimedModifiers.apply(p, Attributes.MAX_HEALTH, FRAME, "Gilded Frame", 2.0 * r(p, "c1"), AttributeModifier.Operation.ADDITION, 30);
                if (r(p, "v1") > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, PURSE, "Light Purse", 0.05 * r(p, "v1"), AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                int empty = VaultRelics.slots(p) - VaultRelics.count(p);
                if (r(p, "K6") > 0 && empty > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, LIGHT, "Travelling Light", 0.03 * empty, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                if (r(p, "v7") > 0) { int c = TreasureFx.closedUnused(p); if (c > 0) mana(p, 3f * c); }   // Golden Return
            } else {
                if (r(p, "b1") > 0) TimedModifiers.apply(p, Attributes.MAX_HEALTH, SKIN, "Thin Skin", 2.0 * r(p, "b1"), AttributeModifier.Operation.ADDITION, 30);
                if (r(p, "s1") > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, FEET, "Light Feet", 0.05 * r(p, "s1"), AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            }
        }
        if (k == BookTree.TREASURE && st(p).wardUntil > now) {   // Ripple Ward: projectiles fall into a portal
            for (Projectile pr : sl.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(3), x -> x.getOwner() != p && x.isAlive())) {
                TreasureFx.portal(sl, pr.position(), pr.getDeltaMovement().lengthSqr() > 1e-4 ? pr.getDeltaMovement().normalize() : new Vec3(0, 0, 1), 0.5f, 8);
                pr.discard();
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { STATE.remove(e.getEntity().getUUID()); }

    // ================================================================== the G wheel: utility only
    public static boolean wheel(ServerPlayer p, int k, int slot) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        Vec3 look = p.getLookAngle().normalize();
        if (k == BookTree.TREASURE) {
            switch (slot) {
                case 0 -> {   // Vault Step: into a ripple, out of another
                    Vec3 from = p.position();
                    Vec3 to = clip(sl, p, p.getEyePosition(), p.getEyePosition().add(look.scale(8))).subtract(look.scale(0.6)).add(0, -1.5, 0);
                    Vec3 safe = SpaceFx.safe(sl, to, p);
                    if (safe == null) return false;
                    TreasureFx.portal(sl, from.add(0, 1, 0), look, 1.2f, 12);
                    TreasureFx.portal(sl, safe.add(0, 1, 0), look, 1.2f, 12);
                    SpaceFx.move(p, safe, p.getYRot());
                    p.resetFallDistance();
                    play(sl, safe, "portal_open", 0.8f, 1.3f);
                    return true;
                }
                case 1 -> {   // Chain Grapple: pulled along a chain
                    Vec3 eye = p.getEyePosition(), at = clip(sl, p, eye, eye.add(look.scale(24)));
                    if (at.distanceTo(eye) < 2) return false;
                    Vec3 d = at.subtract(p.position());
                    p.setDeltaMovement(d.normalize().scale(Math.min(2.6, 0.9 + d.length() * 0.12)).add(0, 0.25, 0));
                    p.hurtMarked = true;
                    TreasureFx.portal(sl, at, look.scale(-1), 0.8f, 14);
                    FxSend.beam(sl, Fx.GOLD, eye.add(0, -0.4, 0), at, 0.06f, 8);
                    final boolean[] landed = {false};
                    for (int t = 2; t <= 60; t++) AstaFx.later(t, () -> { if (!landed[0] && p.isAlive()) { p.resetFallDistance(); if (p.onGround()) landed[0] = true; } });
                    sl.playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 0.8f);
                    return true;
                }
                case 2 -> {   // Ripple Ward
                    s.wardUntil = now + 80;
                    TreasureFx.aegis(sl, p, 80);
                    play(sl, p.position(), "portal_open", 0.7f, 1.6f);
                    return true;
                }
                default -> {   // Gold Lift: a blade under your feet carries you up, and you land soft
                    p.setDeltaMovement(p.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, 1.5, 0));
                    p.hurtMarked = true;
                    TreasureFx.portal(sl, p.position().add(0, 0.1, 0), new Vec3(0, 1, 0), 1.2f, 14);
                    TreasureFx.weapon(sl, p.position().add(0, -0.3, 0), p.position().add(0, 6, 0), TreasureFx.SWORD, 1.4f, 0, 6);
                    final boolean[] landed = {false};
                    for (int t = 4; t <= 100; t++) AstaFx.later(t, () -> { if (!landed[0] && p.isAlive()) { p.resetFallDistance(); if (p.onGround()) landed[0] = true; } });
                    play(sl, p.position(), "portal_open", 0.8f, 1.0f);
                    return true;
                }
            }
        }
        switch (slot) {
            case 0 -> {   // Sheathe: out of the fight, faster
                TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SHEATHE, "Sheathed", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 100);
                SlashFx.edge(sl, p.position().add(0, 1.0, 0).add(rightOf(flat(look)).scale(-0.5)), p.position().add(0, 0.6, 0).add(rightOf(flat(look)).scale(0.5)), 2, 0.6f);
                sl.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8f, 1.5f);
                return true;
            }
            case 1 -> {   // Blur Step
                Vec3 from = p.position();
                Vec3 to = clip(sl, p, p.getEyePosition(), p.getEyePosition().add(look.scale(7))).subtract(look.scale(0.6)).add(0, -1.5, 0);
                Vec3 safe = SpaceFx.safe(sl, to, p);
                if (safe == null) return false;
                SlashFx.dart(sl, from.add(0, 1, 0), safe.add(0, 1, 0));
                SpaceFx.move(p, safe, p.getYRot());
                p.resetFallDistance();
                sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 2.0f);
                return true;
            }
            case 2 -> {   // Mark Prey
                s.markUntil = now + 120;
                TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, MARK, "Mark Prey", 0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, 120);
                for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(20))) SlashFx.mark(sl, t, 120);
                sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.4f, 0.6f);
                return true;
            }
            default -> {   // Sidestep
                Vec3 side = rightOf(flat(look));
                if (p.getRandom().nextBoolean()) side = side.scale(-1);
                p.setDeltaMovement(side.scale(1.0).add(0, 0.15, 0));
                p.hurtMarked = true;
                s.missUntil = now + 40;
                SlashFx.dart(sl, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(side.scale(2)));
                sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.8f);
                return true;
            }
        }
    }

    /** What the wheel's middle shows: Treasure {open portals, ward ticks}; Slash {mark ticks, miss ticks}. */
    public static int[] extra(ServerPlayer p, int k) {
        long now = p.level().getGameTime();
        S s = st(p);
        if (k == BookTree.TREASURE) {
            int[] r = VaultRelics.panel(p);
            return new int[]{TreasureFx.openNow(p), (int) Math.max(0, s.wardUntil - now), r[0], r[1], r[2], r[3]};
        }
        return new int[]{(int) Math.max(0, s.markUntil - now), (int) Math.max(0, s.missUntil - now)};
    }

    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
}
