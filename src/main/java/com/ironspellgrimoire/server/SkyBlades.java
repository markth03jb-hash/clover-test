package com.ironspellgrimoire.server;

import static com.ironspellgrimoire.server.FxUtil.*;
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
    static final int WINDOW = 20;
    static final UUID REACH = UUID.fromString("5b2a9d3e-7f1c-4e8a-9c61-2d7e0b4f13a8");

    static final class S { int hits; long swing = -100; long lastArc = -100; }
    private static final Map<UUID, S> STATE = new HashMap<>();
    static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new S()); }

    static boolean holding(ServerPlayer p, Item it) { return p.getMainHandItem().is(it); }
    public static boolean zephyr(ServerPlayer p) { return holding(p, AddonItemRegistry.ZEPHYR_EDGE.get()); }

    // ------------------------------------------------------------------ the wheel: call the sword / let it go
    /** G wheel slot 5. In hand already: it fades. Else what's in your hand is put away and the sword takes its place. */
    static boolean call(ServerPlayer p) {
        Item it = AddonItemRegistry.ZEPHYR_EDGE.get();
        ServerLevel sl = p.serverLevel();
        if (holding(p, it)) {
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
    static void formChanged(ServerPlayer p) {}

    // ------------------------------------------------------------------ swings
    /** A full swing that struck something. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !zephyr(p) || p.getAttackStrengthScale(0.5f) < 0.9f) return;
        hit(p, e.getTarget() instanceof LivingEntity l ? l : null);
    }

    static void hit(ServerPlayer p, LivingEntity hit) {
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
        if (!zephyr(p)) return;
        if (p.level().getGameTime() - st(p).lastArc < p.getCurrentItemAttackStrengthDelay() * 0.9f) return;   // not a full swing yet
        swing(p, null);
    }

    /** Every full swing: the wind arc, and the window that makes a wind page stronger. */
    static void swing(ServerPlayer p, LivingEntity skip) {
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
        Vec3 c = eye.add(f.scale(0.8)).add(0, -0.3, 0);
        Vec3 up = new Vec3(0, 1, 0).add(rightOf(f).scale(0.35)).normalize();
        FxSend.crescent(sl, Fx.WIND, c, f, up, (float) r * 0.55f, (float) r, 10, 0.55f);
        FxSend.crescent(sl, Fx.SILVER, c.add(0, 0.15, 0), f, up, (float) r * 0.6f, (float) r * 0.95f, 8, 0.6f);
        sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.5f);
        for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(r, 2, r))) {
            if (t == skip) continue;
            Vec3 to = mid(t).subtract(eye);
            Vec3 tf = flat(to);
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

    // ------------------------------------------------------------------ reach
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
        AttributeInstance a = p.getAttribute(ForgeMod.ENTITY_REACH.get());
        if (a == null) return;
        double want = zephyr(p) ? (GaleForm.in(p) ? 2 : 1) : 0;
        AttributeModifier m = a.getModifier(REACH);
        if (m != null && m.getAmount() == want) return;
        if (m != null) a.removeModifier(REACH);
        if (want > 0) a.addTransientModifier(new AttributeModifier(REACH, "Zephyr Edge", want, AttributeModifier.Operation.ADDITION));
    }

    /** Test hooks. */
    static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
    static int testHits(ServerPlayer p) { return st(p).hits; }
}
