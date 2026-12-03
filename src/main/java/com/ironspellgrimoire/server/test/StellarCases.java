package com.ironspellgrimoire.server.test;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;
import com.ironspellgrimoire.server.stellar.*;
import com.ironspellgrimoire.server.story.*;
import com.ironspellgrimoire.server.world.*;

import com.ironspellgrimoire.entity.BeastOfDespair;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static com.ironspellgrimoire.server.test.GameTests.*;
import static com.ironspellgrimoire.server.test.GameTestCases.*;

/** Game tests (queued by GameTestCases.build): Stellar. */
final class StellarCases {
    private StellarCases() {}


    /** Elite mobs: threat ranks, who may be one, what rolls, and every trait doing what the Codex says - and nothing changed in the world. */
    /** The Meridian Grimoire: the sun's curve, the gates, Zenith and Borrowed Noon (and its price), heat, Dayreaver, the night's bank. */
    public static final class MeridianTest extends Test {
        public MeridianTest() { super("meridian: sun, zenith, borrowed noon, heat, dayreaver"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{MeridianFx.class, com.ironspellgrimoire.item.DayreaverItem.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public long time0;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            time0 = sl().getDayTime();
            ItemStack bk = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.MERIDIAN_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
            MeridianFx.testReset(p);
        }
        public ItemStack prev = ItemStack.EMPTY;
        public void end() {
            sl().setDayTime(time0);
            var hp = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) hp.removeModifier(MeridianFx.BORROW_HP);
            var ad = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            if (ad != null) ad.removeModifier(MeridianFx.ZENITH_DMG);
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));   // the book the tests had before
            MeridianFx.testReset(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setHealth(p.getMaxHealth());
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    if (Math.abs(MeridianFx.sunAt(6000) - 1f) > 1e-3 || MeridianFx.sunAt(18000) != 0f || MeridianFx.sunAt(0) > 1e-3 || Math.abs(MeridianFx.sunAt(3000) - 0.7071f) > 1e-3)
                        bad.add("the sun's curve is wrong");
                    sl().setDayTime(6000);
                    if (!MeridianFx.canDay(p)) bad.add("the day pages are shut at noon (meter " + MeridianFx.meter(p) + ")");
                    if (MeridianFx.canNight(p)) bad.add("the night pages are open at noon");
                    if (MeridianFx.base(p) < 0.99f) bad.add("a mastered book (Unclouded) gets only " + MeridianFx.base(p) + " of the noon sun");
                    // heat: fire can't hurt past half
                    int hits = playerHits;
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().onFire(), 4);
                    if (playerHits != hits) bad.add("fire hurt at noon");
                    // Zenith at noon
                    MeridianFx.zenithUnbound(p, 0);
                    if (!MeridianFx.zenith(p)) bad.add("Zenith didn't start at noon");
                    if (MeridianFx.testBorrowDay(p) >= 0) bad.add("a noon Zenith counted as borrowed");
                    if (MeridianFx.meter(p) < 1f) bad.add("Zenith's meter is " + MeridianFx.meter(p));
                    // Dayreaver
                    MeridianFx.callDayreaver(p, 10);
                    if (!p.getMainHandItem().is(com.ironspellgrimoire.registry.AddonItemRegistry.DAYREAVER.get())) bad.add("Dayreaver didn't come to hand");
                    p.getInventory().selected = (p.getInventory().selected + 1) % 9;
                }
                if (t == 4) {
                    boolean left = true;
                    for (ItemStack s : p.getInventory().items) if (s.is(com.ironspellgrimoire.registry.AddonItemRegistry.DAYREAVER.get())) left = false;
                    if (!left) bad.add("Dayreaver stayed when let go");
                    // the night: the day pages shut, a night cast banks heat
                    MeridianFx.testReset(p);
                    sl().setDayTime(18000);
                    if (MeridianFx.canDay(p)) bad.add("the day pages are open at midnight");
                    if (!MeridianFx.canNight(p)) bad.add("the night pages are shut at midnight");
                    MeridianFx.lamplight(p, 7);
                    if (MeridianFx.testBanked(p) <= 0) bad.add("a night cast banked no heat");
                    // Borrowed Noon: once a day, for 30% max health
                    float max0 = p.getMaxHealth();
                    if (!MeridianFx.canZenith(p)) bad.add("Borrowed Noon wasn't offered at midnight");
                    MeridianFx.zenithUnbound(p, 0);
                    if (!MeridianFx.zenith(p)) bad.add("Borrowed Noon didn't start");
                    if (Math.abs(p.getMaxHealth() - max0 * 0.7f) > 0.6f) bad.add("Borrowed Noon cost " + (max0 - p.getMaxHealth()) + " of " + max0 + " max health, not 30%");
                    if (MeridianFx.canZenith(p)) bad.add("a second Zenith was allowed while one burns");
                }
                if (t == 6) {
                    if (bad.isEmpty()) pass(name, "sun curve, gates, heat, Zenith, Dayreaver comes and goes, night bank, Borrowed Noon and its price");
                    else fail(name, String.join("; ", bad));
                    end();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
    }

    /** Gale Form: every third wind page twice, the dodge (and its 1.5 s), the mana drain ending it, Skybreaker's tornado. */
    public static final class GaleFormTest extends Test {
        public GaleFormTest() { super("gale form: echo, dodge, drain, Skybreaker"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{GaleForm.class, WindFx.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob z;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); GaleForm.testReset(p); windBook(p, false); }
        @Override public boolean tick(int t) {
            try {
                var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                if (t == 1) {
                    WindFx.testDive(p, 1200);
                    if (!GaleForm.in(p)) bad.add("not in the form");
                    boolean a = GaleForm.third(p, "wind_blade_shower"), b = GaleForm.third(p, "wind_blade_shower"), c = GaleForm.third(p, "wind_blade_shower");
                    if (a || b || !c) bad.add("the echo should come on the third page only (" + a + b + c + ")");
                    p.setYRot(0f); p.setXRot(0f);
                    p.setDeltaMovement(Vec3.ZERO);
                    GaleForm.dodge(p, 0);
                    if (p.getDeltaMovement().horizontalDistance() < GaleForm.DODGE * 0.9) bad.add("the dodge didn't carry you");
                    p.setDeltaMovement(Vec3.ZERO);
                    GaleForm.dodge(p, 0);
                    if (p.getDeltaMovement().horizontalDistance() > 0.01) bad.add("a second dodge inside 1.5 s");
                    md.setMana(0);
                }
                if (t == 45) {
                    md.setMana(2);
                    GaleForm.drain(p);   // (the test player isn't ticked like a real one: one second's drain by hand)
                    if (GaleForm.in(p)) bad.add("the form outlasted its mana (mana " + md.getMana() + ", creative " + p.isCreative() + ", mode " + p.gameMode.getGameModeForPlayer() + ")");
                    // Skybreaker: look down just ahead, a zombie by the landing
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 50f);
                    md.setMana(1000);
                    WindFx.testDive(p, 1200);
                    z = EntityType.HUSK.create(sl());
                    z.moveTo(home.x + 1, home.y, home.z + 3, 0, 0);
                    z.setNoAi(true);
                    sl().addFreshEntity(z);
                    GaleForm.skybreaker(p);
                }
                if (t == 130) {
                    if (z != null && z.isAlive() && z.getHealth() >= z.getMaxHealth()) bad.add("the tornado never hurt the zombie");
                    if (z != null) z.discard();
                    WindFx.testEndDive(p);
                    GaleForm.testReset(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    if (bad.isEmpty()) pass(name, "third page echoes, dodge 1.5 s, out of mana ends it, Skybreaker's tornado hurts");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { WindFx.testEndDive(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** The Zephyr Edge: called by the wheel, the wind arc (ahead only), the 1 s empower, the reach, every third hit lifts you. */
    public static final class ZephyrEdgeTest extends Test {
        public ZephyrEdgeTest() { super("zephyr edge: call, arc, empower, reach"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{SkyBlades.class, com.ironspellgrimoire.item.SkyBladeItem.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob front, back;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); SkyBlades.testReset(p); windBook(p, false); }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
                    SkyBlades.call(p);
                    if (!SkyBlades.zephyr(p)) bad.add("the wheel didn't put the Zephyr Edge in hand");
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);   // facing +z
                    front = EntityType.HUSK.create(sl()); front.moveTo(home.x, home.y, home.z + 3, 0, 0); front.setNoAi(true); sl().addFreshEntity(front);
                    back = EntityType.HUSK.create(sl()); back.moveTo(home.x, home.y, home.z - 3, 0, 0); back.setNoAi(true); sl().addFreshEntity(back);
                    SkyBlades.airSwing(p);
                    if (SkyBlades.empower(p, "wind_blade_shower") != SkyBlades.EMPOWER) bad.add("a wind page right after a swing wasn't empowered");
                    if (SkyBlades.empower(p, "wind_blade_shower") != 1f) bad.add("the empower answered twice");
                }
                if (t == 8) {
                    if (front.getHealth() >= front.getMaxHealth()) bad.add("the arc missed the zombie ahead");
                    if (back.getHealth() < back.getMaxHealth()) bad.add("the arc hit the zombie behind");
                    var reach = p.getAttribute(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get());
                    if (reach.getValue() < reach.getBaseValue() + 0.99) bad.add("no +1 reach in hand");
                    front.setHealth(front.getMaxHealth());
                    p.setDeltaMovement(Vec3.ZERO);
                    for (int i = 0; i < 3; i++) { SkyBlades.testReset(p); for (int k = 0; k < i; k++) SkyBlades.st(p).hits++; }
                    SkyBlades.hit(p, front);
                    if (p.getDeltaMovement().y < SkyBlades.LIFT * 0.9) {
                        // (the 3rd-hit lift: the state holds 2 hits, so this one is the third)
                        bad.add("the third hit didn't lift you");
                    }
                    SkyBlades.call(p);
                    if (SkyBlades.zephyr(p)) bad.add("calling it again didn't let it go");
                    front.discard(); back.discard();
                    SkyBlades.testReset(p);
                    if (bad.isEmpty()) pass(name, "wheel call/dismiss, arc ahead not behind, +25% once in 1 s, +1 reach, third hit lifts");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Star Form: the halo (6 of your stars), the slow's shape, Polar Night (once; the wall holds), the form ends with its halo. */
    public static final class StarFormTest extends Test {
        public StarFormTest() { super("star form: halo, slow, Polar Night, ends with the halo"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StarForm.class, Stars.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); StarPages.testClear(p); StarForm.testReset(p); windBook(p, false); }
        @Override public boolean tick(int t) {
            try {
                ServerLevel sl = p.serverLevel();
                if (t == 1) {
                    StarForm.crown(p, 0f);
                    if (!StarForm.in(p)) bad.add("Stellar Crown didn't open the form");
                    if (StarForm.halo(p).size() != 6 || Stars.count(p.getUUID()) != 6) bad.add("the halo should be 6 placed stars, was " + StarForm.halo(p).size() + " / " + Stars.count(p.getUUID()));
                    List<Stars.Star> two = Stars.of(p.getUUID()).subList(0, 2);
                    if (!StarForm.caught(p, two, p.position().add(3, 0, 0)) || StarForm.caught(p, two, p.position().add(5, 0, 0))) bad.add("with fewer than 3 stars the slow should reach 4 blocks");
                    List<Stars.Star> all = Stars.of(p.getUUID());
                    if (!StarForm.caught(p, all, p.position().add(0.5, 0, 0.3)) || StarForm.caught(p, all, p.position().add(6, 0, 0))) bad.add("the slow doesn't follow the stars' shape");
                    h = EntityType.HUSK.create(sl());
                    h.moveTo(home.x + 5, home.y, home.z, 0, 0); h.setNoAi(true); sl().addFreshEntity(h);
                    StarForm.crown(p, 0f);   // Polar Night
                }
                if (t == 36) {
                    if (!StarForm.testWall(p)) bad.add("Polar Night's wall didn't stand");
                    if (h.getHealth() >= h.getMaxHealth()) bad.add("Polar Night's lances missed the husk inside");
                    h.setHealth(h.getMaxHealth());
                    h.teleportTo(home.x + 10.4, home.y, home.z);
                    StarForm.testTick(p);
                    if (h.position().subtract(home).horizontalDistance() > StarForm.POLAR_R - 0.3) bad.add("the wall let the husk out (" + h.position().subtract(home).horizontalDistance() + ")");
                    long before = Stars.count(p.getUUID());
                    StarForm.crown(p, 0f);
                    if (StarForm.testWall(p) && Stars.count(p.getUUID()) != before) bad.add("a second Polar Night in the same form");
                    Stars.clear(p.getUUID());
                    StarForm.testTick(p);
                    if (StarForm.in(p)) bad.add("the form outlived its halo");
                    h.discard();
                    StarForm.testReset(p); StarPages.testClear(p);
                    if (bad.isEmpty()) pass(name, "halo of 6 placed stars, slow in their shape / 4 blocks, Polar Night lances + holds its wall once, ends with the halo");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { StarForm.testReset(p); if (h != null) h.discard(); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** The Meridian Spike: marks a foe with a star, x1.5 after Star Step, the charged spear, and the swap on a flip. */
    public static final class MeridianSpikeTest extends Test {
        public MeridianSpikeTest() { super("meridian spike: mark, step bonus, spear, flip swap"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{SkyBlades.class, com.ironspellgrimoire.item.SkyBladeItem.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h, far;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); StarPages.testClear(p); SkyBlades.testReset(p); windBook(p, false); }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    p.getInventory().setItem(p.getInventory().selected, new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.MERIDIAN_SPIKE.get()));
                    h = EntityType.HUSK.create(sl()); h.moveTo(home.x, home.y, home.z + 2, 0, 0); h.setNoAi(true); sl().addFreshEntity(h);
                    SkyBlades.meridianHit(p, h);
                    if (Stars.count(p.getUUID()) != 1 || SkyBlades.testMarks() != 1) bad.add("the hit didn't mark the foe with a star");
                    h.invulnerableTime = 0;
                    float a0 = h.getHealth(); h.hurt(p.damageSources().playerAttack(p), 4f); float plain = a0 - h.getHealth();
                    h.invulnerableTime = 0; h.setHealth(h.getMaxHealth());
                    SkyBlades.stepped(p);
                    float b0 = h.getHealth(); h.hurt(p.damageSources().playerAttack(p), 4f); float boosted = b0 - h.getHealth();
                    if (plain <= 0 || Math.abs(boosted - plain * SkyBlades.STEP_MULT) > 0.3f) bad.add("after Star Step: " + boosted + " vs " + plain + " plain (want x1.5)");
                    h.invulnerableTime = 0; h.setHealth(h.getMaxHealth());
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    far = EntityType.HUSK.create(sl()); far.moveTo(home.x, home.y, home.z + 12, 0, 0); far.setNoAi(true); sl().addFreshEntity(far);
                    SkyBlades.spear(p);
                    if (!p.getCooldowns().isOnCooldown(com.ironspellgrimoire.registry.AddonItemRegistry.MERIDIAN_SPIKE.get())) bad.add("the spear put no 3 s cooldown on");
                }
                if (t == 10) {
                    if (far.getHealth() >= far.getMaxHealth()) bad.add("the spear didn't reach the husk 12 blocks out");
                    if (h.getHealth() >= h.getMaxHealth()) bad.add("the spear didn't pierce through the near husk");
                    SkyBlades.flipped(p, false);
                    if (!SkyBlades.zephyr(p)) bad.add("turning to the Gale side didn't swap it for the Zephyr Edge");
                    SkyBlades.flipped(p, true);
                    if (!SkyBlades.meridian(p)) bad.add("turning back didn't bring the Meridian Spike");
                    p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
                    h.discard(); far.discard(); StarPages.testClear(p); SkyBlades.testReset(p);
                    if (bad.isEmpty()) pass(name, "star mark on hit, x1.5 after Star Step, 20-block piercing spear + 3 s, swaps on a flip");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Twin Sky: the keystone calls the rematch first; then a flip in a form joins the skies (flight, free halo, both page sets, Heaven's Gale once), and the end takes all mana. */
    public static final class TwinSkyTest extends Test {
        public TwinSkyTest() { super("twin sky: rematch, merge, Heaven's Gale, ends with mana drained"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{TwinSky.class, StellarSide.class, StarDoubleAI.class}; }
        public final List<String> bad = new ArrayList<>();
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); StarPages.testClear(p); TwinSky.testReset(p); GaleForm.testReset(p); }
        @Override public boolean tick(int t) {
            ServerLevel sl = p.serverLevel();
            try {
                ItemStack b = windBook(p, false);
                StellarSide.testOpen(b, true);
                BookTree.testSet(b, "K7", 1);
                var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                md.setMana(500);
                if (TwinSky.tap(p, b)) bad.add("the skies joined outside a form");
                WindFx.testDive(p, 1200);
                if (!TwinSky.tap(p, b) || TwinSky.in(p)) bad.add("before the rematch a flip in Gale Form should call the Star Double, not join the skies");
                var doubles = sl.getEntitiesOfClass(com.ironspellgrimoire.entity.StarDouble.class, p.getBoundingBox().inflate(16), d -> d.getPersistentData().getBoolean(TwinSky.TRIAL));
                if (doubles.size() != 1 || Math.abs(doubles.get(0).getMaxHealth() - TwinSky.TRIAL_HP) > 0.5f) bad.add("the rematch double wasn't there with 240 health (" + doubles.size() + ")");
                for (var d : doubles) d.discard();
                TwinSky.won(p);
                if (!TwinSky.won(b)) bad.add("winning didn't mark the book");
                if (!TwinSky.tap(p, b) || !TwinSky.in(p)) bad.add("a flip in Gale Form didn't join the skies");
                if (GaleForm.in(p)) bad.add("Gale Form is still up inside Twin Sky");
                if (!p.getAbilities().mayfly) bad.add("no flight in Twin Sky");
                if (TwinSky.halo(p).size() != TwinSky.HALO || Stars.count(p.getUUID()) != 0) bad.add("the halo should be 6 free stars (" + TwinSky.halo(p).size() + ", own " + Stars.count(p.getUUID()) + ")");
                java.util.Set<String> pg = pages(b);
                if (!pg.contains("wind_blade_shower") || !pg.contains("star_seed") || !pg.contains("stellar_crown")) bad.add("both page sets should be on the wheel: " + pg);
                if (TwinSky.cast(p, "wind_blade_shower")) bad.add("a wind page was taken as Heaven's Gale");
                if (!TwinSky.cast(p, "spirit_dive") || !TwinSky.galeUsed(p)) bad.add("Spirit Dive in Twin Sky didn't call Heaven's Gale");
                TwinSky.testEnd(p);
                if (TwinSky.in(p)) bad.add("it didn't end");
                if (md.getMana() > 0.01f) bad.add("the end left " + md.getMana() + " mana");
                if (p.getAbilities().mayfly) bad.add("flight stayed after it ended");
                java.util.Set<String> after = pages(b);
                if (after.contains("star_seed")) bad.add("the Stellar pages stayed on the Gale side: " + after);
            } catch (Throwable x) { bad.add("threw " + x); }
            TwinSky.testReset(p); WindFx.testEndDive(p); GaleForm.testReset(p); StarPages.testClear(p);
            if (bad.isEmpty()) pass(name, "rematch first (240, one phase), then flip-in-form merges: flight, 6 free stars, both page sets, Heaven's Gale once, ends at 0 mana");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The Wind Grimoire's flip: a tap turns it Gale <-> Stellar and swaps the pages on the wheel; 3 s between turns. */
    public static final class StellarFlipTest extends Test {
        public StellarFlipTest() { super("stellar: the flip swaps the wheel"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StellarSide.class, BookTree.class}; }
        public final List<String> bad = new ArrayList<>();
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); }
        @Override public boolean tick(int t) {
            try {
                ItemStack b = windBook(p, false);
                StellarSide.testClearCd(p);
                if (StellarSide.tap(p)) bad.add("a sealed book below mastery 6 took the tap (it should open the tree)");
                if (BookTree.visible(BookTree.WIND, b).stream().anyMatch(n -> BookTree.STELLAR_NODES.contains(n.id()))) bad.add("the Stellar branch shows on a sealed book");
                if (BookTree.blocked(b, BookTree.node(BookTree.WIND, "t1")) == null) bad.add("a sealed Stellar node could be learned");
                StellarSide.testOpen(b, true);
                if (BookTree.visible(BookTree.WIND, b).stream().noneMatch(n -> n.id().equals("t1"))) bad.add("the Stellar branch is still hidden once open");
                if (!StellarSide.tap(p)) bad.add("an open book didn't take the tap");
                if (!StellarSide.stellar(b)) bad.add("the tap didn't turn it to the Stellar side");
                java.util.Set<String> st = pages(b);
                if (!st.contains("star_seed") || !st.contains("collapse_point") || st.contains("wind_blade_shower")) bad.add("the Stellar side's wheel is wrong: " + st);
                StellarSide.tap(p);
                if (!StellarSide.stellar(b)) bad.add("it turned again inside the 3 s cooldown");
                StellarSide.testClearCd(p);
                StellarSide.tap(p);
                java.util.Set<String> gl = pages(b);
                if (StellarSide.stellar(b) || !gl.contains("wind_blade_shower") || gl.contains("star_seed")) bad.add("turning back didn't bring the Gale pages: " + gl);
            } catch (Throwable x) { bad.add("threw " + x); }
            StellarSide.testClearCd(p);
            if (bad.isEmpty()) pass(name, "Gale -> Stellar (six Star pages) -> Gale, the cooldown held between");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The star system and three pages: the limit (6, oldest out first), lifetimes, Star Step lands on a star, Collapse Point scales. */
    public static final class StarRulesTest extends Test {
        public StarRulesTest() { super("stellar: stars, Star Step, Collapse Point"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Stars.class, StarPages.class, SkyTrees.class}; }
        public final List<String> bad = new ArrayList<>();
        public Stars.Star brief;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); StarPages.testClear(p); windBook(p, false); }
        @Override public boolean tick(int t) {
            try {
                ServerLevel sl = p.serverLevel();
                if (t == 1) {
                    if (StarPages.max(p) != 6 || StarPages.life(p) != 400) bad.add("limit/life should be 6 / 20 s, were " + StarPages.max(p) + " / " + StarPages.life(p));
                    Stars.Star first = null;
                    for (int i = 0; i < 7; i++) { Stars.Star s0 = Stars.place(sl, p.getUUID(), p.position().add(i, 3, 0), 400, false, StarPages.max(p)); if (i == 0) first = s0; }
                    if (Stars.count(p.getUUID()) != 6) bad.add("7 placed with a limit of 6 left " + Stars.count(p.getUUID()));
                    if (Stars.of(p.getUUID()).contains(first)) bad.add("the oldest star didn't go out first");
                    StarPages.testClear(p);
                    brief = Stars.place(sl, p.getUUID(), p.position().add(0, 3, 0), 10, false, 6);
                }
                if (t == 14) {
                    if (Stars.of(p.getUUID()).contains(brief)) bad.add("a 10-tick star was still out after 13 ticks");
                    // Star Step: a star 18 blocks east, look that way
                    Vec3 at = p.position().add(18, 2.5, 0);
                    Stars.place(sl, p.getUUID(), at, 400, false, 6);
                    Stars.place(sl, p.getUUID(), p.position().add(-12, 2.5, 0), 400, false, 6);   // a decoy behind
                    p.setYRot(-90f); p.setXRot(-5f);
                    StarPages.starStep(p, 0f);
                    if (Math.abs(p.getX() - at.x) > 1.5 || Math.abs(p.getZ() - at.z) > 1.5) bad.add("Star Step didn't land on the star you looked at (at " + p.position() + ")");
                    // Collapse Point: 8 + 7 a star at base power, and it takes every star
                    for (int n : new int[]{0, 1, 6, 8}) if (Math.abs(StarPages.collapseDamage(8f, n, 0f) - (8 + 7 * n)) > 1e-3) bad.add("Collapse Point with " + n + " stars isn't " + (8 + 7 * n));
                    StarPages.collapsePoint(p, 8f);
                }
                if (t == 34) {
                    if (Stars.count(p.getUUID()) != 0) bad.add("Collapse Point left " + Stars.count(p.getUUID()) + " stars out");
                    StarPages.testClear(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    if (bad.isEmpty()) pass(name, "6 max (oldest out first), stars go out on time, Star Step lands on the aimed star, Collapse = 8 + 7 a star and takes them all");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); StarPages.testClear(p); fail(name, String.join("; ", bad)); return true; }
        }
    }

    /** Wind + Star: the flip combo, star wind, Gale Constellation, and the Gale Road's Stellar nodes. */
    public static final class StellarCombosTest extends Test {
        public StellarCombosTest() { super("stellar: combos and the Stellar branch"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StellarCombos.class, StarPages.class, SkyTrees.class, BookTree.class, WindFx.class}; }
        public final List<String> bad = new ArrayList<>();
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); StarPages.testClear(p); StellarCombos.testClear(p); }
        @Override public boolean tick(int t) {
            try {
                ServerLevel sl = p.serverLevel();
                ItemStack b = windBook(p, false);
                // the flip combo: Gale page, flip, Star page within 2 s - once
                StellarCombos.cast(p, "wind_blade_shower");
                StellarCombos.flipped(p);
                if (!StellarCombos.flipCombo(p)) bad.add("Gale page -> flip -> Star page didn't make the combo");
                if (StellarCombos.flipCombo(p)) bad.add("the combo answered twice");
                StellarCombos.flipped(p);
                if (StellarCombos.flipCombo(p)) bad.add("a flip with no Gale page before it made the combo");
                // star wind: a blade passing a star splits; one far from it doesn't
                Stars.Star s = Stars.place(sl, p.getUUID(), p.position().add(5, 2, 0), 400, false, 6);
                if (!StellarCombos.starBlade(p, sl, s.pos.add(0.6, 0, 0), new Vec3(1, 0, 0), null, 10f)) bad.add("a blade through a star didn't split");
                if (StellarCombos.starBlade(p, sl, s.pos.add(4, 0, 0), new Vec3(1, 0, 0), null, 10f)) bad.add("a blade far from any star split");
                // Gale Constellation: four stars out
                if (StellarCombos.galeConstellation(p)) bad.add("Gale Constellation with one star");
                for (int i = 0; i < 3; i++) Stars.place(sl, p.getUUID(), p.position().add(-i - 2, 2, 0), 400, false, 6);
                if (!StellarCombos.galeConstellation(p)) bad.add("no Gale Constellation with four stars");
                // the Stellar branch
                BookTree.testSet(b, "t1", 1); BookTree.testSet(b, "t4", 1); BookTree.testSet(b, "t2", 1);
                if (StarPages.max(p) != 8) bad.add("Northern Light + Heavy Sky should allow 8 stars, allow " + StarPages.max(p));
                if (StarPages.life(p) != 500) bad.add("Long Night should make stars last 25 s, make " + StarPages.life(p));
                BookTree.testSet(b, "t5", 1);
                if (Math.abs(StarPages.collapseDamage(8f, 4, SkyTrees.collapseBonus(p)) - (8 + 9 * 4)) > 1e-3) bad.add("Deep Collapse isn't +2 a star");
            } catch (Throwable x) { bad.add("threw " + x); }
            StarPages.testClear(p); StellarCombos.testClear(p);
            if (bad.isEmpty()) pass(name, "flip combo once, star wind splits only near a star, Gale Constellation from 4, Stellar nodes: 8 stars, 25 s, +2 a star");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The Stellar chapter: at mastery 6, two taps pull you into the Rift; the Star Double waits; beat it and the side opens. */
    public static final class StellarChapterTest extends Test {
        public StellarChapterTest() { super("stellar: the chapter opens the side"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StellarSide.class, StarDoubleAI.class, Rifts.class, Stars.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r;
        public ItemStack b;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.getPersistentData().remove(Rifts.LOCK);
            b = windBook(p, true);
            StellarSide.testClearCd(p);
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    StellarSide.tap(p);
                    if (p.level().dimension().equals(Rifts.RIFT)) bad.add("one tap took you in (it should ask for a second)");
                    StellarSide.tap(p);
                    r = Rifts.riftOf(p);
                    if (r == null || !r.stellar) { bad.add("the second tap didn't take you into the Stellar chapter"); return finish(); }
                }
                if (t == 3) { Vec3 c = r.centre(r.rooms.get(1)); p.teleportTo(p.serverLevel(), c.x, Rifts.Y, c.z - 4, 0f, 0f); }
                if (t == 30) {
                    var ds = p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.StarDouble.class, p.getBoundingBox().inflate(30));
                    if (ds.isEmpty()) { bad.add("no Star Double in the hall"); return finish(); }
                    for (var d : ds) d.kill();
                }
                if (t == 130) {
                    if (!StellarSide.open(io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p))) bad.add("beating it didn't open the Stellar side");
                    return finish();
                }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(sl().getServer(), r);
            StellarSide.testClearCd(p);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "two taps at mastery 6 -> the Rift -> the Star Double -> beaten -> the Stellar side open");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** Second Shower: the second cut does damage and pushes nothing. */
    public static final class SecondShowerTest extends Test {
        public SecondShowerTest() { super("Second Shower: damage, no knockback"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{SkyTrees.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    ItemStack b = windBook(p, false);
                    BookTree.testSet(b, "g2", 1);
                    h = EntityType.HUSK.create(sl()); h.moveTo(home.x, home.y, home.z + 3, 0, 0); h.setNoAi(true); sl().addFreshEntity(h);
                    SkyTrees.afterHit(p, h, "wind_blade_shower", 10f);
                }
                if (t == 8) {
                    if (h.getHealth() >= h.getMaxHealth()) bad.add("the second cut did no damage");
                    double push = h.getDeltaMovement().horizontalDistance();
                    if (push > 0.05) bad.add("the second cut pushed the husk (" + push + ")");
                    h.discard();
                    if (bad.isEmpty()) pass(name, "a second cut at 30%, no push");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { if (h != null) h.discard(); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** A falling star: it comes down, lands, its guardians gather; with them down it can be taken, and its core cracked open. */
    public static final class StarTest extends Test {
        public StarTest() { super("falling stars: the fall, the guardians, the core"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{FallingStars.class, com.ironspellgrimoire.entity.FallingStar.class, com.ironspellgrimoire.item.StarCoreItem.class}; }
        public final List<String> bad = new ArrayList<>();
        public com.ironspellgrimoire.entity.FallingStar star;
        public int landed0;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.getInventory().clearContent();
            landed0 = FallingStars.testLanded;
            star = FallingStars.callDown(sl(), home.add(0, 0, 10), false);
            if (star == null) bad.add("no star came");
        }
        @Override public boolean tick(int t) {
            try {
                if (star == null) { fail(name, String.join("; ", bad)); return true; }
                if (t == 70) {
                    if (FallingStars.testLanded != landed0 + 1 || !star.landed()) bad.add("the star didn't land");
                    if (star.guardians.size() < 3) bad.add("only " + star.guardians.size() + " guardians");
                    if (!star.sealed()) bad.add("it isn't sealed while the guardians stand");
                    FallingStars.take(star, p);
                    if (!star.isAlive()) bad.add("it could be taken with its guardians up");
                    for (var id : star.guardians) if (sl().getEntity(id) instanceof Mob g) { g.kill(); if (g.isAlive()) { g.invulnerableTime = 0; g.kill(); } }   // (an elite's Second Wind takes the first)
                }
                if (t == 100) {
                    if (star.sealed()) {
                        StringBuilder why = new StringBuilder();
                        for (var id : star.guardians) { var g = sl().getEntity(id); why.append(g == null ? "gone" : g.getType().toShortString() + (g.isAlive() ? " alive " + ((Mob) g).getHealth() : " dead") + (g.isRemoved() ? " removed" : "")).append(", "); }
                        bad.add("still sealed with its guardians down (" + why + "star alive " + star.isAlive() + ", life " + star.tickCount + ")");
                    }
                    FallingStars.take(star, p);
                    ItemStack core = ItemStack.EMPTY;
                    for (ItemStack s : p.getInventory().items) if (s.is(com.ironspellgrimoire.registry.AddonItemRegistry.STAR_CORE.get())) core = s;
                    if (core.isEmpty()) bad.add("no Star Core taken");
                    else {
                        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, core.copy());
                        p.getMainHandItem().use(sl(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
                        int best = 0;
                        for (ItemStack s : p.getInventory().items) if (s.is(com.ironspellgrimoire.registry.AddonItemRegistry.MANA_CORE.get())) best = Math.max(best, BossRules.coreTier(s));
                        if (best < 2) bad.add("the Star Core didn't crack into a tier II+ Mana Core");
                    }
                    p.getInventory().clearContent();
                    clearArea();
                    if (bad.isEmpty()) pass(name, "fell and landed, 3+ guardians sealed it, unsealed when they fell, taken, cracked into a tier II+ core");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearArea(); return true; }
        }
    }
}
