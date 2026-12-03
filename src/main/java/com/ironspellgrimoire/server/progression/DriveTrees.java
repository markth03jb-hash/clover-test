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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Overdrive and Weather Grimoires' trees at work (the nodes are in server/BookTree: OVERDRIVE and WEATHER).
 * <ul>
 *   <li>The Heartbeat Path (Overdrive): grows with the harm its pages deal. Racing Heart (every blow beats the heart a
 *       little faster); the Draw, Pulse and Survive branches; the G wheel - none of which strikes: Quickdraw (always),
 *       Sheathe, Breathe, Pulse Sense.</li>
 *   <li>The Forecast (Weather): grows with the harm your sky deals. Your Own Sky (mana back on every blow); the Sky,
 *       Front and Climate branches; the G wheel: Change Forecast (always), Tailwind Hop, Umbrella, Clear Skies.</li>
 * </ul>
 * The pages' own numbers are untouched - only the learned nodes add to them. Their blows come through AstaFx.damage:
 * {@link #mult} and {@link #afterHit}; OverdriveFx and WeatherFx call the small hooks below. The wheels' particles are
 * client/EdgeParticles (FxPacket shape 106, kinds 30-34).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class DriveTrees {
    private DriveTrees() {}

    public static final Set<String> OD_PAGES = Set.of("pulse_cut", "adrenaline_rush", "heartbeat", "flatline", "tachycardia", "ribbon_bind", "final_beat");
    public static final Set<String> WX_PAGES = Set.of("sunbeam", "downpour", "thunderclap", "hailstorm", "gale", "cyclone", "rainbow", "eye_of_the_storm", "cataclysm", "forecast_bolt");
    public static final Set<String> SKY = Set.of("sunbeam", "thunderclap", "hailstorm"), FRONT = Set.of("downpour", "gale", "cyclone");

    public static final UUID HANDS = UUID.fromString("5c7e0000-0000-4000-8000-000000000101"), HEART = UUID.fromString("5c7e0000-0000-4000-8000-000000000102"),
            ENDURE = UUID.fromString("5c7e0000-0000-4000-8000-000000000103"), SENSE = UUID.fromString("5c7e0000-0000-4000-8000-000000000104"),
            STEADY = UUID.fromString("5c7e0000-0000-4000-8000-000000000105"), WEATHERED = UUID.fromString("5c7e0000-0000-4000-8000-000000000106"),
            STILL = UUID.fromString("5c7e0000-0000-4000-8000-000000000107"), COLD = UUID.fromString("5c7e0000-0000-4000-8000-000000000108"),
            FROST = UUID.fromString("5c7e0000-0000-4000-8000-000000000109"), PREV_CHILL = UUID.fromString("5c7e0000-0000-4000-8000-00000000010a"),
            PREV_WIND = UUID.fromString("5c7e0000-0000-4000-8000-00000000010b");

    public static final class S {
        public long decoyUntil, senseUntil, umbrellaUntil;
        public Vec3 decoyAt;
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), u -> new S()); }
    private static boolean inner;

    public static int r(ServerPlayer p, String id) { return BookTree.rank(p, id); }
    private static boolean od(ServerPlayer p) { return BookTree.kind(p) == BookTree.OVERDRIVE; }
    private static boolean wx(ServerPlayer p) { return BookTree.kind(p) == BookTree.WEATHER; }

    // ================================================================== the pages' blows
    public static float mult(ServerPlayer p, LivingEntity t, String id) {
        int k = BookTree.kind(p);
        if (k == BookTree.OVERDRIVE && OD_PAGES.contains(id)) {
            float m = 1f + 0.05f * r(p, "d1");
            if (r(p, "d2") > 0 && id.equals("pulse_cut")) m *= 1.25f;
            if (r(p, "d3") > 0 && id.equals("flatline")) m *= 1.25f;
            if (r(p, "p5") > 0 && id.equals("tachycardia")) m *= 1.2f;
            if (r(p, "p3") > 0 && OverdriveFx.state(p) >= 1) m *= 1.1f;
            return m;
        }
        if (k == BookTree.WEATHER && WX_PAGES.contains(id)) {
            int f = WeatherFx.forecast(p);
            float m = 1f;
            if (SKY.contains(id)) m += 0.05f * r(p, "k1");
            if (FRONT.contains(id)) m += 0.05f * r(p, "f1");
            if (r(p, "k2") > 0 && id.equals("sunbeam")) m *= 1.25f;
            if (r(p, "k3") > 0 && id.equals("thunderclap")) m *= 1.25f;
            if (r(p, "k4") > 0 && id.equals("hailstorm")) m *= 1.25f;
            if (r(p, "f2") > 0 && id.equals("downpour")) m *= 1.25f;
            if (r(p, "f3") > 0 && id.equals("gale")) m *= 1.25f;
            if (r(p, "f4") > 0 && id.equals("cyclone")) m *= 1.25f;
            if (r(p, "k5") > 0 && (f == WeatherFx.SUN || f == WeatherFx.STORM)) m *= 1.1f;
            if (r(p, "c4") > 0 && f == WeatherFx.SUN) m *= 1.05f;
            if (r(p, "K4") > 0 && f != WeatherFx.SUN && WeatherFx.previous(p) == WeatherFx.SUN) m *= 1.15f;   // Changing Skies: the sun's gift kept
            return m;
        }
        return 1f;
    }

    public static void afterHit(ServerPlayer p, LivingEntity t, String id, float dmg) {
        if (inner) return;
        int k = BookTree.kind(p);
        ServerLevel sl = p.serverLevel();
        if (k == BookTree.OVERDRIVE && OD_PAGES.contains(id)) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            OverdriveFx.raise(p, 1);   // Racing Heart
            if (r(p, "d5") > 0 && id.equals("ribbon_bind")) again(p, t, dmg * 0.4f, id, 8);
            if (r(p, "s5") > 0) mana(p, 2);
            return;
        }
        if (k == BookTree.WEATHER && WX_PAGES.contains(id)) {
            BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
            mana(p, 1);   // Your Own Sky
            int f = WeatherFx.forecast(p);
            if (r(p, "c2") > 0 && f == WeatherFx.RAIN) p.heal(0.5f);
            if (r(p, "c3") > 0 && f == WeatherFx.HAIL) TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, COLD, "Cold Front", -0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            if (r(p, "K2") > 0 && (f == WeatherFx.HAIL || id.equals("hailstorm")))   // Permafrost: chilled twice as hard
                TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, FROST, "Permafrost", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
            if (r(p, "K1") > 0 && (id.equals("thunderclap") || id.equals("eye_of_the_storm")) && WeatherFx.wet(t)) {   // Lightning Rod
                for (LivingEntity o : enemies(sl, p, t.getBoundingBox().inflate(6))) {
                    if (o == t || !WeatherFx.wet(o)) continue;
                    WeatherFx.bolt(sl, o.position(), 0.6f);
                    again(p, o, dmg * 0.5f, "forecast_bolt", 3);
                    break;
                }
            }
            if (r(p, "K4") > 0) {   // Changing Skies: the last forecast's gift as well
                int prev = WeatherFx.previous(p);
                if (prev != f) switch (prev) {
                    case WeatherFx.RAIN -> { p.heal(0.5f); WeatherFx.soak(t, 100); }
                    case WeatherFx.STORM -> {
                        if (p.getRandom().nextFloat() < 0.2f) { WeatherFx.bolt(sl, t.position(), 0.6f); again(p, t, dmg * 0.3f, "forecast_bolt", 6); }
                    }
                    case WeatherFx.HAIL -> TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, PREV_CHILL, "Chilled by hail", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                    case WeatherFx.WIND -> Kit.push(t, flat(t.position().subtract(p.position())), 0.35, 0.1);
                    default -> {}
                }
            }
        }
    }

    private static void again(ServerPlayer p, LivingEntity t, float dmg, String id, int delay) {
        AstaFx.later(delay, () -> {
            if (!t.isAlive() || !p.isAlive()) return;
            t.invulnerableTime = 0;
            inner = true;
            try { AstaFx.damage(p, t, dmg, id); } finally { inner = false; }
        });
    }

    private static void mana(ServerPlayer p, float amount) {
        var md = MagicData.getPlayerMagicData(p);
        md.setMana(Math.min((float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get()), md.getMana() + amount));
    }

    // ================================================================== small hooks (OverdriveFx, WeatherFx)
    /** Quick Blood: the heart climbs faster. */
    public static float raiseMult(ServerPlayer p) { return od(p) && r(p, "p2") > 0 ? 1.25f : 1f; }
    /** Iron Heart: the heart's ceiling. */
    public static float cap(ServerPlayer p, float max) { return od(p) && r(p, "K1") > 0 ? Math.min(max, 210f) : max; }
    public static boolean ironHeart(ServerPlayer p) { return od(p) && r(p, "K1") > 0; }
    /** Trained Heart: how often the Redline strains you (ticks). */
    public static int strainEvery(ServerPlayer p) { return od(p) && r(p, "p4") > 0 ? 80 : 40; }
    /** Quick Recovery: how long a collapse lasts. */
    public static int collapseTicks(ServerPlayer p, int ticks) { return od(p) && r(p, "s4") > 0 ? ticks / 2 : ticks; }
    /** Long Read: more ticks for Read the Pulse. */
    public static int readBonus(ServerPlayer p) { return od(p) && r(p, "s3") > 0 ? 40 : 0; }
    /** Flatliner: how much of the spent heart rate (above resting) Final Beat keeps. */
    public static float flatlinerKeep(ServerPlayer p, float spent) { return od(p) && r(p, "K3") > 0 ? Math.max(0, spent) * 0.4f : 0f; }
    /** Afterimage: Adrenaline Rush has just carried you off from {@code from}. */
    public static void rushed(ServerPlayer p, Vec3 from) {
        if (!od(p) || r(p, "K4") <= 0) return;
        S s = st(p);
        s.decoyUntil = p.level().getGameTime() + 60;
        s.decoyAt = from;
        fx(p.serverLevel(), 30, from.add(0, 1, 0), Vec3.ZERO, 1f, 60);
    }
    /** Eye Wall: more ticks of Eye of the Storm. */
    public static int eyeBonus(ServerPlayer p) { return wx(p) && r(p, "K3") > 0 ? 200 : 0; }

    // ================================================================== casting, blows on you
    @SubscribeEvent
    public static void onCast(io.redspace.ironsspellbooks.api.events.SpellOnCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSpellId() == null) return;
        String id = e.getSpellId().substring(e.getSpellId().indexOf(':') + 1);
        if (od(p) && r(p, "s2") > 0 && id.equals("second_wind")) AstaFx.later(4, () -> { if (p.isAlive()) p.heal(3f); });   // Deep Breath
    }

    /** Afterimage: the next attack on you strikes the image you left behind. */
    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !od(p) || !(e.getSource().getEntity() instanceof LivingEntity a) || a == p) return;
        S s = st(p);
        if (s.decoyUntil <= p.level().getGameTime()) return;
        e.setCanceled(true);
        s.decoyUntil = 0;
        Vec3 at = s.decoyAt != null ? s.decoyAt : p.position();
        fx(p.serverLevel(), 30, at.add(0, 1, 0), Vec3.ZERO, 1.4f, 10);
        p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.6f);
        p.displayClientMessage(Component.literal("It struck your afterimage").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide() || !(e.getEntity() instanceof ServerPlayer p) || !wx(p)) return;
        float a = e.getAmount();
        int f = WeatherFx.forecast(p);
        if (r(p, "f5") > 0 && Moves.inMode(p, WeatherFx.FOG_BANK)) a *= 0.9f;   // Thick Fog
        if (r(p, "c5") > 0 && f == WeatherFx.FOG) a *= 0.95f;                    // Still Air
        if (r(p, "K4") > 0 && f != WeatherFx.FOG && WeatherFx.previous(p) == WeatherFx.FOG) a *= 0.85f;   // Changing Skies: the fog's gift kept
        e.setAmount(a);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        int k = BookTree.kind(p);
        if (k != BookTree.OVERDRIVE && k != BookTree.WEATHER) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        if (now % 20 == 0) {   // the standing stat nodes, refreshed while the book is worn
            if (k == BookTree.OVERDRIVE) {
                boolean blade = OverdriveFx.holding(p);
                if (r(p, "p1") > 0) TimedModifiers.apply(p, Attributes.MAX_HEALTH, HEART, "Strong Heart", 2.0 * r(p, "p1"), AttributeModifier.Operation.ADDITION, 30);
                if (r(p, "s1") > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, ENDURE, "Endurance", 0.05 * r(p, "s1"), AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                if (r(p, "d4") > 0 && blade) TimedModifiers.apply(p, Attributes.ATTACK_SPEED, HANDS, "Fast Hands", 0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                if (r(p, "K2") > 0 && blade) TimedModifiers.apply(p, Attributes.KNOCKBACK_RESISTANCE, STEADY, "Steady Hand", 1.0, AttributeModifier.Operation.ADDITION, 30);
            } else {
                int f = WeatherFx.forecast(p);
                if (r(p, "c1") > 0) TimedModifiers.apply(p, Attributes.MAX_HEALTH, WEATHERED, "Weathered", 2.0 * r(p, "c1"), AttributeModifier.Operation.ADDITION, 30);
                if (r(p, "c5") > 0 && f == WeatherFx.WIND) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, STILL, "Still Air", 0.05, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
                if (r(p, "K4") > 0 && f != WeatherFx.WIND && WeatherFx.previous(p) == WeatherFx.WIND)   // Changing Skies: the wind's gift kept
                    TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, PREV_WIND, "Changing Skies", 0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, 30);
            }
        }
        if (k == BookTree.WEATHER && s.umbrellaUntil > now) {   // Umbrella: projectiles break on your cloud
            for (Projectile pr : sl.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(3), x -> x.getOwner() != p && x.isAlive())) {
                fx(sl, 33, pr.position(), Vec3.ZERO, 0.5f, 6);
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
        Vec3 flat = flat(look);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        if (k == BookTree.OVERDRIVE) {
            switch (slot) {
                case 0 -> {   // Quickdraw: the Heartline into your hand, no beat added
                    if (OverdriveFx.holding(p)) { p.displayClientMessage(Component.literal("The Heartline is already in your hand.").withStyle(ChatFormatting.GRAY), true); return false; }
                    ItemStack held = p.getMainHandItem();
                    if (!held.isEmpty()) {
                        ItemStack copy = held.copy();
                        p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
                        if (!p.getInventory().add(copy)) {
                            p.getInventory().setItem(p.getInventory().selected, copy);
                            p.displayClientMessage(Component.literal("No room to put away what you're holding").withStyle(ChatFormatting.GRAY), true);
                            return false;
                        }
                    }
                    p.getInventory().setItem(p.getInventory().selected, new ItemStack(AddonItemRegistry.HEARTLINE.get()));
                    OverdriveFx.draw(sl, p);
                    play(sl, p.position(), "blade_draw", 0.9f, 1.3f);
                    return true;
                }
                case 1 -> {   // Sheathe: spring back
                    p.setDeltaMovement(flat.scale(-1.6).add(0, 0.3, 0));
                    p.hurtMarked = true;
                    p.resetFallDistance();
                    fx(sl, 31, p.position().add(0, 1, 0), flat.scale(-1), 1f, 12, p.getId());
                    play(sl, p.position(), "blade_draw", 0.7f, 0.7f);
                    return true;
                }
                case 2 -> {   // Breathe
                    OverdriveFx.setBpm(p, OverdriveFx.bpm(p) - 30);
                    OverdriveFx.breath(sl, p, 0f);
                    play(sl, p.position(), "breath", 0.9f, 1.1f);
                    return true;
                }
                default -> {   // Pulse Sense
                    s.senseUntil = now + 120;
                    TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SENSE, "Pulse Sense", 0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, 120);
                    for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(20))) fx(sl, 32, t.position(), Vec3.ZERO, t.getBbHeight(), 120, t.getId());
                    OverdriveFx.pulses(sl, p.position(), 4f, 26);
                    play(sl, p.position(), "heartbeat", 1f, 0.8f);
                    return true;
                }
            }
        }
        switch (slot) {
            case 0 -> {   // Change Forecast: the next sky
                WeatherFx.setForecast(p, (WeatherFx.forecast(p) + 1) % 6);
                fx(sl, 34, p.position(), new Vec3(WeatherFx.forecast(p), 0, 0), 1.2f, 20, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.2f);
                return true;
            }
            case 1 -> {   // Tailwind Hop: a long leap, landing soft
                p.setDeltaMovement(flat.scale(1.3).add(0, 0.95, 0));
                p.hurtMarked = true;
                final boolean[] landed = {false};
                for (int t = 1; t <= 80; t++) AstaFx.later(t, () -> { if (!landed[0] && p.isAlive()) { p.resetFallDistance(); if (p.onGround()) landed[0] = true; } });
                fx(sl, 21, p.position().add(0, 1, 0), flat, 1f, 12, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.6f, 1.5f);
                return true;
            }
            case 2 -> {   // Umbrella
                s.umbrellaUntil = now + 100;
                fx(sl, 33, p.position(), Vec3.ZERO, 1.4f, 100, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.WEATHER_RAIN_ABOVE, SoundSource.PLAYERS, 0.5f, 1.4f);
                return true;
            }
            default -> {   // Clear Skies
                WeatherFx.setForecast(p, WeatherFx.SUN);
                p.clearFire();
                p.getActiveEffects().stream().filter(x -> !x.getEffect().isBeneficial()).map(x -> x.getEffect()).toList().forEach(p::removeEffect);
                fx(sl, 34, p.position(), new Vec3(WeatherFx.SUN, 0, 0), 2f, 30, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.6f);
                return true;
            }
        }
    }

    /** What the wheel's middle shows: Overdrive {bpm, sense ticks}; Weather {forecast, umbrella ticks}. */
    public static int[] extra(ServerPlayer p, int k) {
        long now = p.level().getGameTime();
        S s = st(p);
        if (k == BookTree.OVERDRIVE) return new int[]{Math.round(OverdriveFx.bpm(p)), (int) Math.max(0, s.senseUntil - now)};
        return new int[]{WeatherFx.forecast(p), (int) Math.max(0, s.umbrellaUntil - now)};
    }

    public static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life) { EdgeTrees.fx(sl, kind, c, u, r, life, -1); }
    public static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life, int follow) { EdgeTrees.fx(sl, kind, c, u, r, life, follow); }

    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
}
