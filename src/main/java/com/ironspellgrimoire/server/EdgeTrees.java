package com.ironspellgrimoire.server;

import static com.ironspellgrimoire.server.FxUtil.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The two oldest grimoires' trees at work (the nodes themselves are in server/BookTree: BLACK and DARK).
 * <ul>
 *   <li>The Anti-Magic Edge (Black Grimoire): grows with the harm its pages cut into the world. Its blows leave black
 *       flakes of anti-magic in what they hit (8% more from your pages for 3 s); the Blade, Anti-Magic and Instinct
 *       branches; the G wheel: Sword Call (always), Black Divergence, Null Ward, Black Leap - none of them strikes.</li>
 *   <li>The Night Path (Dark Grimoire): grows with the harm dealt from the dark. What its pages cut stays shrouded for
 *       3 s; the Cuts, Darkness and Senses branches; the G wheel: Dark Cloak (always), Shadow Step, Void Grip, Night
 *       Fall.</li>
 * </ul>
 * The pages' own damage, range, cooldown and mana are untouched - only the nodes you learn add to them. Their hits come
 * through AstaFx.damage (and DashQueue for Piercing Dash): {@link #mult} and {@link #afterHit}. The living particles of
 * both books are FxPacket shape 106 (client/EdgeParticles), sent by {@link #fx}.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class EdgeTrees {
    private EdgeTrees() {}

    static final Set<String> BLACK_PAGES = Set.of("summon_greatsword", "piercing_dash", "zetten", "dweller_slash", "sky_splitter", "anti_magic", "borrowed_slash",
            "instinct_guard", "devil_instinct_guard", "devil_union_release", "devil_anti_magic", "devil_black_divider", "devil_black_hurricane", "devil_zetten",
            "devil_piercing_dash", "devil_sky_splitter", "black_divergence", "falling_cleave");
    static final Set<String> DARK_PAGES = Set.of("black_blade", "dimension_slash", "ki_foresight", "avidya_slash", "death_thrust", "black_cocoon", "black_moon",
            "black_hole", "mana_zone_dimension_slash", "event_horizon");

    static final UUID SLOW = UUID.fromString("ed9e0000-0000-4000-8000-000000000001"), SURGE = UUID.fromString("ed9e0000-0000-4000-8000-000000000002"),
            CLOAK_ARMOR = UUID.fromString("ed9e0000-0000-4000-8000-000000000003"), SLIP = UUID.fromString("ed9e0000-0000-4000-8000-000000000004"),
            SIGHT = UUID.fromString("ed9e0000-0000-4000-8000-000000000005"), NIGHT = UUID.fromString("ed9e0000-0000-4000-8000-000000000006"),
            MOON = UUID.fromString("ed9e0000-0000-4000-8000-000000000007");

    /** Each mage's moment-to-moment state for these two trees. */
    static final class S {
        long breakerUntil, wardUntil, cloakUntil, foreseenUntil, surgeReady, willReady;
        int blows;
        final Map<LivingEntity, Long> prey = new WeakHashMap<>();
    }
    private static final Map<UUID, S> STATE = new HashMap<>();
    static S st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), u -> new S()); }

    /** Flaked (Black) or shrouded (Dark): creature -> until when. */
    private static final Map<LivingEntity, Long> MARKED = new WeakHashMap<>();
    private static boolean inner;

    static int r(ServerPlayer p, String id) { return BookTree.rank(p, id); }
    static boolean marked(LivingEntity t) { Long u = MARKED.get(t); return u != null && u > t.level().getGameTime(); }
    static void mark(LivingEntity t, int ticks) { MARKED.put(t, t.level().getGameTime() + ticks); }
    static boolean big(LivingEntity t) {
        return t instanceof com.ironspellgrimoire.entity.AddonBoss || t.getMaxHealth() >= 150
                || EliteMobs.marked(t) && !t.getPersistentData().getCompound(EliteMobs.TAG).isEmpty();
    }

    // ================================================================== the pages' blows
    /** How much harder this page hits with the tree as it stands (1 when it isn't one of these two books' pages). */
    public static float mult(ServerPlayer p, LivingEntity t, String id) {
        int k = BookTree.kind(p);
        if (k == BookTree.BLACK && BLACK_PAGES.contains(id)) {
            float m = 1f + 0.05f * r(p, "b1");
            if (marked(t)) m *= 1.08f;
            if (r(p, "a4") > 0 && big(t)) m *= 1.15f;
            if (r(p, "i5") > 0) { Long u = st(p).prey.get(t); if (u != null && u > p.level().getGameTime()) m *= 1.15f; }
            if (r(p, "i3") > 0 && id.contains("instinct_guard")) m *= 1.5f;
            if (r(p, "K1") > 0) m *= 1.2f;
            if (r(p, "K2") > 0) m *= 0.9f;
            return m;
        }
        if (k == BookTree.DARK && DARK_PAGES.contains(id)) {
            float m = 1f + 0.05f * r(p, "c1");
            if (marked(t)) m *= r(p, "K2") > 0 ? 1.25f : 1.08f;
            S s = st(p);
            if (r(p, "s3") > 0 && s.foreseenUntil > p.level().getGameTime() && !inner) { m *= 1.3f; s.foreseenUntil = 0; }
            if (r(p, "s5") > 0 && id.equals("black_hole")) m *= 1.2f;
            if (r(p, "K1") > 0) m *= 1.15f;
            if (r(p, "K3") > 0 && id.equals("event_horizon")) m *= 1.25f;
            return m;
        }
        return 1f;
    }

    /** After a page's blow lands: the tree grows, the target is flaked or shrouded, and the learned nodes fire. */
    public static void afterHit(ServerPlayer p, LivingEntity t, String id, float dmg) {
        if (inner) return;
        int k = BookTree.kind(p);
        boolean black = k == BookTree.BLACK && BLACK_PAGES.contains(id), dark = k == BookTree.DARK && DARK_PAGES.contains(id);
        if (!black && !dark) return;
        ServerLevel sl = p.serverLevel();
        BookTree.grow(p, k, Math.max(0.2f, dmg / 6f));
        mark(t, 60);
        Vec3 m = mid(t);
        if (black) {
            fx(sl, 0, m, m.subtract(p.position()).normalize(), Math.max(0.6f, t.getBbHeight() * 0.5f), 4);
            if (r(p, "a2") > 0) { var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p); md.setMana(Math.min((float) p.getAttributeValue(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get()), md.getMana() + 3)); }
            if (r(p, "b4") > 0) {   // Cleave
                LivingEntity o = nearestOther(sl, p, t, 3);
                if (o != null) again(p, o, dmg * 0.35f, id, 0);
            }
            if (r(p, "b2") > 0 && id.endsWith("zetten")) { again(p, t, dmg * 0.4f, id, 8); AstaFx.later(8, () -> { if (t.isAlive()) fx(sl, 4, mid(t).add(0, 0.6, 0), mid(t).add(0, -0.6, 0), 1f, 4); }); }
            if (r(p, "b3") > 0 && id.endsWith("piercing_dash")) { again(p, t, dmg * 0.3f, id, 10); AstaFx.later(10, () -> { if (t.isAlive()) fx(sl, 4, mid(t).add(-0.8, 0, 0), mid(t).add(0.8, 0, 0), 1f, 4); }); }
            if (r(p, "b5") > 0 && id.endsWith("sky_splitter")) { t.setDeltaMovement(t.getDeltaMovement().add(0, 0.75, 0)); t.hurtMarked = true; }
        } else {
            fx(sl, 12, m, Vec3.ZERO, Math.max(0.6f, t.getBbHeight() * 0.5f), 4);
            if (r(p, "c4") > 0) TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, SLOW, "Edge of Night", -0.2, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
            if (r(p, "c2") > 0 && id.equals("dimension_slash")) { again(p, t, dmg * 0.3f, id, 20); AstaFx.later(20, () -> { if (t.isAlive()) fx(sl, 10, mid(t).add(-1, 0.4, 0), mid(t).add(1, -0.4, 0), 1f, 10); }); }
            if (r(p, "c3") > 0 && id.equals("avidya_slash")) again(p, t, dmg * 0.4f, id, 6);
            if (r(p, "c5") > 0 && id.equals("death_thrust")) {   // on through it, into the next one behind
                Vec3 dir = t.position().subtract(p.position()).multiply(1, 0, 1);
                if (dir.lengthSqr() > 1e-4) {
                    dir = dir.normalize();
                    LivingEntity best = null; double bd = 99;
                    for (LivingEntity o : enemies(sl, p, t.getBoundingBox().inflate(4))) {
                        if (o == t) continue;
                        Vec3 to = o.position().subtract(t.position());
                        if (to.dot(dir) <= 0) continue;
                        double d = to.length(); if (d < bd && d <= 4) { bd = d; best = o; }
                    }
                    if (best != null) { fx(sl, 10, m, mid(best), 0.6f, 8); again(p, best, dmg * 0.6f, id, 2); }
                }
            }
            if (r(p, "d4") > 0 && id.equals("black_moon")) {
                t.setDeltaMovement(t.getDeltaMovement().multiply(0.5, 0, 0.5).add(0, -1.2, 0)); t.hurtMarked = true;
                TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, MOON, "Crushing Moon", -0.4, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
                fx(sl, 13, t.position(), Vec3.ZERO, 1.2f, 6);
            }
        }
    }

    /** A follow-up blow from the tree itself (it doesn't set off more follow-ups). */
    private static void again(ServerPlayer p, LivingEntity t, float dmg, String id, int delay) {
        Runnable hit = () -> {
            if (!t.isAlive() || !p.isAlive()) return;
            t.invulnerableTime = 0;
            inner = true;
            try { AstaFx.damage(p, t, dmg, id); } finally { inner = false; }
        };
        if (delay <= 0) hit.run(); else AstaFx.later(delay, hit);
    }

    private static LivingEntity nearestOther(ServerLevel sl, ServerPlayer p, LivingEntity t, double r) {
        LivingEntity best = null; double bd = r * r;
        for (LivingEntity o : enemies(sl, p, t.getBoundingBox().inflate(r))) {
            if (o == t) continue;
            double d = o.distanceToSqr(t); if (d < bd) { bd = d; best = o; }
        }
        return best;
    }

    /** Devil's Debt: ticks more of Devil Union. */
    public static int unionBonus(ServerPlayer p) { return BookTree.kind(p) == BookTree.BLACK && r(p, "K3") > 0 ? 200 : 0; }

    // ================================================================== casting
    @SubscribeEvent
    public static void onCast(io.redspace.ironsspellbooks.api.events.SpellOnCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int k = BookTree.kind(p);
        if (k != BookTree.BLACK && k != BookTree.DARK) return;
        String id = e.getSpellId();
        if (id == null) return;
        id = id.substring(id.indexOf(':') + 1);
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        Vec3 look = p.getLookAngle(), eye = p.getEyePosition(), flat = look.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.multiply(1, 0, 1).normalize();
        if (k == BookTree.BLACK) {
            switch (id) {
                case "ki_sense" -> {
                    int rk = r(p, "i1");
                    if (rk > 0) { final int range = 32 + 8 * rk, ticks = (12 + 4 * rk) * 20; AstaFx.later(1, () -> AstaFx.kiSense(p, range, ticks)); }
                    int ticks = (12 + 4 * rk) * 20;
                    for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32 + 8 * rk), x -> x != p && x.isAlive())) s.prey.put(t, now + ticks);
                }
                case "anti_magic", "devil_anti_magic" -> {
                    fx(sl, 3, p.position().add(0, 1, 0), Vec3.ZERO, 2.5f, 20);
                    if (r(p, "a3") > 0) s.breakerUntil = now + 80;
                    if (r(p, "a5") > 0) {
                        fx(sl, 1, p.position(), Vec3.ZERO, 4f, 4);
                        for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(4))) again(p, t, 6f, "anti_magic", 2);
                    }
                }
                case "piercing_dash", "devil_piercing_dash" -> fx(sl, 2, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(flat.scale(10)), 1f, 12);
                case "zetten", "devil_zetten", "sky_splitter", "devil_sky_splitter" -> { Vec3 at = p.position().add(flat.scale(3)); AstaFx.later(6, () -> fx(sl, 1, at, flat, 2.2f, 4)); }
                case "dweller_slash", "borrowed_slash", "summon_greatsword" -> fx(sl, 4, eye.add(flat.scale(1.5)).add(rightOf(flat).scale(1.2)).add(0, 0.6, 0), eye.add(flat.scale(1.5)).subtract(rightOf(flat).scale(1.2)).add(0, -0.6, 0), 1f, 6);
                default -> {}
            }
        } else {
            switch (id) {
                case "black_blade", "dimension_slash", "avidya_slash", "mana_zone_dimension_slash" -> {
                    Vec3 c = eye.add(flat.scale(2)), side = rightOf(flat).scale(id.equals("dimension_slash") || id.equals("mana_zone_dimension_slash") ? 3 : 1.6);
                    fx(sl, 10, c.add(side).add(0, 0.5, 0), c.subtract(side).add(0, -0.5, 0), 1f, 26);
                }
                case "black_cocoon" -> {
                    fx(sl, 11, p.position(), Vec3.ZERO, 1.2f, 60, p.getId());
                    if (r(p, "d2") > 0) AstaFx.later(10, () -> { if (p.isAlive()) p.heal(4f); });
                }
                case "ki_foresight" -> {
                    int rk = r(p, "s1");
                    if (rk > 0) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SIGHT, "Dark Sight", 0.1 * rk, AttributeModifier.Operation.MULTIPLY_TOTAL, 100);
                    if (r(p, "s3") > 0) s.foreseenUntil = now + 120;
                    fx(sl, 11, p.position(), Vec3.ZERO, 0.8f, 30, p.getId());
                }
                case "black_hole" -> fx(sl, 14, p.position().add(flat.scale(8)).add(0, 1.5, 0), Vec3.ZERO, 4f, 60);
                case "black_moon", "event_horizon" -> fx(sl, 13, p.position().add(flat.scale(6)), Vec3.ZERO, 3f, 30);
                case "death_thrust" -> fx(sl, 10, eye.add(0, -0.3, 0), eye.add(0, -0.3, 0).add(flat.scale(6)), 0.6f, 16);
                default -> {}
            }
        }
    }

    // ================================================================== blows on you, and yours with a weapon
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        // your weapon, cloaked in darkness
        if (e.getSource().getEntity() instanceof ServerPlayer p && BookTree.melee(e.getSource()) && e.getEntity() != p
                && BookTree.kind(p) == BookTree.DARK && st(p).cloakUntil > p.level().getGameTime()) {
            e.setAmount(e.getAmount() + 3f);
            mark(e.getEntity(), 60);
            fx(p.serverLevel(), 12, mid(e.getEntity()), Vec3.ZERO, 0.7f, 4);
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int k = BookTree.kind(p);
        if (k != BookTree.BLACK && k != BookTree.DARK) return;
        long now = p.level().getGameTime();
        S s = st(p);
        boolean spell = e.getSource() instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource;
        LivingEntity by = e.getSource().getEntity() instanceof LivingEntity l ? l : null;
        float a = e.getAmount();
        if (k == BookTree.BLACK) {
            if (spell) a *= 1f - 0.04f * r(p, "a1");
            if (spell && s.wardUntil > now) a *= 0.5f;
            if (r(p, "K1") > 0) a *= 1.1f;
            if (r(p, "K2") > 0 && by != null && BookTree.melee(e.getSource())) a *= 0.85f;
            if (r(p, "i2") > 0 && AstaFx.holdsAntiMagicSword(p) && by != null && ++s.blows % 4 == 0) { a *= 0.5f; fx(p.serverLevel(), 3, mid(p), Vec3.ZERO, 0.8f, 6); }
        } else {
            if (r(p, "d3") > 0 && by != null && marked(by)) a *= 0.9f;
            if (r(p, "K4") > 0 && DarkFx.inZone(p)) a *= 0.8f;
            if (r(p, "s4") > 0 && by != null && BookTree.melee(e.getSource()) && p.getRandom().nextInt(10) == 0) {
                e.setCanceled(true);
                fx(p.serverLevel(), 11, p.position(), Vec3.ZERO, 0.7f, 10, p.getId());
                p.displayClientMessage(Component.literal("Missed - lost in the dark").withStyle(ChatFormatting.DARK_PURPLE), true);
                return;
            }
            if (r(p, "s2") > 0 && by != null) TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SLIP, "Slip Away", 0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 40);
        }
        e.setAmount(a);
    }

    /** Unbroken Will: the killing blow leaves you at 1 health, once every 2 minutes. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() < p.getHealth() || BookTree.kind(p) != BookTree.BLACK || r(p, "K4") <= 0) return;
        S s = st(p);
        long now = p.level().getGameTime();
        if (now < s.willReady) return;
        s.willReady = now + 2400;
        e.setAmount(Math.max(0f, p.getHealth() - 1f));
        fx(p.serverLevel(), 3, mid(p), Vec3.ZERO, 2f, 20);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
        p.displayClientMessage(Component.literal("Unbroken Will - you don't fall").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
    }

    /** Night Feeds: a shrouded foe falls - 15 mana. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || BookTree.kind(p) != BookTree.DARK || r(p, "d5") <= 0 || !marked(e.getEntity())) return;
        var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
        md.setMana(Math.min((float) p.getAttributeValue(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get()), md.getMana() + 15));
        fx(p.serverLevel(), 14, mid(e.getEntity()), Vec3.ZERO, 1f, 14);
    }

    // ================================================================== the tick: wards, armour, the surge
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        int k = BookTree.kind(p);
        if (k != BookTree.BLACK && k != BookTree.DARK) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        if (k == BookTree.BLACK) {
            boolean ward = s.wardUntil > now, breaker = s.breakerUntil > now;
            if (ward || breaker) {   // projectiles reaching you crumble to ash
                for (Projectile pr : sl.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(2.5), x -> x.getOwner() != p && x.isAlive())) {
                    if (!ward && !(pr instanceof io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile)) continue;
                    fx(sl, 3, pr.position(), Vec3.ZERO, 0.6f, 8);
                    pr.discard();
                }
                if (ward && now % 4 == 0) fx(sl, 0, mid(p), Vec3.ZERO, 1.2f, 4);
            }
            if (r(p, "i4") > 0 && now >= s.surgeReady && p.getHealth() < p.getMaxHealth() * 0.3f) {
                s.surgeReady = now + 600;
                TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SURGE, "Last Breath of Ki", 0.25, AttributeModifier.Operation.MULTIPLY_TOTAL, 100);
                fx(sl, 3, mid(p), Vec3.ZERO, 1.5f, 10);
                p.displayClientMessage(Component.literal("Your ki surges").withStyle(ChatFormatting.RED), true);
            }
        } else if (now % 20 == 0) {   // Thick Cloak (and the Dark Swordsman's price)
            double armor = 2.0 * r(p, "d1") - (r(p, "K1") > 0 ? 2 : 0);
            if (armor != 0) TimedModifiers.apply(p, Attributes.ARMOR, CLOAK_ARMOR, "Thick Cloak", armor, AttributeModifier.Operation.ADDITION, 30);
            if (s.cloakUntil > now) fx(sl, 11, p.position(), Vec3.ZERO, 0.5f, 22, p.getId());
        }
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { STATE.remove(e.getEntity().getUUID()); }

    // ================================================================== the G wheel
    public static boolean wheel(ServerPlayer p, int k, int slot) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        S s = st(p);
        Vec3 look = p.getLookAngle(), flat = look.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.multiply(1, 0, 1).normalize();
        if (k == BookTree.BLACK) {
            switch (slot) {
                case 0 -> {   // Sword Call: the same as the Summon Greatsword page, from the wheel
                    if (SummonQueue.isPending(p)) return false;
                    var slayer = AddonItemRegistry.DEMON_SLAYER_SWORD.get();
                    var dweller = AddonItemRegistry.DEMON_DWELLER_SWORD.get();
                    var m = p.getMainHandItem(); var o = p.getOffhandItem();
                    if (m.is(slayer) && o.is(dweller) || m.is(dweller) && o.is(slayer)) SummonQueue.swap(p, AstaFx.inDevilUnion(p));
                    else if (m.isEmpty()) SummonQueue.start(p, false);
                    else if (m.is(slayer) && o.isEmpty()) SummonQueue.start(p, true);
                    else { p.displayClientMessage(Component.literal("Free your hands to call the swords.").withStyle(ChatFormatting.GRAY), true); return false; }
                    fx(sl, 0, p.getEyePosition().add(flat.scale(0.8)), Vec3.ZERO, 1f, 6);
                    return true;
                }
                case 1 -> {   // Black Divergence: a straight dash, straight through foes (utility - it cuts nothing)
                    Vec3 from = p.position(), want = from.add(flat.scale(8));
                    var hit = sl.clip(new ClipContext(from.add(0, 0.5, 0), want.add(0, 0.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                    Vec3 to = hit.getType() == HitResult.Type.MISS ? want : hit.getLocation().subtract(flat.scale(0.6)).add(0, -0.5, 0);
                    p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
                    p.resetFallDistance();
                    fx(sl, 2, from.add(0, 1, 0), to.add(0, 1, 0), 1.2f, 14);
                    FxSend.beam(sl, Fx.CRIMSON, from.add(0, 1, 0), to.add(0, 1, 0), 0.2f, 6);
                    sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.6f);
                    return true;
                }
                case 2 -> {   // Null Ward
                    s.wardUntil = now + 60;
                    fx(sl, 3, mid(p), Vec3.ZERO, 2f, 20);
                    sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
                    return true;
                }
                default -> {   // Black Leap: up high, and down without a scratch - foes where you land thrown back (no harm)
                    p.setDeltaMovement(flat.scale(0.6).add(0, 1.35, 0)); p.hurtMarked = true;
                    sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.6f);
                    fx(sl, 2, p.position().add(0, 1, 0), p.position().add(0, 4, 0), 0.8f, 10);
                    final boolean[] landed = {false};
                    for (int t = 4; t <= 80; t++) AstaFx.later(t, () -> {
                        if (landed[0] || !p.isAlive()) return;
                        p.resetFallDistance();
                        if (!p.onGround()) return;
                        landed[0] = true;
                        Vec3 at = p.position();
                        for (LivingEntity e : enemies(sl, p, p.getBoundingBox().inflate(4, 2, 4))) {
                            Vec3 d = e.position().subtract(at).multiply(1, 0, 1);
                            if (d.lengthSqr() > 1e-4) Kit.push(e, d.normalize(), 1.2, 0.35);
                        }
                        fx(sl, 1, at, flat, 4f, 4);
                        FxSend.shake(sl, at, 0.4f, 6, 16);
                        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5f, 0.9f);
                    });
                    return true;
                }
            }
        }
        switch (slot) {
            case 0 -> {   // Dark Cloak
                s.cloakUntil = now + 200;
                fx(sl, 11, p.position(), Vec3.ZERO, 1f, 30, p.getId());
                sl.playSound(null, p.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.4f, 1.6f);
                return true;
            }
            case 1 -> {   // Shadow Step
                Vec3 from = p.position(), want = from.add(flat.scale(6));
                var hit = sl.clip(new ClipContext(p.getEyePosition(), want.add(0, p.getEyeHeight(), 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 to = hit.getType() == HitResult.Type.MISS ? want : hit.getLocation().subtract(flat.scale(0.6)).subtract(0, p.getEyeHeight(), 0);
                if (!sl.noCollision(p, p.getBoundingBox().move(to.subtract(from)))) { p.displayClientMessage(Component.literal("No room in the dark there.").withStyle(ChatFormatting.GRAY), true); return false; }
                fx(sl, 11, from, Vec3.ZERO, 1f, 16);
                p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
                p.resetFallDistance();
                fx(sl, 11, to, Vec3.ZERO, 1f, 16);
                sl.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.5f);
                return true;
            }
            case 2 -> {   // Void Grip
                fx(sl, 14, mid(p), Vec3.ZERO, 6f, 20);
                for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(8))) {
                    Vec3 d = p.position().subtract(t.position()).multiply(1, 0, 1);
                    if (d.lengthSqr() > 1e-4) Kit.push(t, d.normalize(), Math.min(1.4, d.length() * 0.2), 0.2);
                    mark(t, 60);
                }
                sl.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.6f, 1.3f);
                return true;
            }
            default -> {   // Night Fall
                fx(sl, 13, p.position(), Vec3.ZERO, 6f, 80);
                for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(6))) {
                    mark(t, 80);
                    TimedModifiers.apply(t, Attributes.MOVEMENT_SPEED, NIGHT, "Night Fall", -0.4, AttributeModifier.Operation.MULTIPLY_TOTAL, 80);
                }
                sl.playSound(null, p.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.5f, 0.5f);
                return true;
            }
        }
    }

    /** What the wheel's middle shows: Black {swords in hand 0-2, ward ticks}; Dark {cloak ticks}. */
    public static int[] extra(ServerPlayer p, int k) {
        long now = p.level().getGameTime();
        S s = st(p);
        if (k == BookTree.BLACK) {
            int sw = (p.getMainHandItem().is(AddonItemRegistry.DEMON_SLAYER_SWORD.get()) || p.getMainHandItem().is(AddonItemRegistry.DEMON_DWELLER_SWORD.get()) ? 1 : 0)
                    + (p.getOffhandItem().is(AddonItemRegistry.DEMON_SLAYER_SWORD.get()) || p.getOffhandItem().is(AddonItemRegistry.DEMON_DWELLER_SWORD.get()) ? 1 : 0);
            return new int[]{sw, (int) Math.max(0, s.wardUntil - now)};
        }
        return new int[]{(int) Math.max(0, s.cloakUntil - now)};
    }

    // ================================================================== the living particles (client/EdgeParticles)
    /** kind (0 anti-magic flakes, 1 heavy slam, 2 dash trail, 3 magic burning to ash, 4 a line of black flakes;
     *  10 a dark tear, 11 smoke wrapped round a body, 12 a void burst, 13 the dark pressing down, 14 a pull inward). */
    static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life) { fx(sl, kind, c, u, r, life, -1); }

    static void fx(ServerLevel sl, int kind, Vec3 c, Vec3 u, float r, int life, int follow) {
        FxPacket q = new FxPacket();
        q.shape = 106; q.h = kind; q.c = c; q.u = u; q.r = r; q.life = life;
        q.v = new Vec3(follow, 0, 0);
        FxSend.sendNear(sl, c, q);
    }

    /** Test hooks. */
    public static boolean testMarked(LivingEntity t) { return marked(t); }
    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
}
