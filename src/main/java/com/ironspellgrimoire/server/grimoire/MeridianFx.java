package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.progression.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.entity.AddonBoss;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.network.MeridianPackets;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import io.redspace.ironsspellbooks.api.util.Utils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * The Meridian Grimoire: power that follows the sun (every name, look and line here is original).
 * <ul>
 *   <li><b>The Sun Meter</b> - 0 at night, climbing through the morning, 100% at noon, falling through the afternoon.
 *       Open sky for full strength (under a roof: half), rain and thunder dim it; the Nether is a dim false sun, the
 *       End has none. Fighting in daylight climbs it further, up to +25% (5% a second).</li>
 *   <li><b>Day pages</b> (work while the meter is 10%+): Hearth Star (a small sun that goes where you look),
 *       Haughty Flare (the star overheats and bursts), Call Dayreaver (the great sun-axe in your hands - its blows
 *       scale with the sun, burn while it's up, and cleave in Zenith), Noonwave (a cone of heat that throws foes back).</li>
 *   <li><b>Night pages</b> (work while the sun is at half or lower): Lamplight (a small lamp-bolt), Warm Hands (a heal
 *       for you and the most hurt friend near), Last Coal (a shield that grows while you stand still). Each night cast
 *       banks heat; at dawn the bank becomes a head start on the meter.</li>
 *   <li><b>Unbowed</b> (Pride, 0-10): holding your ground in a fight builds it, running away loses it. Each stack +3%
 *       damage (and +2% more against bosses and rivals).</li>
 *   <li><b>Heat</b>: fire can't hurt you while the meter is at half or more.</li>
 *   <li><b>Zenith Unbound</b>: around noon (and under open sky), 60 s at the peak - you grow to full size, your blows
 *       land far harder, blows on you land half as hard, the Hearth Star is at its largest and Dayreaver cleaves.
 *       <b>Borrowed Noon</b>: once a day, at any hour, the same for 30 s and stronger still - for 30% of your max
 *       health, for 10 minutes.</li>
 *   <li>Mastery: 2 Dawnbreak (+30% power at dawn and dusk), 3 Sunstride (faster sprinting in daylight), 4 Eclipse
 *       Guard (the night's bank also shields you), 5 Unclouded (no roof or weather penalty).</li>
 *   <li>A voice: humble by night, proud by day.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class MeridianFx {
    private MeridianFx() {}

    public static final int SUN = Fx.GOLD, WHITE = Fx.SILVER, HEAT = Fx.FIRE, EMBER = Fx.FIRE;

    // ------------------------------------------------------------------ the look (client/MeridianFxClient, FxPacket shape 99)
    public static com.ironspellgrimoire.network.FxPacket fx(int kind, Vec3 c, int life) {
        com.ironspellgrimoire.network.FxPacket p = new com.ironspellgrimoire.network.FxPacket();
        p.shape = 99; p.id = FxSend.nextId(); p.h = kind; p.c = c; p.life = life; p.v = new Vec3(-1, 0, 0); p.a1 = (float) (Math.random() * 6.28);
        return p;
    }
    public static com.ironspellgrimoire.network.FxPacket on(int kind, LivingEntity e, int life) { com.ironspellgrimoire.network.FxPacket p = fx(kind, e.position(), life); p.v = new Vec3(e.getId(), 0, 0); return p; }
    public static void send(ServerLevel sl, com.ironspellgrimoire.network.FxPacket p) { FxSend.sendNear(sl, p.c, p); }
    /** A sun-flare where a blow lands (HitFx). */
    public static void hitFlare(ServerLevel sl, Vec3 at, float size) { var p = fx(9, at, 8); p.r = size; send(sl, p); }
    public static final UUID ZENITH_DMG = UUID.fromString("7a1e0000-0000-4000-8000-0000000000d1"), BORROW_HP = UUID.fromString("7a1e0000-0000-4000-8000-0000000000d2"),
            STRIDE = UUID.fromString("7a1e0000-0000-4000-8000-0000000000d3");
    public static final int ZENITH_TICKS = 1200, BORROW_TICKS = 600, BORROW_COST_TICKS = 12000;

    public static final class State {
        public float climb, banked;
        public int pride, prideTick;
        public long lastCombat = -1000, zenithUntil, borrowDay = -1, coalUntil, starUntil, lastVoice = -10000;
        public boolean borrowed, wasDay, init;
        public int pages = -1;   // which pages the book holds: 0 day, 1 night (-1 not yet set)
        public int eclipse = -1;   // Turn the Page (server/SkyTrees): the pages it forces, 0 day or 1 night (-1 none)
        public long eclipseUntil, glowUntil;
        public double lastDist = -1;
        public Vec3 star, starDir = Vec3.ZERO;
        public float starSize;
    }
    public static final Map<UUID, State> S = new HashMap<>();
    public static State st(Player p) { return S.computeIfAbsent(p.getUUID(), k -> new State()); }

    // ================================================================== the book and the sun
    public static ItemStack book(Player p) { return Utils.getPlayerSpellbookStack(p); }
    public static boolean has(Player p) { ItemStack b = book(p); return b != null && b.is(AddonItemRegistry.MERIDIAN_GRIMOIRE.get()); }
    public static int level(Player p) { ItemStack b = book(p); return b == null ? 0 : GrimoireMastery.level(b); }

    /** The sun's height for a time of day: 0 from dusk to dawn, 1 at noon (day time 6000). */
    public static float sunAt(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t < 12000 ? (float) Math.sin(Math.PI * t / 12000.0) : 0f;
    }

    public static float sun(Level l) { return sunAt(l.getDayTime()); }

    /** The sun's strength where you stand: its height, the sky above you, the weather, the world. */
    public static float base(Player p) {
        Level l = p.level();
        if (l.dimension() == Level.NETHER) return 0.35f;
        if (l.dimension() != Level.OVERWORLD) return 0f;
        float s = sun(l);
        if (level(p) >= 5) return s;   // Unclouded
        BlockPos head = BlockPos.containing(p.getEyePosition());
        if (!l.canSeeSky(head)) s *= 0.5f;
        if (l.isThundering()) s *= 0.5f;
        else if (l.isRainingAt(head.above())) s *= 0.7f;
        return s;
    }

    /** The Sun Meter: 0 to 1.25 (the extra from fighting in daylight). In Zenith, at least full. */
    public static float meter(Player p) {
        State s = st(p);
        float m = Math.min(1.25f, base(p) + s.climb + (s.glowUntil > p.level().getGameTime() ? 0.3f : 0f));   // (Sun Gift: +30%)
        return zenith(p) ? Math.max(1f, m) : m;
    }

    /** The night's strength: how far the sun is below its height (for the night pages). */
    public static float night(Player p) { return 1f - sun(p.level()); }

    public static boolean zenith(Player p) { return st(p).zenithUntil > p.level().getGameTime(); }
    public static boolean borrowedNow(Player p) { State s = st(p); return s.borrowed && zenith(p); }
    public static long today(Level l) { return Math.floorDiv(l.getDayTime(), 24000L); }

    /** Noon's window: an in-game hour either side of noon, with a strong sun where you stand. */
    public static boolean noonWindow(Player p) {
        long t = Math.floorMod(p.level().getDayTime(), 24000L);
        return t >= 5000 && t <= 7000 && base(p) >= 0.5f;
    }

    /** Dawnbreak (mastery 2): +30% power while the sun is low (dawn and dusk). */
    public static float dawnbreak(Player p) {
        float s = sun(p.level());
        return level(p) >= 2 && s > 0.02f && s < 0.4f ? 1.3f : 1f;
    }

    // the pages' gates
    public static boolean canDay(Player p) { return meter(p) >= 0.1f || zenith(p) || eclipsed(p) == 0; }
    public static boolean canNight(Player p) { return sun(p.level()) <= 0.5f || eclipsed(p) == 1; }

    /** Turn the Page (server/SkyTrees): the pages forced on the book for now - 0 day, 1 night, -1 none. */
    public static int eclipsed(Player p) { State s = st(p); return s.eclipseUntil > p.level().getGameTime() ? s.eclipse : -1; }
    /** Which pages the book holds now: 0 day, 1 night. */
    public static int pages(Player p) { return Math.max(0, st(p).pages); }
    public static void eclipse(Player p, int pages, int ticks) { State s = st(p); s.eclipse = pages; s.eclipseUntil = p.level().getGameTime() + ticks; }
    public static void glow(Player p, int ticks) { st(p).glowUntil = p.level().getGameTime() + ticks; }
    public static void gather(Player p, float amount) { State s = st(p); s.climb = Math.min(0.25f, s.climb + amount); }
    public static boolean canZenith(Player p) { return !zenith(p) && (noonWindow(p) || st(p).borrowDay != today(p.level())); }

    // ================================================================== the voice: humble by night, proud by day
    public static final String[] DAWN = {"...Morning already? Then step aside.", "The sun is up. So am I."};
    public static final String[] DUSK = {"Oh - it's getting dark. S-sorry, I'll be quieter now.", "...Is it night? I didn't mean to shout earlier."};
    public static final String[] NOON = {"Noon. The sky answers to me.", "Look up. There is only one sun, and it is here."};
    public static final String[] BORROW = {"If the sun won't come to me, I'll burn what I have.", "I'll pay for this later. Gladly."};
    public static final String[] FADE = {"...That was all the light I had.", "The sun moves on. So must I."};
    public static final String[] PROUD = {"Kneel? I don't know the word.", "You may look at me. Briefly."};

    public static void say(ServerPlayer p, String[] lines, boolean force) {
        State s = st(p);
        long now = p.level().getGameTime();
        if (!force && now - s.lastVoice < 600) return;
        s.lastVoice = now;
        boolean proud = sun(p.level()) > 0.3f || zenith(p);
        p.displayClientMessage(Component.literal(lines[(int) (now / 20 % lines.length)]).withStyle(proud ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
    }

    // ================================================================== day and night pages
    /** The pages that trade places with the sun: {day page, night page} (each pair unlocks at the same mastery level). */
    public static final String[][] PAIRS = {{"hearth_star", "lamplight"}, {"noonwave", "warm_hands"}, {"haughty_flare", "last_coal"}};

    /** The page's partner on the other side of the day, or null (Call Dayreaver and Zenith Unbound stay in all day). */
    public static String partner(String id) {
        for (String[] pr : PAIRS) { if (pr[0].equals(id)) return pr[1]; if (pr[1].equals(id)) return pr[0]; }
        return null;
    }

    /** Swaps the worn Meridian book's pages to the night set (or back): each page trades places with its partner,
     *  keeping its slot, level and lock; where both are in the book, the one out of season is set aside. True if changed. */
    public static boolean turnPages(ServerPlayer p, boolean night) {
        ItemStack book = book(p);
        if (book == null || !book.is(AddonItemRegistry.MERIDIAN_GRIMOIRE.get()) || !io.redspace.ironsspellbooks.api.spells.ISpellContainer.isSpellContainer(book)) return false;
        var c = io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(book);
        java.util.Set<String> have = new java.util.HashSet<>();
        for (var sl : c.getAllSpells()) if (sl != null && sl.getSpell() != null) have.add(sl.getSpell().getSpellResource().getPath());
        io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable edit = null;
        for (var sl : c.getAllSpells()) {
            if (sl == null || sl.getSpell() == null) continue;
            String id = sl.getSpell().getSpellResource().getPath();
            boolean dayPage = false, nightPage = false;
            for (String[] pr : PAIRS) { if (pr[0].equals(id)) dayPage = true; if (pr[1].equals(id)) nightPage = true; }
            if (!(night ? dayPage : nightPage)) continue;   // already in season
            String to = partner(id);
            if (edit == null) edit = c.mutableCopy();
            edit.removeSpellAtIndex(sl.index());
            if (!have.contains(to)) {
                var sp = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(new net.minecraft.resources.ResourceLocation("iron_spell_grimoire", to));
                if (sp != null) edit.addSpellAtIndex(sp, sl.getLevel(), sl.index(), sl.isLocked());
                have.add(to);
            }
        }
        var reaver = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(new net.minecraft.resources.ResourceLocation("iron_spell_grimoire", "call_dayreaver"));
        if (reaver != null) {
            if (night && have.contains("call_dayreaver")) {   // the sun-axe's page sleeps through the night
                if (edit == null) edit = c.mutableCopy();
                edit.removeSpell(reaver);
            } else if (!night && !have.contains("call_dayreaver")) {
                if (edit == null) edit = c.mutableCopy();
                edit.addSpell(reaver, 1, true);
            }
        }
        if (edit == null) return false;
        io.redspace.ironsspellbooks.api.spells.ISpellContainer.set(book, edit.toImmutable());
        return true;
    }

    // ================================================================== the tick
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        if (!has(p)) { if (S.containsKey(p.getUUID()) && p.tickCount % 20 == 0) { star(p, null); sync(p); S.remove(p.getUUID()); } return; }
        State s = st(p);
        if (s.star != null) starTick(p, s);
        if (p.tickCount % 10 != 0) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        boolean fighting = now - s.lastCombat < 100;
        float base = base(p);
        // fighting in daylight climbs the meter; peace lets it settle
        if (fighting && base > 0.05f) s.climb = Math.min(0.25f, s.climb + 0.025f);
        else s.climb = Math.max(0f, s.climb - 0.01f);
        // dawn and dusk
        boolean day = sun(sl) > 0.02f && sl.dimension() == Level.OVERWORLD;
        if (!s.init) { s.init = true; s.wasDay = day; }
        if (day && !s.wasDay) {
            s.climb = Math.min(0.25f, s.climb + s.banked); s.banked = 0;
            play(sl, p.position(), "meridian_dawn", 1f, 1f);
            say(p, DAWN, true);
        }
        if (!day && s.wasDay) say(p, DUSK, true);
        s.wasDay = day;
        // the book turns its own pages with the sun: day pages while it's up, night pages once it's low
        int forced = eclipsed(p);
        int want = forced >= 0 ? forced : zenith(p) ? 0 : sun(sl) <= 0.3f || sl.dimension() != Level.OVERWORLD ? 1 : 0;   // (Zenith Unbound - Borrowed Noon too - brings the day pages back)
        if (want != s.pages) {
            boolean first = s.pages < 0;
            if (turnPages(p, want == 1) || first) {
                if (!first) {
                    p.displayClientMessage(Component.literal(want == 1 ? "Dusk: your grimoire turns to its night pages." : "Dawn: your grimoire turns back to its day pages.")
                            .withStyle(want == 1 ? ChatFormatting.GOLD : ChatFormatting.YELLOW), true);
                    var f = fx(want == 1 ? 6 : 8, p.position(), want == 1 ? 30 : 24);
                    if (want == 1) { f.v = new Vec3(p.getId(), 0, 0); f.a0 = 1; }
                    send(sl, f);
                    play(sl, p.position(), "meridian_dawn", 0.8f, want == 1 ? 0.7f : 1f);
                    SkyTrees.pagesTurned(p);
                }
            }
            s.pages = want;
        }
        if (s.pages == 1 && p.getMainHandItem().is(AddonItemRegistry.DAYREAVER.get())) {   // the sun-axe can't be held at night
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.displayClientMessage(Component.literal("The Dayreaver fades with the sun.").withStyle(ChatFormatting.GOLD), true);
            play(sl, p.position(), "meridian_dawn", 0.6f, 0.6f);
        }
        // Unbowed: hold your ground and Pride grows; run and it's lost
        LivingEntity foe = nearestFoe(p, 12);
        if (fighting && foe != null) {
            double d = foe.distanceTo(p);
            if (s.lastDist >= 0 && d > s.lastDist + 0.8 && p.isSprinting()) s.pride = Math.max(0, s.pride - 3);
            else if (s.lastDist < 0 || d <= s.lastDist + 0.3) {
                if (++s.prideTick >= 4) {
                    s.prideTick = 0;
                    if (s.pride < 10) {
                        s.pride++;
                        play(sl, p.position(), "meridian_pride", 0.5f, 0.9f + s.pride * 0.05f);
                        if (s.pride == 10) say(p, PROUD, false);
                    }
                }
            }
            s.lastDist = d;
        } else {
            s.lastDist = -1;
            if (!fighting && now % 100 == 0 && s.pride > 0) s.pride--;
        }
        // Sunstride (mastery 3): sprinting in daylight is quicker
        if (level(p) >= 3 && p.isSprinting() && meter(p) >= 0.4f)
            TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, STRIDE, "Sunstride", 0.15, AttributeModifier.Operation.MULTIPLY_TOTAL, 20);
        // Zenith: a heat round you; and its end
        if (zenith(p)) {
            if (now % 100 == 0) { var z = on(7, p, (int) (s.zenithUntil - now)); z.a0 = s.borrowed ? 1 : 0; send(sl, z); }   // (re-sent: a late arrival sees it too)
            if (now % 20 == 0) for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(3))) { AstaFx.damage(p, t, 2f, "zenith_unbound"); t.setSecondsOnFire(2); }
        } else if (s.zenithUntil > 0 && now >= s.zenithUntil) {
            s.zenithUntil = 0;
            s.borrowed = false;
            say(p, FADE, true);
        }
        // Last Coal: the shield grows while you stand still
        if (s.coalUntil > now && now % 20 == 0) {
            Vec3 v = p.getDeltaMovement();
            float cap = 6f + 4f * night(p);
            if (v.x * v.x + v.z * v.z < 0.003 && p.getAbsorptionAmount() < cap) {
                p.setAbsorptionAmount(Math.min(cap, p.getAbsorptionAmount() + 1f));
                var c = on(6, p, (int) (s.coalUntil - now)); c.a0 = p.getAbsorptionAmount() / cap; send(sl, c);
            }
        }
        // noon's call
        if (noonWindow(p) && !zenith(p) && now % 400 == 0) say(p, NOON, false);
        sync(p);
    }

    public static LivingEntity nearestFoe(ServerPlayer p, double r) {
        LivingEntity best = null;
        double bd = r * r;
        for (LivingEntity t : enemies(p.serverLevel(), p, p.getBoundingBox().inflate(r))) {
            if (!(t instanceof net.minecraft.world.entity.monster.Enemy) && !(t instanceof AddonBoss)) continue;
            double d = t.distanceToSqr(p);
            if (d < bd) { bd = d; best = t; }
        }
        return best;
    }

    public static void sync(ServerPlayer p) {
        State s = S.get(p.getUUID());
        boolean on = s != null && has(p);
        long now = p.level().getGameTime();
        AddonNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new MeridianPackets.Sync(p.getId(), on,
                on ? meter(p) : 0, on ? sun(p.level()) : 0, on ? s.pride : 0, on && zenith(p) ? (int) (s.zenithUntil - now) : 0,
                on && s.borrowed, on && s.borrowDay == today(p.level()), on ? s.banked : 0));
    }

    // ================================================================== damage: Pride, Dayreaver, Zenith, heat
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent e) {
        LivingEntity t = e.getEntity();
        if (t.level().isClientSide) return;
        // blows on the Meridian mage
        if (t instanceof ServerPlayer p && has(p)) {
            State s = st(p);
            s.lastCombat = p.level().getGameTime();
            if (zenith(p)) e.setAmount(e.getAmount() * (s.borrowed ? 0.4f : 0.5f));
            else if (level(p) >= 4 && sun(p.level()) < 0.05f) e.setAmount(e.getAmount() * (1f - 0.2f * Math.min(1f, s.banked / 0.3f)));   // Eclipse Guard
            Vec3 v = p.getDeltaMovement();
            if (v.x * v.x + v.z * v.z < 0.003 && s.pride < 10) s.pride++;   // taking it standing up
        }
        // blows by the Meridian mage
        if (e.getSource().getEntity() instanceof ServerPlayer p && p != t && has(p)) {
            State s = st(p);
            s.lastCombat = p.level().getGameTime();
            float m = 1f + 0.03f * s.pride + (t instanceof AddonBoss || TimeStop.isBoss(t) ? 0.02f * s.pride : 0f);
            if (zenith(p)) m *= s.borrowed ? 1.95f : 1.5f;
            boolean melee = e.getSource().getDirectEntity() == p && p.getMainHandItem().is(AddonItemRegistry.DAYREAVER.get());
            if (melee) {
                float sunNow = meter(p);
                m *= 0.6f + 0.8f * sunNow;
                ServerLevel sl = p.serverLevel();
                if (sunNow >= 0.3f) {   // Kindled Edge
                    t.setSecondsOnFire(3);
                    var arc = fx(2, p.position().add(0, 1.15, 0), 12); arc.d = flat(p.getLookAngle()).normalize(); arc.r = 1.9f; arc.a0 = (float) (Math.random() - 0.5); arc.a1 = 0; send(sl, arc);
                    play(sl, t.position(), "meridian_bite", 0.9f, 1f);
                }
                if (zenith(p) && !cleaving) cleave(p, t, e.getAmount() * m * 0.6f);
            }
            float out = e.getAmount() * m;
            if (t instanceof AddonBoss) out = Math.min(out, Math.max(e.getAmount(), t.getMaxHealth() * 0.15f));   // never past a boss's per-blow cap
            e.setAmount(out);
        }
    }

    private static boolean cleaving;

    /** In Zenith, Dayreaver's blows cleave: everyone else in a wide arc in front takes a share. */
    public static void cleave(ServerPlayer p, LivingEntity hit, float dmg) {
        ServerLevel sl = p.serverLevel();
        Vec3 look = flat(p.getLookAngle()).normalize();
        var arc = fx(2, p.position().add(0, 1.1, 0), 26); arc.d = look; arc.r = 4.0f; arc.a0 = 0.15f; arc.a1 = 1; arc.u = p.position(); send(sl, arc);
        cleaving = true;
        try {
            for (LivingEntity o : enemies(sl, p, p.getBoundingBox().inflate(4.5))) {
                if (o == hit) continue;
                Vec3 to = flat(o.position().subtract(p.position()));
                if (to.lengthSqr() > 0.01 && to.normalize().dot(look) > 0.2) AstaFx.damage(p, o, dmg, "call_dayreaver");
            }
        } finally { cleaving = false; }
    }

    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getSource().is(DamageTypeTags.IS_FIRE) || !has(p)) return;
        if (meter(p) >= 0.5f) { e.setCanceled(true); p.clearFire(); }   // heat is home
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { S.remove(e.getEntity().getUUID()); }

    /** Night pages bank heat (Banked Fire): up to 30%, given back at dawn. */
    public static void bank(ServerPlayer p) { State s = st(p); s.banked = Math.min(0.3f, s.banked + 0.03f); }

    // ================================================================== day pages
    /** Hearth Star: a small sun before you that goes where you look, burning what it touches. Its size follows the meter. */
    /** Hearth Star: a small sun thrown from your hands toward where you aim - it bursts on whatever it strikes (a foe or
     *  a wall), or when its fuse runs out 1.7 s later. The size of a marble at dawn, a boulder at noon. */
    public static void hearthStar(ServerPlayer p, float power) {
        State s = st(p);
        ServerLevel sl = p.serverLevel();
        if (s.star != null) burst(p, s);   // one sun at a time: a star still flying bursts where it is
        Vec3 dir = p.getLookAngle().normalize();
        Vec3 at = p.getEyePosition().add(dir.scale(1.2));
        star(p, at);
        s.starDir = dir;
        s.starUntil = sl.getGameTime() + STAR_FUSE;
        s.starSize = 0.35f + 1.4f * Math.min(1f, meter(p));
        if (zenith(p)) s.starSize = 2.2f;
        play(sl, at, "meridian_star", 1.1f, 1.2f - s.starSize * 0.2f);
        var b = fx(9, at, 10); b.r = s.starSize * 1.6f; send(sl, b);
    }

    public static final int STAR_FUSE = 34;
    public static final double STAR_SPEED = 0.9;

    public static void star(Player p, Vec3 at) { st(p).star = at; }

    /** The sun in flight: straight on toward where you aimed; it bursts on a wall, a foe, or its fuse. */
    public static void starTick(ServerPlayer p, State s) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        if (p.level() != sl) { s.star = null; return; }
        if (now >= s.starUntil) { burst(p, s); return; }
        Vec3 next = s.star.add(s.starDir.scale(STAR_SPEED));
        Vec3 hit = clip(sl, p, s.star, next);
        boolean wall = hit.distanceToSqr(next) > 1e-4;
        Vec3 to = wall ? hit : next;
        for (LivingEntity t : enemies(sl, p, new AABB(s.star, to).inflate(s.starSize * 0.5 + 0.4))) {
            s.star = mid(t).distanceTo(to) < mid(t).distanceTo(s.star) ? to : s.star;
            burst(p, s);
            return;
        }
        s.star = to;
        if (wall) { burst(p, s); return; }
        var st = fx(0, s.star, 3); st.v = new Vec3(p.getId(), 0, 0); st.r = s.starSize; send(sl, st);   // the sun itself (client: one per mage, moved)
    }

    /** The sun bursts where it is: fire and light in a ring, burning and throwing back what's in it. */
    public static void burst(ServerPlayer p, State s) {
        if (s.star == null) return;
        ServerLevel sl = p.serverLevel();
        Vec3 c = s.star;
        s.star = null;
        float m = Math.min(1.25f, meter(p));
        float R = 1.6f + 1.4f * s.starSize;
        float dmg = (4f + 10f * m) * dawnbreak(p) * (zenith(p) ? 1.5f : 1f);
        { var kill = fx(98, c, 1); kill.v = new Vec3(p.getId(), 0, 0); kill.a0 = 0; send(sl, kill); }   // the star itself is spent
        { var fl = fx(9, c, 16); fl.r = R * 1.3f; send(sl, fl); }
        play(sl, c, "meridian_flare", 1.1f, 1.3f);
        FxSend.shake(sl, c, 0.25f + 0.15f * s.starSize, 6, 20);
        for (LivingEntity t : enemies(sl, p, new AABB(c, c).inflate(R))) {
            if (mid(t).distanceTo(c) > R + 0.5) continue;
            AstaFx.damage(p, t, dmg, "hearth_star");
            t.setSecondsOnFire(3);
            Kit.push(t, mid(t).subtract(c), 0.6, 0.25);
        }
    }

    /** Haughty Flare: the star swells and bursts. Without a star, a smaller flare where you look. */
    public static void haughtyFlare(ServerPlayer p, float power) {
        State s = st(p);
        ServerLevel sl = p.serverLevel();
        boolean big = s.star != null;
        Vec3 eye = p.getEyePosition();
        Vec3 c = big ? s.star : clip(sl, p, eye, eye.add(p.getLookAngle().scale(10)));
        float m = Math.min(1.25f, meter(p));
        float R = big ? 2.5f + 2.6f * s.starSize : 2.5f;   // (a star in flight bursts big where it is)
        float dmg = (big ? 8f + 18f * m : 5f + 8f * m) * dawnbreak(p) * (zenith(p) ? 1.5f : 1f);
        s.star = null;
        Vec3 g = BossKit.ground(sl, c.add(0, 1, 0));
        ZenonAI.warnCircle(sl, g, R, 20);
        play(sl, c, "meridian_flare", 1.6f, 1f);
        { var fl = fx(1, c, 44); fl.r = R; fl.a1 = big ? s.starSize : 0.5f; fl.u = g; send(sl, fl); }   // swells 20 ticks, then bursts
        { var kill = fx(98, c, 1); kill.v = new Vec3(p.getId(), 0, 0); kill.a0 = 0; send(sl, kill); }   // the star itself is spent
        AstaFx.later(20, () -> {
            if (!alive(p)) return;
            FxSend.shake(sl, c, big ? 0.6f : 0.3f, 8, 24);
            for (LivingEntity t : enemies(sl, p, new AABB(c, c).inflate(R))) {
                if (mid(t).distanceTo(c) > R + 0.5) continue;
                AstaFx.damage(p, t, dmg, "haughty_flare");
                t.setSecondsOnFire(4);
                Kit.push(t, mid(t).subtract(c), 1.0, 0.35);
            }
        });
    }

    /** Call Dayreaver: the great sun-axe, in your main hand (what you held goes to your pack). It leaves when you let go. */
    public static void callDayreaver(ServerPlayer p, float power) {
        ItemStack main = p.getMainHandItem();
        if (main.is(AddonItemRegistry.DAYREAVER.get())) return;
        if (!main.isEmpty()) {
            ItemStack moved = main.copy();
            if (!p.getInventory().add(moved)) {
                p.displayClientMessage(Component.literal("No room in your pack for what you're holding.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
        }
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AddonItemRegistry.DAYREAVER.get()));
        ServerLevel sl = p.serverLevel();
        play(sl, p.position(), "meridian_reaver", 1.2f, 0.8f);
        var arc = fx(2, p.position().add(0, 1.2, 0), 14); arc.d = flat(p.getLookAngle()).normalize(); arc.r = 1.4f; arc.a0 = -0.9f; arc.a1 = 0; send(sl, arc);
        var fl = fx(9, p.position().add(0, 1.3, 0).add(flat(p.getLookAngle()).normalize().scale(0.6)), 10); fl.r = 0.9f; send(sl, fl);
    }

    /** Noonwave: a cone of heat thrown forward - it burns and throws foes back, harder as the sun climbs. */
    public static void noonwave(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        float m = Math.min(1.25f, meter(p));
        float dmg = (2.8f + 7f * m) * dawnbreak(p) * (zenith(p) ? 1.5f : 1f);
        Vec3 look = flat(p.getLookAngle()).normalize(), at = p.position().add(0, 1.0, 0);
        play(sl, at, "meridian_wave", 1.4f, 1f);
        { var w = fx(3, at, 20); w.d = look; w.r = 8.5f; send(sl, w); }
        double cos = Math.cos(Math.toRadians(35));
        for (LivingEntity t : enemies(sl, p, p.getBoundingBox().inflate(8.5))) {
            Vec3 to = flat(t.position().subtract(p.position()));
            if (to.length() > 8.5 || to.lengthSqr() < 1e-4 || to.normalize().dot(look) < cos) continue;
            AstaFx.damage(p, t, dmg, "noonwave");
            if (m >= 0.3f) t.setSecondsOnFire(3);
            Kit.push(t, to, 1.2, 0.35);
        }
    }

    // ================================================================== night pages
    /** Lamplight: a small lamp-flame bolt. Humble, cheap. */
    public static void lamplight(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        bank(p);
        play(sl, p.position(), "meridian_lamp", 0.8f, 1f);
        Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.6)), dir = p.getLookAngle();
        float dmg = 3f + 4f * night(p);
        double reach = lampReach(p, sl, from, dir);
        { var l = fx(4, from, (int) Math.ceil(reach / 1.1) + 8); l.d = dir; l.r = 1.1f; l.a0 = (float) reach; send(sl, l); }
        lampStep(p, sl, from, dir, 0, dmg);
    }

    /** How far the lamp flies before it meets a foe or a wall (as lampStep will find it). */
    public static double lampReach(ServerPlayer p, ServerLevel sl, Vec3 from, Vec3 dir) {
        Vec3 at = from;
        for (int n = 0; n <= 20; n++) {
            Vec3 next = at.add(dir.scale(1.1));
            for (LivingEntity t : enemies(sl, p, new AABB(at, next).inflate(0.5)))
                if (mid(t).distanceTo(closestOnSegment(at, next, mid(t))) <= 0.9) return from.distanceTo(closestOnSegment(at, next, mid(t)));
            Vec3 wall = clip(sl, p, at, next);
            if (wall.distanceToSqr(next) > 1e-4) return from.distanceTo(wall);
            at = next;
        }
        return from.distanceTo(at);
    }

    public static void lampStep(ServerPlayer p, ServerLevel sl, Vec3 at, Vec3 dir, int n, float dmg) {
        if (n > 20 || !alive(p)) return;
        Vec3 next = at.add(dir.scale(1.1));
        Vec3 wall = clip(sl, p, at, next);
        for (LivingEntity t : enemies(sl, p, new AABB(at, next).inflate(0.5))) {
            if (mid(t).distanceTo(closestOnSegment(at, next, mid(t))) > 0.9) continue;
            AstaFx.damage(p, t, dmg, "lamplight");
            t.setSecondsOnFire(1);
            return;
        }
        if (wall.distanceToSqr(next) > 1e-4) return;
        AstaFx.later(1, () -> lampStep(p, sl, next, dir, n + 1, dmg));
    }

    /** Warm Hands: a gentle heal for you, and for the most hurt friend within 8 blocks. */
    public static void warmHands(ServerPlayer p, float power) {
        ServerLevel sl = p.serverLevel();
        bank(p);
        float heal = 3f + 3f * night(p);
        p.heal(heal);
        Player friend = null;
        for (Player o : sl.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(8), o -> o != p && o.isAlive() && !o.isSpectator() && (p.getTeam() == null || p.isAlliedTo(o))))
            if (friend == null || o.getHealth() / o.getMaxHealth() < friend.getHealth() / friend.getMaxHealth()) friend = o;
        if (friend != null) { friend.heal(heal); send(sl, on(5, friend, 34)); }
        send(sl, on(5, p, 34));
        play(sl, p.position(), "meridian_warm", 1f, 1f);
    }

    /** Last Coal: a shield that starts small and grows each second you stand still (15 s). */
    public static void lastCoal(ServerPlayer p, float power) {
        bank(p);
        State s = st(p);
        s.coalUntil = p.level().getGameTime() + 300;
        ModeHud.show(p, "last_coal", 300);
        p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 2f));
        play(p.serverLevel(), p.position(), "meridian_coal", 1f, 1f);
        { var c = on(6, p, 300); c.a0 = 0.2f; send(p.serverLevel(), c); }
    }

    // ================================================================== Zenith
    /** Zenith Unbound: around noon, 60 s at the peak. Any other time, once a day: Borrowed Noon (30 s, stronger, for 30% max health over 10 minutes). */
    public static void zenithUnbound(ServerPlayer p, float power) {
        State s = st(p);
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        if (zenith(p)) return;
        boolean noon = noonWindow(p);
        if (!noon) {
            if (s.borrowDay == today(sl)) { p.displayClientMessage(Component.literal("You've already borrowed today's noon.").withStyle(ChatFormatting.GRAY), true); return; }
            s.borrowDay = today(sl);
            s.borrowed = true;
            TimedModifiers.apply(p, Attributes.MAX_HEALTH, BORROW_HP, "Borrowed Noon", -0.3, AttributeModifier.Operation.MULTIPLY_TOTAL, BORROW_COST_TICKS);
            ModeHud.show(p, "borrowed_noon", BORROW_COST_TICKS);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            play(sl, p.position(), "meridian_borrow", 1.6f, 1f);
            say(p, BORROW, true);
        } else {
            s.borrowed = false;
            play(sl, p.position(), "meridian_zenith", 1.8f, 1f);
            say(p, NOON, true);
        }
        int len = noon ? ZENITH_TICKS : BORROW_TICKS;
        s.zenithUntil = now + len + SkyTrees.zenithBonus(p);   // (Endless Noon: longer)
        ModeHud.show(p, "zenith_unbound", len);
        s.climb = 0.25f;
        TimedModifiers.apply(p, Attributes.ATTACK_DAMAGE, ZENITH_DMG, "Zenith", noon ? 0.6 : 0.8, AttributeModifier.Operation.MULTIPLY_TOTAL, len);
        if (s.star != null) s.starSize = 2.2f;
        Vec3 c = p.position();
        send(sl, fx(8, c, 24));
        { var z = on(7, p, len); z.a0 = s.borrowed ? 1 : 0; send(sl, z); }
        FxSend.shake(sl, c, 0.5f, 10, 24);
        sync(p);
    }

    // ================================================================== test hooks
    public static void testState(ServerPlayer p, float climb, float banked, int pride) { State s = st(p); s.climb = climb; s.banked = banked; s.pride = pride; }
    public static int testPride(Player p) { return st(p).pride; }
    public static float testBanked(Player p) { return st(p).banked; }
    public static boolean testStar(Player p) { return st(p).star != null; }
    public static void testCombat(Player p) { st(p).lastCombat = p.level().getGameTime(); }
    public static void testReset(Player p) {
        S.remove(p.getUUID());
        if (p instanceof ServerPlayer sp) for (int k : new int[]{0, 6, 7}) { var c = fx(98, sp.position(), 1); c.v = new Vec3(sp.getId(), 0, 0); c.a0 = k; send(sp.serverLevel(), c); }   // and its looks
    }
    public static long testBorrowDay(Player p) { return st(p).borrowDay; }
}
