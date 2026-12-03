package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The six Star pages of the Wind Grimoire's Stellar Half. Stars (server/Stars) are placed by Star Seed and Fixed Star
 * and used by the rest; a mage can have 6 out (the Gale Road's Stellar nodes raise it to 8), each lasting 20 s.
 * <ol>
 *   <li>Star Seed - three stars thrown to where you look; each shoots a dart (2.5) at a foe within 8 every 2 s.</li>
 *   <li>Fixed Star - one great star above you for 30 s; shoots (4) at the nearest foe within 10 every 2 s.</li>
 *   <li>Star Lance - every star fires a piercing lance (5) at your target at once; the stars stay.</li>
 *   <li>Linked Sky - lines join your stars for 8 s; foes touching a line take 3 every half second; you take 20% less.</li>
 *   <li>Star Step - step to the star nearest where you look, however far.</li>
 *   <li>Collapse Point - every star falls to one point and bursts (6 blocks): 8, and 7 more a star.</li>
 * </ol>
 * The numbers above are at base spell power; each page's power (AddonSpellRegistry) carries the mage's spell power.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StarPages {
    private StarPages() {}

    public static final int MAX = 6, LIFE = 400, FIXED_LIFE = 600, SHOT_EVERY = 40, LINK_TIME = 160;
    public static final double SEED_REACH = 8, FIXED_REACH = 10, COLLAPSE_R = 6;
    /** Linked Sky: player -> {until, every-half-second damage x100}. */
    private static final Map<UUID, long[]> LINKED = new HashMap<>();

    /** How many stars this mage may have out (the Gale Road's Stellar nodes add to it: SkyTrees). */
    public static int max(ServerPlayer p) { return MAX + SkyTrees.extraStars(p); }
    /** How long their stars last. */
    public static int life(ServerPlayer p) { return LIFE + SkyTrees.extraStarLife(p); }

    public static Vec3 aimPoint(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        LivingEntity t = aimed(p, reach, 6);
        if (t != null) return mid(t);
        return clip(p.serverLevel(), p, eye, eye.add(p.getLookAngle().scale(reach)));
    }

    public static LivingEntity nearestFoe(ServerPlayer p, Vec3 at, double r) {
        LivingEntity best = null;
        double bd = r * r;
        for (LivingEntity e : enemies(p.serverLevel(), p, new AABB(at, at).inflate(r))) {
            double d = mid(e).distanceToSqr(at);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    // ================================================================== 1. Star Seed
    public static void starSeed(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 aim = aimPoint(p, 20), hand = p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(0, -0.3, 0);
        float dart = power * 0.5f;
        boolean primed = StellarCombos.flipCombo(p);   // a Gale page, a flip, and this within 2 s: they fire at once
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI * 2 / 3 + r.nextDouble(-0.4, 0.4);
            Vec3 at = aim.add(Math.cos(a) * 2.4, 1.6 + r.nextDouble(0, 1.2), Math.sin(a) * 2.4);
            int tt = 4 + i * 2;
            AstaFx.later(tt, () -> {
                if (!alive(p)) return;
                Stars.shot(sl, hand, at);
                Stars.Star s = Stars.place(sl, p.getUUID(), at, life(p), false, max(p));
                s.power = dart;
                s.boost = primed;   // their first shot x1.5, at once
                s.nextShot = sl.getGameTime() + (primed ? 0 : SHOT_EVERY);
            });
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4f, 1.5f);
    }

    // ================================================================== 2. Fixed Star
    public static void fixedStar(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 at = p.position().add(0, 3.4, 0);
        Stars.Star s = Stars.place(sl, p.getUUID(), at, FIXED_LIFE, true, max(p));
        s.power = power;
        s.nextShot = sl.getGameTime() + 20;
        Stars.burst(sl, at, 1.6f);
        FxSend.ring(sl, Fx.GOLD, p.position().add(0, 0.1, 0), 0.3f, 2.4f, 0.06f, 14);
        sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.6f);
    }

    // ================================================================== 3. Star Lance
    public static void starLance(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        List<Stars.Star> stars = new ArrayList<>(Stars.of(p.getUUID()));
        if (stars.isEmpty()) { none(p); return; }
        Vec3 aim = aimPoint(p, 40);
        float dmg = power;
        boolean pole = SkyTrees.poleStar(p), meteor = SkyTrees.meteorShower(p);
        for (Stars.Star s : stars) {
            lance(p, sl, s.pos, aim, dmg, "star_lance", meteor);
            if (s.big && pole) for (int k = -1; k <= 1; k += 2) lance(p, sl, s.pos, aim.add(rightOf(aim.subtract(s.pos).normalize()).scale(k * 1.2)), dmg, "star_lance", meteor);   // Pole Star
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.3f, 1.6f);
    }

    /** One lance from a star through the aim point and on (it pierces): each foe on the line is hit once. */
    public static void lance(ServerPlayer p, ServerLevel sl, Vec3 from, Vec3 aim, float dmg, String id) { lance(p, sl, from, aim, dmg, id, false); }

    public static void lance(ServerPlayer p, ServerLevel sl, Vec3 from, Vec3 aim, float dmg, String id, boolean split) {
        Vec3 dir = aim.subtract(from);
        if (dir.lengthSqr() < 1e-4) dir = p.getLookAngle();
        dir = dir.normalize();
        Vec3 to = clip(sl, p, from, from.add(dir.scale(Math.max(8, from.distanceTo(aim) + 6))));
        Stars.lance(sl, from, to);
        Set<UUID> hit = new HashSet<>();
        List<LivingEntity> on = new ArrayList<>();
        for (LivingEntity t : enemies(sl, p, new AABB(from, to).inflate(1.2))) {
            if (closestOnSegment(from, to, mid(t)).distanceTo(mid(t)) > 0.9 + t.getBbWidth() * 0.5 || !hit.add(t.getUUID())) continue;
            on.add(t);
            int when = (int) (from.distanceTo(mid(t)) / 3.5);
            AstaFx.later(when, () -> { if (t.isAlive() && alive(p)) AstaFx.damage(p, t, dmg, id); });
        }
        if (split && !on.isEmpty()) {   // Meteor Shower: where it first strikes it splits in two, each at 40%
            on.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(from)));
            LivingEntity first = on.get(0);
            Vec3 at = mid(first), d = dir, rt = rightOf(d);
            int when = (int) (from.distanceTo(at) / 3.5);
            AstaFx.later(when, () -> {
                if (!alive(p)) return;
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 aim2 = at.add(d.scale(6)).add(rt.scale(k * 3.0));
                    lanceFrom(p, sl, at, aim2, dmg * 0.4f, id, first);
                }
            });
        }
    }

    /** A half-lance thrown off a Meteor Shower split: it skips the foe it split on. */
    public static void lanceFrom(ServerPlayer p, ServerLevel sl, Vec3 from, Vec3 aim, float dmg, String id, LivingEntity skip) {
        Vec3 dir = aim.subtract(from).normalize();
        Vec3 to = clip(sl, p, from, from.add(dir.scale(8)));
        Stars.lance(sl, from, to);
        for (LivingEntity t : enemies(sl, p, new AABB(from, to).inflate(1.2))) {
            if (t == skip || closestOnSegment(from, to, mid(t)).distanceTo(mid(t)) > 0.9 + t.getBbWidth() * 0.5) continue;
            AstaFx.later(1, () -> { if (t.isAlive() && alive(p)) AstaFx.damage(p, t, dmg, id); });
        }
    }

    // ================================================================== 4. Linked Sky
    public static void linkedSky(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        List<Stars.Star> stars = Stars.of(p.getUUID());
        if (stars.size() < 2) { p.displayClientMessage(Component.literal("Linked Sky needs two stars out.").withStyle(ChatFormatting.GOLD), true); return; }
        long now = sl.getGameTime();
        LINKED.put(p.getUUID(), new long[]{now + LINK_TIME, (long) (power * 0.5f * 100)});
        for (Vec3[] seg : links(stars)) Stars.line(sl, seg[0], seg[1], 0.05f, LINK_TIME);
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 1.3f);
    }

    /** The constellation's lines: each star to the next, closed into a ring when there are three or more. */
    public static List<Vec3[]> links(List<Stars.Star> stars) {
        List<Vec3[]> out = new ArrayList<>();
        for (int i = 0; i + 1 < stars.size(); i++) out.add(new Vec3[]{stars.get(i).pos, stars.get(i + 1).pos});
        if (stars.size() >= 3) out.add(new Vec3[]{stars.get(stars.size() - 1).pos, stars.get(0).pos});
        return out;
    }

    public static boolean linked(ServerPlayer p) {
        long[] l = LINKED.get(p.getUUID());
        return l != null && p.level().getGameTime() < l[0];
    }

    /** While Linked Sky shines its mage takes 20% less damage (no status effect: checked here). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && linked(p)) e.setAmount(e.getAmount() * 0.8f);
    }

    // ================================================================== 5. Star Step
    public static void starStep(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Stars.Star s = nearestToAim(p);
        if (s == null) { none(p); return; }
        Vec3 to = SpaceFx.safe(sl, s.pos.add(0, -1.0, 0), p);
        if (to == null) to = s.pos;
        Vec3 from = p.position();
        Stars.step(sl, from, to);
        p.teleportTo(sl, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        Stars.burst(sl, to.add(0, 1, 0), 1.0f);
        sl.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.7f);
        SkyBlades.stepped(p);
        if (SkyTrees.swiftStep(p) && !StarForm.in(p)) AstaFx.later(1, () -> {   // Swift Step: 2.5 s, 8 mana (7 of its 15 back)
            try {
                var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                md.getPlayerCooldowns().addCooldown(com.ironspellgrimoire.registry.AddonSpellRegistry.STAR_STEP.get(), 50);
                md.getPlayerCooldowns().syncToPlayer(p);
                float max = (float) p.getAttributeValue(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get());
                md.setMana(Math.min(max, md.getMana() + 7));
            } catch (Throwable ignored) {}
        });
    }

    /** The star closest to where you look (smallest angle; any distance). */
    public static Stars.Star nearestToAim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Stars.Star best = null;
        double bd = -2;
        for (Stars.Star s : Stars.of(p.getUUID())) {
            Vec3 d = s.pos.subtract(eye);
            if (d.lengthSqr() < 1e-4) continue;
            double dot = d.normalize().dot(look);
            if (dot > bd) { bd = dot; best = s; }
        }
        return best;
    }

    // ================================================================== 6. Collapse Point
    public static void collapsePoint(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        Vec3 at = aimPoint(p, 24);
        List<Stars.Star> stars = new ArrayList<>(Stars.of(p.getUUID()));
        int n = 0;
        boolean pole = SkyTrees.poleStar(p);
        for (Stars.Star s : stars) n += s.big && pole ? 3 : 1;   // Pole Star: a Fixed Star weighs three
        float dmg = collapseDamage(power, n, SkyTrees.collapseBonus(p));
        final int count = n;
        for (Stars.Star s : stars) Stars.move(s, at, 14);
        ZenonAI.warnCircle(sl, at, (float) COLLAPSE_R, 14);
        AstaFx.later(14, () -> {
            for (Stars.Star s : stars) Stars.remove(p.getUUID(), s);
            if (!alive(p)) return;
            Stars.burst(sl, at, 2.0f + count * 0.5f);
            FxSend.shake(sl, at, 0.5f + count * 0.08f, 8, 24);
            for (LivingEntity t : enemies(sl, p, new AABB(at, at).inflate(COLLAPSE_R))) if (mid(t).distanceTo(at) <= COLLAPSE_R + t.getBbWidth() * 0.5) AstaFx.damage(p, t, dmg, "collapse_point");
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2f, 1.6f);
        });
    }

    /** 8 + 7 a star at base power (power 8); the Gale Road's Deep Collapse adds to each star. */
    public static float collapseDamage(float power, int stars, float perStarBonus) {
        return power + stars * (power * 0.875f + perStarBonus);
    }

    public static void none(ServerPlayer p) { p.displayClientMessage(Component.literal("No stars are out.").withStyle(ChatFormatting.GOLD), true); }

    // ================================================================== the stars at work: shots, Linked Sky's lines
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Stars.Star> stars = Stars.of(p.getUUID());
            if (stars.isEmpty()) continue;
            ServerLevel sl = p.serverLevel();
            long now = sl.getGameTime();
            for (Stars.Star s : stars) {
                if (s.level() != sl || now < s.nextShot) continue;
                s.nextShot = now + SHOT_EVERY;
                LivingEntity t = nearestFoe(p, s.pos, s.big ? FIXED_REACH : SEED_REACH);
                if (t == null) continue;
                float dmg = s.power * (s.boost ? 1.5f : 1f);
                s.boost = false;
                Vec3 aim = mid(t);
                Stars.shot(sl, s.pos, aim);
                final String id = s.big ? "fixed_star" : "star_seed";
                AstaFx.later(5, () -> { if (t.isAlive() && alive(p)) AstaFx.damage(p, t, dmg, id); });
            }
            long[] l = LINKED.get(p.getUUID());
            if (l != null && now < l[0] && now % 10 == 0) {   // Linked Sky: whatever touches a line
                float dmg = l[1] / 100f;
                Set<UUID> hit = new HashSet<>();
                for (Vec3[] seg : links(stars)) {
                    for (LivingEntity t : enemies(sl, p, new AABB(seg[0], seg[1]).inflate(1.0))) {
                        if (closestOnSegment(seg[0], seg[1], mid(t)).distanceTo(mid(t)) > 0.7 + t.getBbWidth() * 0.5 || !hit.add(t.getUUID())) continue;
                        AstaFx.damage(p, t, dmg, "linked_sky");
                    }
                }
            }
        }
    }

    /** Test hooks. */
    public static void testClear(ServerPlayer p) { Stars.clear(p.getUUID()); LINKED.remove(p.getUUID()); }
}
