package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.progression.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Emberbrand (ASHFALL): the shard of the Cinder Sovereign in your arm, woken stage by stage as the story goes on
 * (Story keeps each mage's stage). Press X to let it burn.
 * <ul>
 *   <li><b>Brand I - Ember Surge</b> (Arc I): for 12 s your spells hit 20% harder, you move 10% faster and your
 *       melee blows burn for 3 more. Then it sleeps for 90 s.</li>
 *   <li><b>Brand II - Cinderheart</b> (Arc II): 30% and 15%, and your spells kindle what they hit (3 more, each foe
 *       at most twice a second) - but it takes 1 health every second it burns (never your last). Held (Arc III:
 *       three fights won with it burning, never under half health), it takes 1 every two seconds.</li>
 * </ul>
 * <ul>
 *   <li><b>Brand IV - Halo / Star Seal</b> (Arc IV ch4, the party's choice): 40%; Halo takes one blow (up to 6) every
 *       8 s while it burns, or Star Seal makes foes your star marks strike hit 30% softer for 3 s.</li>
 *   <li><b>Brand V - Starborn</b> (Arc IV ch6): 45% for 60 s (then 150 s asleep), light wings and a halo, marks burst for
 *       4, and the Brand key fires the star moves (StarBrand). The star feeds it: it takes no health.</li>
 *   <li><b>Brand III - Star Spark</b> (Arc IV ch2): 35%; every spell hit leaves a star mark that bursts 2 s later
 *       (StarBrand). From ch3, sneak and press X while it burns for Flare Step (an 8-block blink, 6 s).</li>
 * </ul>
 * The later stages (and what they cost) come with the later arcs.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class Brand {
    private Brand() {}

    public static final String[] NAMES = {"", "Ember Surge", "Cinderheart", "Star Spark", "Star Spark", "Starborn"};
    public static final int LASTS = 240, SLEEPS = 1800;
    public static final UUID POWER = UUID.fromString("b4a2d000-0000-4000-8000-000000000001"), SPEED = UUID.fromString("b4a2d000-0000-4000-8000-000000000002");
    /** Each mage's Brand: [burns until, sleeps until (game time), kills while it burned, 0 held / 1 fell under half / 2 counted]. */
    public static final Map<UUID, long[]> STATE = new HashMap<>();

    public static long[] st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new long[4]); }
    public static boolean burning(ServerPlayer p) { return p.serverLevel().getGameTime() < st(p)[0]; }

    /** [ticks until it can burn again, ticks it still burns] for the HUD. */
    public static int[] state(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        long[] s = st(p);
        return new int[]{(int) Math.max(0, s[1] - now), (int) Math.max(0, s[0] - now)};
    }

    public static void use(ServerPlayer p) {
        int stage = Story.brand(p);
        if (stage <= 0) { p.displayClientMessage(Component.literal("Your arm aches where the brand is. It isn't awake yet.").withStyle(ChatFormatting.GRAY), true); return; }
        long now = p.serverLevel().getGameTime();
        long[] s = st(p);
        if (stage >= 3 && burning(p) && p.isShiftKeyDown()) { StarBrand.flareStep(p); return; }   // Brand III: Flare Step
        if (stage >= 5 && burning(p)) { if (!StarResonance.finisher(p)) StarBrand.nextMove(p); return; }   // Starborn: a Resonance finisher, or the next ready star move
        if (now < s[1]) { p.displayClientMessage(Component.literal("The Brand is spent. " + (s[1] - now + 19) / 20 + " s.").withStyle(ChatFormatting.GRAY), true); return; }
        int lasts = stage >= 5 ? LASTS_V : LASTS, sleeps = stage >= 5 ? SLEEPS_V : SLEEPS;
        s[0] = now + lasts; s[1] = now + sleeps; s[2] = 0; s[3] = 0;
        double power = stage >= 3 ? 0.35 + 0.05 * (Math.min(stage, 5) - 3) : 0.2 + 0.1 * (stage - 1);   // III +35%, IV +40%, V +45%
        TimedModifiers.apply(p, AttributeRegistry.SPELL_POWER.get(), POWER, "Ember Surge", StarBrand.power(p, power), AttributeModifier.Operation.MULTIPLY_BASE, lasts);
        TimedModifiers.apply(p, Attributes.MOVEMENT_SPEED, SPEED, "Ember Surge", stage >= 2 ? 0.15 : 0.1, AttributeModifier.Operation.MULTIPLY_TOTAL, lasts);
        StarBrand.lit(p, stage, lasts);
        if (stage >= 5) StarResonance.lit(p);
        var sl = p.serverLevel();
        FxSend.ring(sl, Fx.FIRE, p.position().add(0, 0.1, 0), 0.4f, 3.2f, 0.1f, 14);
        FxSend.ring(sl, Fx.FUEGO, p.position().add(0, 1.1, 0), 0.2f, 1.4f, 0.06f, 10);
        sl.playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1f, 0.6f);
        sl.playSound(null, p.blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 0.6f, 0.5f);
        p.displayClientMessage(Component.literal("BRAND " + roman(stage) + " - " + name(p, stage).toUpperCase()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        boolean fight = !sl.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m instanceof Enemy && m.isAlive()).isEmpty();
        Story.Party pt = Story.partyOf(p);
        if (pt != null) { StoryArc1.onBrand(p.server, pt, p, fight); pt.dirty = true; }
        Story.sync(p, null);
    }

    /** Brand IV is Halo or Star Seal, as the party chose on the Broken Hill. */
    public static String name(ServerPlayer p, int stage) {
        if (stage == 4) { Story.Party pt = Story.partyOf(p); return pt != null && pt.flag("seal") ? "Star Seal" : "Halo"; }
        return NAMES[Math.min(stage, NAMES.length - 1)];
    }
    public static final int LASTS_V = 1200, SLEEPS_V = 3000;   // Starborn (Brand V): 60 s, then it sleeps 150 s

    public static String roman(int n) { return new String[]{"0", "I", "II", "III", "IV", "V"}[Math.max(0, Math.min(5, n))]; }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 8 != 0) return;
        long[] s = STATE.get(p.getUUID());
        if (s == null) return;
        if (p.serverLevel().getGameTime() >= s[0]) {   // it's gone out: was that fight held? (Arc III)
            StarResonance.out(p);
            if (s[0] > 0 && s[3] != 2) { if (s[3] == 0 && s[2] > 0) StoryArc3.onBrandHeld(p); s[3] = 2; }
            return;
        }
        if (p.getHealth() < p.getMaxHealth() * 0.5f) s[3] = 1;
        Story.Party pt = Story.partyOf(p);
        int every = pt != null && pt.flag("brandHeld") ? 40 : 20;   // held (Arc III): it takes half as much
        if (p.tickCount % every == 0) price(p);
        if (Story.brand(p) >= 5) StarResonance.tick(p);
        Vec3 arm = p.position().add(Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(-0.35)).add(0, 1.05, 0);   // the right arm
        Kit.orb(p.serverLevel(), Fx.FIRE, arm, new Vec3(0, 0.05, 0), 0.08f, 10);
    }

    public static final Map<java.util.UUID, Long> KINDLED = new HashMap<>();

    /** Ember Surge: melee blows burn for 3 more. Cinderheart: spells kindle what they hit, too. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !burning(p)) return;
        if (e.getSource() instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource && Story.brand(p) >= 2) {
            long now = p.serverLevel().getGameTime();
            if (now - KINDLED.getOrDefault(e.getEntity().getUUID(), -100L) >= 10) {
                KINDLED.put(e.getEntity().getUUID(), now);
                e.setAmount(e.getAmount() + 3f);
                FxSend.ring(p.serverLevel(), Fx.FIRE, e.getEntity().position().add(0, e.getEntity().getBbHeight() * 0.5, 0), 0.2f, 0.9f, 0.05f, 8);
            }
        }
        if (!BookTree.melee(e.getSource())) return;
        e.setAmount(e.getAmount() + 3f);
        Kit.orb(p.serverLevel(), Fx.FIRE, e.getEntity().position().add(0, e.getEntity().getBbHeight() * 0.6, 0), new Vec3(0, 0.08, 0), 0.25f, 8);
    }

    /** A foe killed while the Brand burns (a fight to hold it through). */
    @SubscribeEvent
    public static void onKill(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Enemy) || !burning(p)) return;
        st(p)[2]++;
    }

    @SubscribeEvent public static void onStopping(net.minecraftforge.event.server.ServerStoppingEvent e) { STATE.clear(); KINDLED.clear(); }

    public static void testReset(ServerPlayer p) { STATE.remove(p.getUUID()); }
    /** Ticks the Brand still burns. */
    public static int left(ServerPlayer p) { return (int) Math.max(0, st(p)[0] - p.serverLevel().getGameTime()); }
    /** The Starless Maw puts your light out: the Brand stops burning, and can't be lit again for {@code ticks}. */
    public static void douse(ServerPlayer p, int ticks) {
        long now = p.serverLevel().getGameTime();
        long[] s = st(p);
        if (s[0] > now) {
            s[0] = now;
            TimedModifiers.remove(p, AttributeRegistry.SPELL_POWER.get(), POWER);
            TimedModifiers.remove(p, Attributes.MOVEMENT_SPEED, SPEED);
            StarBrand.form(p, 0, 0);
            StarResonance.out(p);
        }
        s[1] = Math.max(s[1], now + ticks);
        Story.sync(p, null);
    }
    /** Ready to burn again at once (the star wakes in the Maw fight). */
    public static void rekindle(ServerPlayer p) { long[] s = st(p); s[1] = Math.min(s[1], p.serverLevel().getGameTime()); Story.sync(p, null); }
    /** Cinderheart takes its price (Brand II-IV); Starborn (V) is fed by the star and takes none. */
    public static void price(ServerPlayer p) {
        if (Story.brand(p) >= 2 && Story.brand(p) < 5 && p.getHealth() > 1.5f) p.setHealth(Math.max(1f, p.getHealth() - 1f));
    }
    /** Tests (players aren't ticked): the price of a burn this many ticks long. */
    public static void tickForTest(ServerPlayer p, int ticks) { for (int i = 0; i < ticks; i += 20) if (burning(p)) price(p); }
    /** Tests: as if a burn just ended - with a kill in it, and held or not. */
    public static void testBurnOut(ServerPlayer p, boolean held) { long[] s = st(p); s[0] = p.serverLevel().getGameTime() - 1; s[2] = 1; s[3] = held ? 0 : 1; }
}
