package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.story.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Twin Sky - the Wind Grimoire's two halves at once (keystone K7, after a rematch with the Star Double: one phase, 240).
 * <ul>
 *   <li>Turn the book over while in Gale Form or Star Form: both skies join for 20 s (180 s between). You fly; six stars of
 *       your own turn round you (free - they are not your placed stars); both sets of pages are on the wheel.</li>
 *   <li>Every wind page you cast also fires a star-wind blade from each of those six stars at 35% (2.8 each).</li>
 *   <li>A sky blade in your hand becomes the Twin Sky Blade: each full swing throws a wind arc (3) and three star shots (2.5).</li>
 *   <li>Heaven's Gale (cast Spirit Dive or Stellar Crown in it, once): 30 star-wind blades fall within 12 blocks, 6 each.</li>
 *   <li>When it ends, it takes all your mana.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class TwinSky {
    private TwinSky() {}

    public static final String WON = "isg_twin";   // the book: the rematch is won
    public static final String TRIAL = "isg_twin_trial";
    public static final int TIME = 200 * ModeTime.LONGER, CD = 3600, HALO = 6, GALE_BLADES = 30, TRIAL_HP = 240;
    public static final float ECHO = 2.8f, SHOT = 2.5f, GALE_DMG = 6f;
    public static final double GALE_R = 12;

    public static final class S {
        public long until, ready;
        public final List<Stars.Star> halo = new ArrayList<>();
        public boolean galeUsed, gaveFlight;
        public int galeTimes;
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    public static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new S()); }

    /** The halo's owner: a name of its own, so these stars never count as the player's placed stars. */
    public static UUID haloOwner(ServerPlayer p) { return UUID.nameUUIDFromBytes(("twin_sky:" + p.getUUID()).getBytes()); }

    public static boolean in(ServerPlayer p) {
        S s = STATE.get(p.getUUID());
        return s != null && s.until > p.level().getGameTime();
    }

    public static boolean won(ItemStack b) { return b != null && b.hasTag() && b.getTag().getBoolean(WON); }

    /**
     * The book was turned over (StellarSide.tap): in a form, with the keystone, the skies join instead. True if this
     * took the tap.
     */
    public static boolean tap(ServerPlayer p, ItemStack b) {
        if (!SkyTrees.twinKey(p) || in(p) || !(GaleForm.in(p) || StarForm.in(p))) return false;
        if (!won(b)) { trial(p); return true; }
        S s = st(p);
        long now = p.level().getGameTime();
        if (now < s.ready) {
            p.displayClientMessage(Component.literal("The skies can join again in " + (s.ready - now + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        start(p, b);
        return true;
    }

    public static void start(ServerPlayer p, ItemStack b) {
        ServerLevel sl = p.serverLevel();
        S s = st(p);
        long now = sl.getGameTime();
        if (GaleForm.in(p)) WindFx.endDive(p);
        if (StarForm.in(p)) StarForm.end(p, "The crown joins the wind");
        s.until = now + TIME;
        s.ready = now + CD;
        s.galeUsed = false;
        s.galeTimes = 0;
        s.halo.clear();
        UUID o = haloOwner(p);
        Stars.clear(o);
        for (int i = 0; i < HALO; i++) s.halo.add(Stars.place(sl, o, haloAt(p, i, now), TIME + 40, false, 99));
        if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities(); s.gaveFlight = true; }
        setBoth(b);
        if (p.getMainHandItem().getItem() instanceof com.ironspellgrimoire.item.SkyBladeItem)
            p.getInventory().setItem(p.getInventory().selected, new ItemStack(AddonItemRegistry.TWIN_SKY_BLADE.get()));
        Stars.burst(sl, p.position().add(0, 1.4, 0), 4f);
        FxSend.ring(sl, Fx.WIND, p.position().add(0, 0.1, 0), 0.4f, 5f, 0.08f, 16);
        FxSend.ring(sl, Fx.GOLD, p.position().add(0, 0.2, 0), 0.4f, 4f, 0.08f, 16);
        FxSend.impactFrame(sl, p.position().add(0, 1.4, 0), 4, FxSend.FRAME_GOLD, 30);
        sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.4f);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.2f, 0.8f);
        p.displayClientMessage(Component.literal("TWIN SKY - wind and stars as one").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        sendForm(p, TIME);
    }

    public static void end(ServerPlayer p) {
        S s = STATE.get(p.getUUID());
        if (s == null || s.until == 0) return;
        s.until = 0;
        Stars.clear(haloOwner(p));
        s.halo.clear();
        if (s.gaveFlight && !p.isCreative() && !p.isSpectator()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities(); }
        s.gaveFlight = false;
        p.resetFallDistance();
        ItemStack b = StellarSide.book(p);
        if (b != null) StellarSide.setSide(b, StellarSide.stellar(b));
        if (p.getMainHandItem().is(AddonItemRegistry.TWIN_SKY_BLADE.get()))
            p.getInventory().setItem(p.getInventory().selected, new ItemStack(SkyBlades.sideBlade(p)));
        try { MagicData.getPlayerMagicData(p).setMana(0); } catch (Throwable ignored) {}
        sendForm(p, 0);
        p.displayClientMessage(Component.literal("The skies part - your mana is spent").withStyle(ChatFormatting.GOLD), true);
    }

    public static Vec3 haloAt(ServerPlayer p, int i, long now) {
        double a = -now * 0.06 + i * Math.PI * 2 / HALO;
        return p.position().add(Math.cos(a) * 2.0, 1.6 + Math.sin(a * 3) * 0.3, Math.sin(a) * 2.0);
    }

    /** Both sets of pages on the wheel (the side's own and the other's); set back by StellarSide.setSide. */
    public static void setBoth(ItemStack b) {
        if (b == null || !ISpellContainer.isSpellContainer(b)) return;
        try {
            ISpellContainer c = ISpellContainer.get(b);
            ISpellContainer fresh = ISpellContainer.create(Math.max(c.getMaxSpellCount(), AddonSpellRegistry.WIND_SPELLS.size() + AddonSpellRegistry.STELLAR_SPELLS.size()), c.isSpellWheel(), c.mustEquip());
            for (var ro : AddonSpellRegistry.WIND_SPELLS) fresh.addSpell(ro.get(), 1, true, b);
            for (var ro : AddonSpellRegistry.STELLAR_SPELLS) fresh.addSpell(ro.get(), 1, true, b);
            fresh.save(b);
        } catch (Throwable ignored) {}
    }

    /** The form's look on the client (StarFxClient kind 12: both crowns, the wind mantle and the star mantle). */
    public static void sendForm(ServerPlayer p, int life) {
        var k = new com.ironspellgrimoire.network.FxPacket();
        k.shape = Stars.SHAPE; k.h = 12; k.id = p.getId(); k.life = life; k.c = p.position();
        FxSend.sendNear(p.serverLevel(), p.position(), k);
    }

    // ------------------------------------------------------------------ the pages
    /** A page was cast in Twin Sky (WindSpell). True if it was Heaven's Gale (the page itself doesn't fire). */
    public static boolean cast(ServerPlayer p, String id) {
        if (!in(p)) return false;
        S s = st(p);
        if ((id.equals("spirit_dive") || id.equals("stellar_crown"))) {
            boolean heaven = StarResonance.is(p, StarResonance.HEAVEN);   // Open Heaven: it can fall twice
            if (s.galeUsed && !(heaven && s.galeTimes < 2)) { p.displayClientMessage(Component.literal(heaven ? "Heaven's Gale has fallen twice." : "Heaven's Gale falls once a Twin Sky.").withStyle(ChatFormatting.GRAY), true); return true; }
            s.galeUsed = true;
            s.galeTimes++;
            heavensGale(p);
            return true;
        }
        if (SkyTrees.WIND_PAGES.contains(id) && !StellarCombos.isStar(id)) echo(p);
        return false;
    }

    /** Each halo star throws a star-wind blade (2.8) at the foe nearest your aim, or where you look. */
    public static void echo(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        LivingEntity aim = aimed(p, 24, 30);
        Vec3 to = aim != null ? mid(aim) : p.getEyePosition().add(p.getLookAngle().scale(16));
        List<Stars.Star> h = halo(p);
        for (int i = 0; i < h.size(); i++) {
            Stars.Star s = h.get(i);
            AstaFx.later(2 + i * 2, () -> {
                if (!alive(p)) return;
                FxSend.trail(sl, Fx.WIND, s.pos, to, 0.12f, 6);
                StarPages.lance(p, sl, s.pos, to, ECHO, "spirit_dive");
            });
        }
    }

    public static List<Stars.Star> halo(ServerPlayer p) {
        S s = STATE.get(p.getUUID());
        if (s == null) return List.of();
        List<Stars.Star> out = Stars.of(haloOwner(p));
        s.halo.removeIf(x -> !out.contains(x));
        return s.halo;
    }

    /** The Twin Sky Blade's swing: three star shots (2.5) at foes ahead (the wind arc is SkyBlades'). */
    public static void bladeShots(ServerPlayer p, LivingEntity hit) {
        ServerLevel sl = p.serverLevel();
        List<LivingEntity> near = enemies(sl, p, p.getBoundingBox().inflate(10, 4, 10));
        near.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        if (hit != null) { near.remove(hit); near.add(0, hit); }
        Vec3 hand = p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        int shots = StarResonance.is(p, StarResonance.HEAVEN) ? 5 : 3;   // Open Heaven: five
        for (int i = 0; i < shots; i++) {
            final int ii = i;
            LivingEntity t = near.isEmpty() ? null : near.get(i % near.size());
            Vec3 to = t != null ? mid(t) : p.getEyePosition().add(p.getLookAngle().scale(10)).add(rightOf(p.getLookAngle()).scale((i - 1) * 1.5));
            AstaFx.later(1 + ii * 2, () -> {
                if (!alive(p)) return;
                Stars.shot(sl, hand, to);
                if (t != null && t.isAlive()) AstaFx.damage(p, t, SHOT, "meridian_spike");
            });
        }
    }

    /** Heaven's Gale: 30 star-wind blades fall within 12 blocks over 1.5 s, 6 each; foes are sought first. */
    public static void heavensGale(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Vec3 c = p.position();
        FxSend.impactFrame(sl, c.add(0, 1.4, 0), 6, FxSend.FRAME_GOLD, 40);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.4f, 0.9f);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.4f, 0.6f);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < GALE_BLADES; i++) {
            final int ii = i;
            final double ang = r.nextDouble(Math.PI * 2), rad = Math.sqrt(r.nextDouble()) * GALE_R;
            AstaFx.later(i, () -> {
                if (!alive(p)) return;
                List<LivingEntity> foes = enemies(sl, p, new AABB(c, c).inflate(GALE_R, 6, GALE_R));
                foes.removeIf(t -> hz(t.position().subtract(c)).length() > GALE_R);
                Vec3 at = !foes.isEmpty() && ii % 3 != 2 ? foes.get(ii % foes.size()).position() : c.add(Math.cos(ang) * rad, 0, Math.sin(ang) * rad);
                Vec3 from = at.add(Math.cos(ang) * 4, 12, Math.sin(ang) * 4);
                Stars.lance(sl, from, at.add(0, 0.5, 0));
                FxSend.trail(sl, Fx.WIND, from, at.add(0, 0.5, 0), 0.18f, 8);
                AstaFx.later(3, () -> {
                    FxSend.ring(sl, Fx.WIND, at.add(0, 0.1, 0), 0.2f, 1.8f, 0.05f, 6);
                    for (LivingEntity t : enemies(sl, p, new AABB(at, at).inflate(1.6, 2, 1.6))) if (alive(p)) AstaFx.damage(p, t, GALE_DMG, "spirit_storm");
                });
            });
        }
    }

    // ------------------------------------------------------------------ the rematch
    public static void trial(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        for (var d : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.StarDouble.class, p.getBoundingBox().inflate(48)))
            if (d.getPersistentData().getBoolean(TRIAL) && p.getUUID().equals(d.owner())) {
                p.displayClientMessage(Component.literal("Your Star Double is already here.").withStyle(ChatFormatting.GOLD), true);
                return;
            }
        var m = AddonEntities.STAR_DOUBLE.get().create(sl);
        if (m == null) return;
        Vec3 look = flat(p.getLookAngle());
        Vec3 at = p.position().add(look.scale(7));
        Vec3 g = FxLib.ground(sl, at.add(0, 3, 0), 8);
        if (g != null) at = g;
        m.getPersistentData().putBoolean(TRIAL, true);
        m.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)) + 180, 0);
        m.setOwner(p.getUUID());
        m.setBarName(Component.literal(p.getGameProfile().getName() + "'s Star Double - the Twin Sky trial"));
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(TRIAL_HP);
        m.setHealth(TRIAL_HP);
        sl.addFreshEntity(m);
        Stars.burst(sl, m.position().add(0, 1.4, 0), 3f);
        FxSend.impactFrame(sl, m.position().add(0, 1.5, 0), 4, FxSend.FRAME_GOLD, 30);
        sl.playSound(null, m.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.6f, 0.8f);
        p.displayClientMessage(Component.literal("The skies won't join for you yet - your Star Double comes to see if you can hold both.").withStyle(ChatFormatting.GOLD), true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof com.ironspellgrimoire.entity.StarDouble d) || !d.getPersistentData().getBoolean(TRIAL) || d.owner() == null) return;
        if (!(d.level() instanceof ServerLevel sl)) return;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(d.owner());
        if (p != null) won(p);
    }

    public static void won(ServerPlayer p) {
        ItemStack b = StellarSide.book(p);
        if (b == null) for (ItemStack s : p.getInventory().items) if (StellarSide.isWind(s)) { b = s; break; }
        if (b == null) return;
        b.getOrCreateTag().putBoolean(WON, true);
        Stars.burst(p.serverLevel(), p.position().add(0, 1.4, 0), 3f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.3f);
        p.sendSystemMessage(Component.literal("TWIN SKY").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        p.sendSystemMessage(Component.literal("  In Gale Form or Star Form, turn the book over to join both skies.").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ the ticking
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        S s = STATE.get(p.getUUID());
        if (s != null && s.until != 0) tick(p, s);
    }

    public static void tick(ServerPlayer p, S s) {
        long now = p.level().getGameTime();
        if (now >= s.until) { end(p); return; }
        if (now % 4 == 0) {
            List<Stars.Star> h = halo(p);
            for (int i = 0; i < h.size(); i++) Stars.move(h.get(i), haloAt(p, i, now + 4), 4);
        }
        p.resetFallDistance();
    }

    /** Test hooks. */
    public static void testReset(ServerPlayer p) { if (in(p)) end(p); STATE.remove(p.getUUID()); }
    public static void testTick(ServerPlayer p) { S s = STATE.get(p.getUUID()); if (s != null && s.until != 0) tick(p, s); }
    public static void testEnd(ServerPlayer p) { S s = STATE.get(p.getUUID()); if (s != null) s.until = p.level().getGameTime(); testTick(p); }
    public static boolean galeUsed(ServerPlayer p) { S s = STATE.get(p.getUUID()); return s != null && s.galeUsed; }
    public static Vec3 hz(Vec3 v) { return new Vec3(v.x, 0, v.z); }
}
