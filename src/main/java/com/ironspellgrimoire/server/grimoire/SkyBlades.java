package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonItemRegistry;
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
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Wind Grimoire's swords at work (the items: item/SkyBladeItem; models: tools/sky_blades.py).
 * <p>Zephyr Edge (G wheel slot 5, Gale side): +1 reach; every full swing throws a wind arc (3 to each foe in a 4-block
 * arc ahead); every third hit throws the foe back and lifts you 0.35; a wind page cast within 1 s of a swing is 25%
 * stronger. In Gale Form: +1 more reach and 8-block arcs.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class SkyBlades {
    private SkyBlades() {}

    public static final float ARC_DMG = 3f, EMPOWER = 1.25f;
    public static final double ARC = 4, ARC_GALE = 8, LIFT = 0.35;
    public static final int WINDOW = 20;
    public static final UUID REACH = UUID.fromString("5b2a9d3e-7f1c-4e8a-9c61-2d7e0b4f13a8");

    public static final class S { public int hits; public long swing = -100; public long lastArc = -100; }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new S()); }

    public static boolean holding(ServerPlayer p, Item it) { return p.getMainHandItem().is(it); }
    public static boolean zephyr(ServerPlayer p) { return holding(p, AddonItemRegistry.ZEPHYR_EDGE.get()); }
    public static boolean meridian(ServerPlayer p) { return holding(p, AddonItemRegistry.MERIDIAN_SPIKE.get()); }
    public static boolean twin(ServerPlayer p) { return holding(p, AddonItemRegistry.TWIN_SKY_BLADE.get()); }
    public static boolean anyBlade(ServerPlayer p) { return p.getMainHandItem().getItem() instanceof com.ironspellgrimoire.item.SkyBladeItem; }

    /** The blade of the side the book is on: Zephyr Edge (Gale) or Meridian Spike (Stellar). */
    public static Item sideBlade(ServerPlayer p) {
        ItemStack b = StellarSide.book(p);
        return b != null && StellarSide.stellar(b) ? AddonItemRegistry.MERIDIAN_SPIKE.get() : AddonItemRegistry.ZEPHYR_EDGE.get();
    }

    /** The book was turned over: a sky blade in hand turns into the other side's. */
    public static void flipped(ServerPlayer p, boolean toStellar) {
        if (!holding(p, AddonItemRegistry.ZEPHYR_EDGE.get()) && !holding(p, AddonItemRegistry.MERIDIAN_SPIKE.get())) return;
        p.getInventory().setItem(p.getInventory().selected, new ItemStack(toStellar ? AddonItemRegistry.MERIDIAN_SPIKE.get() : AddonItemRegistry.ZEPHYR_EDGE.get()));
        Vec3 hand = p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(0, -0.4, 0);
        if (toStellar) Stars.burst(p.serverLevel(), hand, 0.7f);
        else FxSend.ring(p.serverLevel(), Fx.WIND, hand, 1.2f, 0.2f, 0.05f, 8);
    }

    // ------------------------------------------------------------------ the wheel: call the sword / let it go
    /** G wheel slot 5. In hand already: it fades. Else what's in your hand is put away and the sword takes its place. */
    public static boolean call(ServerPlayer p) {
        Item it = sideBlade(p);
        ServerLevel sl = p.serverLevel();
        if (anyBlade(p)) {
            p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
            FxSend.ring(sl, Fx.WIND, p.position().add(0, 1, 0), 0.3f, 1.4f, 0.05f, 8);
            sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.4f, 2f);
            return true;
        }
        ItemStack held = p.getMainHandItem();
        if (!held.isEmpty()) {
            ItemStack copy = held.copy();
            p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
            if (!p.getInventory().add(copy)) {
                p.getInventory().setItem(p.getInventory().selected, copy);
                p.displayClientMessage(Component.literal("No room to put away what's in your hand.").withStyle(ChatFormatting.GRAY), true);
                return false;
            }
        }
        p.getInventory().setItem(p.getInventory().selected, new ItemStack(it));
        Vec3 hand = p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(0, -0.4, 0);
        FxSend.ring(sl, Fx.WIND, hand, 1.4f, 0.2f, 0.05f, 8);
        FxSend.trail(sl, Fx.WIND, hand.add(0, 1.2, 0), hand, 0.1f, 6);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.7f, 1.5f);
        return true;
    }

    /** Gale Form opened or closed (WindFx): the reach is refreshed on the next tick; batch 2 swaps blades on a flip. */
    public static void formChanged(ServerPlayer p) {}

    // ------------------------------------------------------------------ swings
    /** A full swing that struck something. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.getAttackStrengthScale(0.5f) < 0.9f) return;
        if (meridian(p)) { if (e.getTarget() instanceof LivingEntity l) meridianHit(p, l); return; }
        if (twin(p)) { LivingEntity l = e.getTarget() instanceof LivingEntity x ? x : null; swing(p, l); TwinSky.bladeShots(p, l); return; }
        if (!zephyr(p)) return;
        hit(p, e.getTarget() instanceof LivingEntity l ? l : null);
    }

    public static void hit(ServerPlayer p, LivingEntity hit) {
        swing(p, hit);
        if (hit == null) return;
        S s = st(p);
        if (++s.hits % 3 == 0) {   // every third: the foe flies, you rise
            Vec3 away = flat(hit.position().subtract(p.position()));
            if (away.lengthSqr() > 1e-4) {
                final Vec3 d = away.normalize();
                AstaFx.later(1, () -> { if (hit.isAlive()) Kit.push(hit, d, 1.5, 0.4); });
            }
            p.setDeltaMovement(p.getDeltaMovement().add(0, LIFT, 0));
            p.hurtMarked = true;
            p.resetFallDistance();
            ServerLevel sl = p.serverLevel();
            FxLib.impact(sl, Fx.WIND, mid(hit), 1.3f);
            sl.playSound(null, hit.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 1.3f);
        }
    }

    /** A swing at the air (client sends BookTree action 6 when the swing is full). */
    public static void airSwing(ServerPlayer p) {
        if (meridian(p)) {
            if (p.level().getGameTime() - st(p).lastArc < p.getCurrentItemAttackStrengthDelay() * 0.9f) return;
            st(p).lastArc = p.level().getGameTime();
            haloLance(p, null);
            return;
        }
        if (twin(p)) {
            if (p.level().getGameTime() - st(p).lastArc < p.getCurrentItemAttackStrengthDelay() * 0.9f) return;
            swing(p, null); TwinSky.bladeShots(p, null);
            return;
        }
        if (!zephyr(p)) return;
        if (p.level().getGameTime() - st(p).lastArc < p.getCurrentItemAttackStrengthDelay() * 0.9f) return;   // not a full swing yet
        swing(p, null);
    }

    /** Every full swing: the wind arc, and the window that makes a wind page stronger. */
    public static void swing(ServerPlayer p, LivingEntity skip) {
        S s = st(p);
        long now = p.level().getGameTime();
        if (now - s.lastArc < 6) return;   // one arc per swing, however it was reported
        s.lastArc = now; s.swing = now;
        boolean gale = GaleForm.in(p);
        double r = gale ? ARC_GALE : ARC;
        ServerLevel sl = p.serverLevel();
        Vec3 f = flat(p.getLookAngle());
        if (f.lengthSqr() < 1e-4) return;
        f = f.normalize();
        Vec3 eye = p.getEyePosition();
        Vec3 c = eye.add(f.scale(1.0)).add(0, -0.45, 0);
        Vec3 up = rightOf(f).add(0, 0.3, 0).normalize();   // the arc lies flat (a little tilted), sweeping out ahead
        FxSend.crescent(sl, Fx.WIND, c, f, up, (float) r * 0.55f, (float) r, 10, 0.55f);
        FxSend.crescent(sl, Fx.SILVER, c.add(0, 0.15, 0), f, up, (float) r * 0.6f, (float) r * 0.95f, 8, 0.6f);
        sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.5f);
        for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(r, 2, r))) {
            if (t == skip) continue;
            Vec3 to = mid(t).subtract(eye);
            Vec3 tf = hz(to);
            if (tf.length() > r + t.getBbWidth() * 0.5 || Math.abs(to.y) > 3) continue;
            if (tf.lengthSqr() > 1e-4 && tf.normalize().dot(f) < 0.34) continue;   // a ~140° arc ahead
            AstaFx.damage(p, t, ARC_DMG, "zephyr_edge");
        }
    }

    /** A wind page cast within 1 s of a swing: 25% stronger (WindSpell multiplies its power). Used up by that cast. */
    public static float empower(ServerPlayer p, String id) {
        if (!zephyr(p) || !SkyTrees.WIND_PAGES.contains(id)) return 1f;
        S s = st(p);
        if (p.level().getGameTime() - s.swing > WINDOW) return 1f;
        s.swing = -100;
        FxSend.ring(p.serverLevel(), Fx.WIND, p.position().add(0, 1.1, 0), 0.4f, 2.4f, 0.06f, 8);
        return EMPOWER;
    }

    // ------------------------------------------------------------------ the Meridian Spike
    public static final int MARK = 200, SPEAR_CHARGE = 12, SPEAR_CD = 60, STEP_WINDOW = 40;
    public static final float SPEAR_DMG = 8f, HALO_LANCE = 5f, STEP_MULT = 1.5f;
    public static final double SPEAR_RANGE = 20;
    private static final Map<Stars.Star, LivingEntity> MARKS = new HashMap<>();
    private static final Map<UUID, Long> STEPPED = new HashMap<>();

    /** A Meridian hit: the foe wears one of your stars for 10 s (a placed star like any other); in Star Form a halo star lances too. */
    public static void meridianHit(ServerPlayer p, LivingEntity t) {
        ServerLevel sl = p.serverLevel();
        MARKS.values().removeIf(x -> x == t);
        Stars.Star s = Stars.place(sl, p.getUUID(), markAt(t), MARK, false, StarPages.max(p));
        MARKS.put(s, t);
        haloLance(p, t);
        st(p).lastArc = sl.getGameTime();
    }

    public static Vec3 markAt(LivingEntity t) { return t.position().add(0, t.getBbHeight() + 0.6, 0); }

    /** Star Form: each swing, a lance (5) from a halo star at the foe - or where you look. */
    public static void haloLance(ServerPlayer p, LivingEntity t) {
        if (!StarForm.in(p)) return;
        var h = StarForm.halo(p);
        if (h.isEmpty()) return;
        Stars.Star from = h.get((int) (p.level().getGameTime() % h.size()));
        Vec3 aim = t != null ? mid(t) : p.getEyePosition().add(p.getLookAngle().scale(16));
        StarPages.lance(p, p.serverLevel(), from.pos, aim, HALO_LANCE, "stellar_crown");
    }

    /** Star Step landed (StarPages): the next Meridian swing within 2 s does x1.5. */
    public static void stepped(ServerPlayer p) { STEPPED.put(p.getUUID(), p.level().getGameTime()); }

    @SubscribeEvent
    public static void onHurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || !meridian(p)) return;
        Long at = STEPPED.remove(p.getUUID());
        if (at != null && p.level().getGameTime() - at <= STEP_WINDOW) {
            e.setAmount(e.getAmount() * STEP_MULT);
            Stars.burst(p.serverLevel(), mid(e.getEntity()), 1.0f);
        }
    }

    /** The charged right-click (0.6 s): a spear of starlight through everything for 20 blocks (8). 3 s between. */
    public static void spear(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 to = clip(sl, p, eye, eye.add(p.getLookAngle().scale(SPEAR_RANGE)));
        Vec3 from = eye.add(p.getLookAngle().scale(0.6)).add(0, -0.2, 0);
        Stars.lance(sl, from, to);
        Stars.burst(sl, from, 0.6f);
        for (LivingEntity t : enemies(sl, p, new AABB(from, to).inflate(1.2))) {
            if (closestOnSegment(from, to, mid(t)).distanceTo(mid(t)) > 0.9 + t.getBbWidth() * 0.5) continue;
            int when = (int) (from.distanceTo(mid(t)) / 4);
            AstaFx.later(when, () -> { if (t.isAlive() && alive(p)) AstaFx.damage(p, t, SPEAR_DMG, "meridian_spike"); });
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1f, 1.4f);
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.6f);
        p.getCooldowns().addCooldown(AddonItemRegistry.MERIDIAN_SPIKE.get(), SPEAR_CD);
    }

    /** The marks follow their foes, and go when the foe or the star does. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || MARKS.isEmpty()) return;
        var it = MARKS.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            Stars.Star s = en.getKey();
            LivingEntity t = en.getValue();
            long now = s.level().getGameTime();
            if (now > s.until || !t.isAlive() || t.isRemoved()) { it.remove(); continue; }
            if (now % 3 == 0 && markAt(t).distanceToSqr(s.pos) > 0.04) Stars.move(s, markAt(t), 3);
        }
    }

    // ------------------------------------------------------------------ reach
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
        AttributeInstance a = p.getAttribute(ForgeMod.ENTITY_REACH.get());
        if (a == null) return;
        double want = zephyr(p) ? (GaleForm.in(p) ? 2 : 1) : 0;   // (the Meridian Spike: no extra reach)
        AttributeModifier m = a.getModifier(REACH);
        if (m != null && m.getAmount() == want) return;
        if (m != null) a.removeModifier(REACH);
        if (want > 0) a.addTransientModifier(new AttributeModifier(REACH, "Zephyr Edge", want, AttributeModifier.Operation.ADDITION));
    }

    /** Test hooks. */
    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); STEPPED.remove(p.getUUID()); MARKS.clear(); }
    public static int testMarks() { return MARKS.size(); }
    public static int testHits(ServerPlayer p) { return st(p).hits; }
    /** Flat (y = 0), keeping the length - FxUtil.flat normalizes. */
    public static Vec3 hz(Vec3 v) { return new Vec3(v.x, 0, v.z); }
}
