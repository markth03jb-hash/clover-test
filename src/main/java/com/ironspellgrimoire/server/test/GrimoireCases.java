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

/** Game tests (queued by GameTestCases.build): Grimoire. */
final class GrimoireCases {
    private GrimoireCases() {}


    // ------------------------------------------------------------------ the tests
    static final class SpellTest extends Test {
        public final AbstractSpell spell;
        public BlockState[] before; public Set<MobEffect> pe, de; public int fx0, msg0; public float mana0, hp0; public String castErr, bookId = "?";
        public SpellTest(AbstractSpell s) { super("spell " + s.getSpellId()); spell = s; }
        @Override public Class<?>[] roots() { return new Class<?>[]{spell.getClass()}; }
        public boolean skip;
        @Override public void start() {
            // a clean slate: the last spell's staged effects dropped and a fresh dummy (nothing still bound to the old
            // one - a chain, a burn, a mark), so only this spell's damage is counted
            cancelCast(); AstaFx.testDropScheduled(); clearArea(); resetPlayer(true);
            if (dummy != null) { dummy.discard(); dummy = null; }
            ensureDummy();
            // equip the grimoire this spell belongs to, fully mastered (else its lock or another grimoire stops it)
            String path = spell.getSpellResource().getPath();
            GrimoireMastery.Book owner = null;
            for (GrimoireMastery.Book b : GrimoireMastery.BOOKS) if (b.unlocks().containsKey(path)) { owner = b; break; }
            if (owner == null) { skip = true; info(name, "not in any grimoire (a form's or a union's version) - cast through its form, not tested alone"); return; }
            ItemStack book = new ItemStack(owner.item().get());
            bookId = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(book.getItem()).getPath();
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            book.getOrCreateTag().putBoolean("Ascended", true);
            final ItemStack bk = book;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            testBook = bk;
            before = snapshot(); pe = effects(p); de = effects(dummy);
            mana0 = MagicData.getPlayerMagicData(p).getMana(); hp0 = dummy == null ? 0 : dummy.getHealth();
            fx0 = AddonNetwork.fxSent; msg0 = FxBatch.messages;
            try { cast(spell); } catch (Throwable x) { castErr = (x.getCause() != null ? x.getCause() : x).toString(); }
            MagicData d = MagicData.getPlayerMagicData(p);
            castState = "cast returned " + lastCastResult + ", casting=" + d.isCasting() + " " + d.getCastingSpellId();
            if (!"true".equals(lastCastResult)) {
                try {
                    var cr = spell.canBeCastedBy(1, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, d, p);
                    castState += "; refused: " + cr.type + " " + (cr.message == null ? "" : cr.message.getString()) + " school=" + spell.getSchoolType().getId();
                } catch (Throwable x) { castState += "; " + x; }
            }
        }
        public String castState = "";
        public int lastAct, lastFx; public float lastHp;
        @Override public boolean tick(int t) {
            if (skip) return true;
            p.setHealth(p.getMaxHealth());
            // run at least 2 s, and longer (up to 5 s) while the spell is still drawing or hurting, so a long spell's
            // finisher counts in its damage; the effect count is judged per 3 s either way
            int fxNow = AddonNetwork.fxSent; float hpNow = dummy == null ? 0 : dummy.getHealth();
            if (fxNow != lastFx || hpNow != lastHp) { lastAct = t; lastFx = fxNow; lastHp = hpNow; }
            if (t < 40 || (t < 100 && t - lastAct < 12)) return false;
            cancelCast();
            int fx = (AddonNetwork.fxSent - fx0) * 60 / t;
            float spent = mana0 - MagicData.getPlayerMagicData(p).getMana(), dealt = dummy == null ? 0 : hp0 - dummy.getHealth();
            boolean ok = true;
            if (castErr != null) { fail(name, "threw while casting: " + castErr); ok = false; }
            String ch = changes(before);
            if (!ch.isEmpty()) { fail(name, "changed the world: " + ch); ok = false; }
            Set<MobEffect> np = effects(p), nd = effects(dummy);
            np.removeAll(pe); nd.removeAll(de);
            if (!np.isEmpty() || !nd.isEmpty()) { fail(name, "gave status effects: " + np + " " + nd); ok = false; }
            if (fx > 360) warn(name, "heavy: " + fx + " effect packets in 3 s (" + fx / 3 + "/s)");
            if (fx <= 1 && spent <= 0 && dealt <= 0) warn(name, "did nothing visible (no effects, no mana, no damage; " + castState + ") - it may need a target, a form or a condition");
            if (ok) pass(name, String.format("%d fx packets, %.0f mana, %.1f damage, %d messages, cd %d, book %s", fx, spent, dealt, FxBatch.messages - msg0, spell.getSpellCooldown(), bookId) + ", " + t + " ticks");
            // the balance survey (tools/balance.py): one line a page - what it dealt to the dummy, its mana, its cooldown
            int manaCost = 0; try { manaCost = spell.getManaCost(1); } catch (Throwable ignored) {}
            GameTests.results.add(String.format(java.util.Locale.ROOT, "BAL | %s | %s | %.1f | %d | %d | %s", spell.getSpellResource().getPath(), bookId, Math.max(0f, dealt), manaCost, spell.getSpellCooldown(), spell.getSchoolType().getId().getPath()));
            return true;
        }
    }

    /** The Blood Grimoire's mode: fill the gauge, transform, then every spell must come out as its ice move and hurt the dummy. */
    static final class IceTest extends Test {
        public IceTest() { super("blood: Scarlet Moon ice moveset"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BloodFx.class, IceFx.class}; }
        public final String[] names = {"crimson_edge", "hemorrhage", "sanguine_volley", "transfusion", "blood_pact", "red_tide", "thorned_veins", "crimson_bulwark", "exsanguinate", "moonfall", "ice_throne"};
        public BlockState[] before; public Set<MobEffect> pe, de; public final java.util.List<String> bad = new java.util.ArrayList<>(), done = new java.util.ArrayList<>();
        public float hp; public String err;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            before = snapshot(); pe = effects(p); de = effects(dummy);
            Moves.ends(p, BloodFx.MODE);   // the grimoire's own spell test may have left the Moon up
            BloodFx.setGauge(p, 0);
            BloodFx.scarletMoon(p, 10f);   // not full: must refuse
            if (Moves.inMode(p, BloodFx.MODE)) bad.add("transformed with an empty gauge");
            BloodFx.setGauge(p, BloodFx.MAX);
            try { BloodFx.scarletMoon(p, 10f); } catch (Throwable x) { err = x.toString(); }
        }
        @Override public boolean tick(int t) {
            p.setHealth(p.getMaxHealth());
            MagicData.getPlayerMagicData(p).setMana(1000);
            if (t == 40 && !Moves.inMode(p, BloodFx.MODE)) bad.add("the mode didn't start with a full gauge");
            int i = (t - 45) / 45;
            if (t >= 45 && (t - 45) % 45 == 0 && i < names.length) {
                ensureDummy();
                p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                hp = dummy.getHealth();
                float h0 = p.getHealth();
                try {
                    switch (i) {
                        case 0 -> BloodFx.crimsonEdge(p, 10f);
                        case 1 -> BloodFx.hemorrhage(p, 10f);
                        case 2 -> BloodFx.sanguineVolley(p, 10f);
                        case 3 -> BloodFx.transfusion(p, 10f);
                        case 4 -> BloodFx.bloodPact(p, 10f);
                        case 5 -> BloodFx.redTide(p, 10f);
                        case 6 -> BloodFx.thornedVeins(p, 10f);
                        case 7 -> BloodFx.crimsonBulwark(p, 10f);
                        case 8 -> BloodFx.exsanguinate(p, 10f);
                        case 9 -> { p.setXRot(15); BloodFx.scarletMoon(p, 10f); }
                        default -> IceFx.iceThrone(p, 10f);
                    }
                } catch (Throwable x) { bad.add(names[i] + " threw " + x); }
                if (p.getHealth() < h0) bad.add(names[i] + " cost health under the Moon");
            }
            if (t >= 45 && (t - 45) % 45 == 44 && i < names.length) {
                float dealt = hp - (dummy == null ? hp : dummy.getHealth());
                if (i != 4 && i != 7 && dealt <= 0) bad.add(names[i] + " did no damage to the dummy");
                done.add(names[i] + String.format(" %.0f", dealt));
            }
            if (t < 45 + names.length * 45 + 5) return false;
            if (err != null) bad.add("Scarlet Moon threw " + err);
            String ch = changes(before);
            if (!ch.isEmpty()) bad.add("changed the world: " + ch);
            Set<MobEffect> np = effects(p), nd = effects(dummy);
            np.removeAll(pe); nd.removeAll(de);
            if (!np.isEmpty() || !nd.isEmpty()) bad.add("gave status effects: " + np + " " + nd);
            if (bad.isEmpty()) pass(name, "damage dealt: " + String.join(", ", done));
            else fail(name, String.join("; ", bad));
            Moves.ends(p, BloodFx.MODE);
            return true;
        }
    }

    /** The Gravity and Sound Grimoires: every spell cast straight at the dummy; the attacks must hurt it, none may throw,
     *  change the world or give status effects. Close-range spells get the dummy brought in to 2.5 blocks. */
    /** A grimoire stays with its mage through death; nothing else does. */
    static final class KeepGrimoireTest extends Test {
        public KeepGrimoireTest() { super("death: the grimoire stays, nothing else; soulbound"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{KeepGrimoire.class, Soulbound.class}; }
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            List<String> bad = new java.util.ArrayList<>();
            ItemStack worn = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get());
            worn.getOrCreateTag().putString("isg_test_mark", "worn");
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, worn));
            p.getInventory().clearContent();
            p.getInventory().setItem(3, new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get()));
            p.getInventory().setItem(5, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            p.getInventory().setItem(6, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            boolean keep = p.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
            p.level().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(false, p.getServer());
            KeepGrimoire.onDeath(new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().generic()));
            if (KeepGrimoire.ours(BookTree.book(p))) bad.add("the worn grimoire was still in the slot at death (it would drop)");
            if (!p.getInventory().getItem(3).isEmpty()) bad.add("the carried grimoire was still in the inventory at death");
            if (p.getInventory().getItem(5).getCount() != 7 || p.getInventory().getItem(6).isEmpty()) bad.add("other items were taken - they must drop as usual");
            int n = KeepGrimoire.restore(p);
            if (n != 2) bad.add("restored " + n + " grimoires, not 2");
            ItemStack back = BookTree.book(p);
            if (!back.is(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get()) || !"worn".equals(back.getOrCreateTag().getString("isg_test_mark"))) bad.add("the worn grimoire didn't come back to the spellbook slot with its data");
            boolean bound = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get())) bound = true;
            if (!bound) bad.add("the carried grimoire didn't come back to the inventory");
            if (KeepGrimoire.restore(p) != 0) bad.add("a second restore gave books again (duplication)");
            // soulbound: someone else's book won't answer; an unbound one binds to its first wearer
            ItemStack theirs = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get());
            Soulbound.testOwner(theirs, java.util.UUID.randomUUID(), "Someone Else");
            if (!p.isCreative() && Soulbound.mayUse(p, theirs)) bad.add("another mage's soulbound grimoire still answers");
            ItemStack fresh = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get());
            Soulbound.testBind(fresh, p);
            if (!p.getUUID().equals(Soulbound.owner(fresh)) || !Soulbound.mayUse(p, fresh)) bad.add("a grimoire didn't bind to its first wearer");
            p.level().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(keep, p.getServer());
            p.getInventory().clearContent();
            if (bad.isEmpty()) pass(name, "worn and carried grimoires kept and returned; diamonds and sword left to drop; no duplicates");
            else fail(name, String.join("; ", bad));
        }
        @Override public boolean tick(int t) { return true; }
    }

    static final class BookMovesTest extends Test {
        public final String book; public final java.util.function.Supplier<net.minecraft.world.item.Item> item;
        public final String[] names; public final java.util.List<java.util.function.BiConsumer<ServerPlayer, Float>> moves; public final java.util.Set<String> quiet, close;
        public BookMovesTest(String book, java.util.function.Supplier<net.minecraft.world.item.Item> item, Class<?> root, Object... spec) {
            super(book + ": every move");
            this.book = book; this.item = item; this.root = root;
            java.util.List<String> n = new java.util.ArrayList<>(); moves = new java.util.ArrayList<>(); quiet = new java.util.HashSet<>(); close = new java.util.HashSet<>();
            for (int i = 0; i < spec.length; i += 3) {
                String nm = (String) spec[i];
                n.add(nm);
                @SuppressWarnings("unchecked") java.util.function.BiConsumer<ServerPlayer, Float> f = (java.util.function.BiConsumer<ServerPlayer, Float>) spec[i + 1];
                moves.add(f);
                String flag = (String) spec[i + 2];
                if (flag.contains("q")) quiet.add(nm);
                if (flag.contains("c")) close.add(nm);
            }
            names = n.toArray(new String[0]);
        }
        public final Class<?> root;
        @Override public Class<?>[] roots() { return new Class<?>[]{root}; }
        public BlockState[] before; public Set<MobEffect> pe, de; public final java.util.List<String> bad = new java.util.ArrayList<>(), done = new java.util.ArrayList<>();
        public float hp; public String castNote = "";
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack bk = new ItemStack(item.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
            before = snapshot(); pe = effects(p); de = effects(dummy);
        }
        @Override public boolean tick(int t) {
            p.setHealth(p.getMaxHealth());
            MagicData.getPlayerMagicData(p).setMana(1000);
            int i = (t - 1) / 50;
            if ((t - 1) % 50 == 0 && i < names.length) {
                ensureDummy();
                p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                if (close.contains(names[i])) dummy.teleportTo(home.x, home.y, home.z + 2.5);
                hp = dummy.getHealth();
                net.minecraft.world.entity.LivingEntity seen = FxUtil.aimed(p, 28, 12);
                castNote = String.format("at cast: aimed %s, sees dummy %s, %d near, look %.2f %.2f %.2f", seen == null ? "nothing" : seen == dummy ? "the dummy" : seen.getName().getString(),
                        dummy != null && p.hasLineOfSight(dummy), sl().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(28), x -> x != p).size(), p.getLookAngle().x, p.getLookAngle().y, p.getLookAngle().z);
                try { moves.get(i).accept(p, 10f); } catch (Throwable x) { bad.add(names[i] + " threw " + x); }
            }
            if ((t - 1) % 50 == 49 && i < names.length) {
                float dealt = hp - (dummy == null ? hp : dummy.getHealth());
                if (!quiet.contains(names[i]) && dealt <= 0) bad.add(names[i] + " did no damage to the dummy [" + castNote + "]" + (dummy == null ? " (no dummy)" : String.format(" (dummy at %.1f %.1f %.1f, alive %s, hp %.0f, invuln %d; player yaw %.0f pitch %.0f at %.1f %.1f %.1f)", dummy.getX() - home.x, dummy.getY() - home.y, dummy.getZ() - home.z, dummy.isAlive(), dummy.getHealth(), dummy.invulnerableTime, p.getYRot(), p.getXRot(), p.getX() - home.x, p.getY() - home.y, p.getZ() - home.z)));
                done.add(names[i] + String.format(" %.0f", dealt));
            }
            if (t < names.length * 50 + 10) return false;
            String ch = changes(before);
            if (!ch.isEmpty()) bad.add("changed the world: " + ch);
            Set<MobEffect> np = effects(p), nd = effects(dummy);
            np.removeAll(pe); nd.removeAll(de);
            if (!np.isEmpty() || !nd.isEmpty()) bad.add("gave status effects: " + np + " " + nd);
            if (bad.isEmpty()) pass(name, "damage dealt: " + String.join(", ", done));
            else fail(name, String.join("; ", bad));
            Moves.ends(p, GravityFx.MODE); Moves.ends(p, SoundFx.MODE); Moves.ends(p, SoundFx.BARRIER); Moves.ends(p, InkFx.MODE); Moves.ends(p, ErrorFx.MODE); Moves.ends(p, TreasureFx.MODE); Moves.ends(p, TreasureFx.AEGIS); Moves.ends(p, ChainFx.MODE); Moves.ends(p, HunterFx.MODE); Moves.ends(p, VoidFx.MODE); Moves.ends(p, VoidFx.ABSENCE); Moves.ends(p, GamblerFx.MODE); Moves.ends(p, GamblerFx.INSURED); Moves.ends(p, TarotFx.MODE); Moves.ends(p, TarotFx.READ); Moves.ends(p, AbyssFx.MODE); Moves.ends(p, MechFx.MODE); Moves.ends(p, MechFx.PLATING); Moves.ends(p, WeatherFx.MODE); Moves.ends(p, WeatherFx.FOG_BANK); Moves.ends(p, OverdriveFx.MODE); Moves.ends(p, ShadowFx.MODE); Moves.ends(p, SlashFx.CARNIVAL); ShadowArmy.recallAll(p);
            return true;
        }
    }

    /** The Blood Grimoire's paths: every spell cast both ways (a mastered book) - nothing may throw, change the world or give effects. */
    /** Hunter's Ascension (the Shadow Grimoire): levels and points, stats as attribute bonuses, the Daily Trial, the
     *  Market, and a Reckoning that spawns its waves, cleans them up and breaks nothing. */
    /** The Hunger Blade: growing swords (in order, for Growth), the four carried and switching, no changing them in a
     *  fight, the blade kept to the main hand, kills feeding it, the moods' modifiers, the starved bite, the throw coming back. */
    static final class HungerTest extends Test {
        public HungerTest() { super("hunger: the blade"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{HungerFx.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public net.minecraft.world.entity.monster.Zombie prey;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.HUNGER_GRIMOIRE.get());
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            HungerFx.testReset(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            before = snapshot();
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {   // drawing it, and its stats
                    HungerFx.draw(p, 10f);
                    if (!HungerFx.drawn(p)) bad.add("Draw didn't put the blade in the hand");
                    if ((HungerFx.testTaught(p) & 1) == 0) bad.add("the first Draw taught nothing");
                    else if (com.ironspellgrimoire.item.HungerBladeItem.form(p.getMainHandItem()) != 0) bad.add("the first blade isn't the Fang");
                    // its damage (the player's attribute only catches up next tick, so the item's own modifier)
                    double add = p.getMainHandItem().getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                            .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum();
                    if (Math.abs(add + 1 - HungerFx.DMG[0]) > 0.01) bad.add("the Fang's damage is " + (add + 1));
                    HungerFx.draw(p, 10f);
                    if (HungerFx.drawn(p)) bad.add("Draw again didn't put it away");
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
                    HungerFx.draw(p, 10f);
                    if (!p.getMainHandItem().is(net.minecraft.world.item.Items.STICK)) bad.add("Draw replaced what the hand held");
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
                if (t == 4) {   // growing: in order, and for Growth
                    HungerFx.handle(p, 1, 1);
                    if (HungerFx.unlocked(p, 1)) bad.add("Gnaw grew with no Growth");
                    HungerFx.testGrowth(p, 1000);
                    HungerFx.handle(p, 1, 3);
                    if (HungerFx.unlocked(p, 3)) bad.add("the Marrow Cleaver grew before the Maw Blade");
                    HungerFx.handle(p, 1, 1); HungerFx.handle(p, 1, 2); HungerFx.handle(p, 1, 3); HungerFx.handle(p, 1, 4);
                    for (int f : new int[]{1, 2, 3, 4}) if (!HungerFx.unlocked(p, f)) bad.add(HungerFx.NAMES[f] + " didn't grow");
                    int spent = 1000 - HungerFx.growth(p), want = HungerFx.COST[2] + HungerFx.COST[3] + HungerFx.COST[4] + HungerFx.COST[5];
                    if (spent != want) bad.add("growing four swords cost " + spent + ", not " + want);
                    HungerFx.handle(p, 1, 9);
                    if (HungerFx.unlocked(p, 9)) bad.add("the Prism Rapier grew without the Shard Blade");
                    // a hybrid: only with an ascended sword of both its paths
                    HungerFx.handle(p, 1, 23);
                    if (HungerFx.unlocked(p, 23)) bad.add("the Fossil Prism grew without an ascended Crystal sword");
                    if (HungerFx.canGrow(1 | (1 << 5), 23)) bad.add("canGrow lets a hybrid grow from one path");
                    if (!HungerFx.canGrow((1 << 5) | (1 << 12), 23)) bad.add("canGrow refuses the Fossil Prism with both ascended swords");
                }
                if (t == 6) {   // four carried; a fifth replaces; switching changes the held sword
                    HungerFx.testCalm(p);
                    HungerFx.handle(p, 1, 5);   // the Ossuary Colossus: the slots are full, it isn't carried yet
                    HungerFx.handle(p, 3, 1 * 100 + 5);
                    HungerFx.testHold(p, 0);
                    HungerFx.handle(p, 2, 1);
                    if (com.ironspellgrimoire.item.HungerBladeItem.form(p.getMainHandItem()) != 5) bad.add("switching to slot 2 didn't give the Ossuary Colossus (got " + com.ironspellgrimoire.item.HungerBladeItem.form(p.getMainHandItem()) + ")");
                    if (HungerFx.current(p) != 5) bad.add("the current sword isn't the Colossus");
                    HungerFx.handle(p, 3, 2 * 100 + 5);   // already carried: swaps
                    int carried = 0;
                    for (int s = 0; s < 4; s++) if (HungerFx.testLoadAt(p, s) == 5) carried++;
                    if (carried != 1) bad.add("one sword carried in " + carried + " slots");
                    HungerFx.handle(p, 3, 0 * 100 + 22);
                    if (HungerFx.testLoadAt(p, 0) == 22) bad.add("a sword not grown went into a slot");
                    // never in a fight
                    p.hurt(p.damageSources().generic(), 1f);
                    int was = HungerFx.testLoadAt(p, 3);
                    HungerFx.handle(p, 3, 3 * 100 + 1);
                    if (HungerFx.testLoadAt(p, 3) != was) bad.add("the swords changed in a fight");
                    p.setHealth(p.getMaxHealth());
                }
                if (t == 8) {   // the blade lives only in the main hand
                    var inv = p.getInventory();
                    inv.setItem(5, com.ironspellgrimoire.item.HungerBladeItem.of(com.ironspellgrimoire.registry.AddonItemRegistry.HUNGER_BLADE.get(), 3));
                }
                if (t == 10) {
                    if (HungerFx.isBlade(p.getInventory().getItem(5)) && p.getInventory().selected != 5) bad.add("a blade stayed in another slot");
                    // a kill with the blade feeds it
                    HungerFx.testGrowth(p, 0); HungerFx.testHunger(p, 20f);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    HungerFx.testHold(p, 2);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    prey = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                    if (prey != null) {
                        prey.moveTo(home.x, home.y, home.z + 1.5, 180, 0); prey.setNoAi(true);
                        sl().addFreshEntity(prey);
                        prey.setHealth(1);
                        prey.hurt(p.damageSources().playerAttack(p), 50f);
                    }
                }
                if (t == 12) {
                    if (prey != null && prey.isAlive()) { bad.add("the zombie survived"); prey.discard(); }
                    if (HungerFx.growth(p) <= 0) bad.add("a kill gave no Growth");
                    if (HungerFx.hunger(p) <= 20f) bad.add("a kill didn't feed the blade");
                    if (HungerFx.bondXp(p) <= 0) bad.add("a kill built no Bond");
                    // devour: a sneak-strike on a foe near death eats it whole, for double Growth
                    int g0 = HungerFx.growth(p);
                    prey = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                    if (prey != null) {
                        prey.moveTo(home.x, home.y, home.z + 1.5, 180, 0); prey.setNoAi(true);
                        sl().addFreshEntity(prey);
                        prey.setHealth(2.5f);
                        p.setShiftKeyDown(true);
                        prey.hurt(p.damageSources().playerAttack(p), 1f);
                        p.setShiftKeyDown(false);
                        if (prey.isAlive()) { bad.add("devour didn't eat a zombie at 2.5 health"); prey.discard(); }
                        else if (HungerFx.growth(p) - g0 < 2 * Math.max(1, Math.round(prey.getMaxHealth() / 8f))) bad.add("devour gave " + (HungerFx.growth(p) - g0) + " Growth, not double");
                    }
                    // a parry in time takes most of a blow
                    p.setHealth(p.getMaxHealth());
                    HungerFx.testParry(p);
                    float before = p.getHealth();
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().mobAttack(dummy), 10f);
                    float took = before - p.getHealth();
                    if (took > 3f) bad.add(String.format("a parry let %.1f of 10 through", took));
                    p.setHealth(p.getMaxHealth());
                    // moods: well fed - faster swings; starved - harder hits and a bite that never takes the last of you
                    HungerFx.testHunger(p, 90f);
                }
                if (t == 36) {   // (over a full second after: the mood is applied once a second)
                    var sp = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
                    if (sp == null || sp.getModifier(HungerFx.FED_SPD) == null) bad.add("well fed gave no faster swings");
                    HungerFx.testHunger(p, 2f);
                    p.setHealth(3.5f);
                }
                if (t == 24) {
                    HungerFx.testBond(p, 140);
                    p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
                }
                if (t == 50) {
                    if (!HungerFx.isBlade(p.getOffhandItem())) bad.add("no twin in the off hand at Bond 4");
                    HungerFx.testBond(p, 0);
                }
                if (t == 74) {
                    if (HungerFx.isBlade(p.getOffhandItem())) bad.add("the twin stayed below Bond 4");
                    // sheathed: put away, it hangs at the hip
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
                if (t == 78) {
                    if (HungerFx.testLook(p) < 0) bad.add("nothing sheathed at the hip with the blade put away");
                    HungerFx.testHold(p, 2);
                    // sulking: left starved a minute, it won't come at once
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    HungerFx.testStarvedFor(p, 70);
                    HungerFx.draw(p, 10f);
                    if (HungerFx.drawn(p)) bad.add("a sulking blade came at once");
                }
                if (t == 144) {
                    if (!HungerFx.drawn(p)) bad.add("the sulking blade never came");
                    HungerFx.testStarvedFor(p, 0);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    HungerFx.testHold(p, 2);
                    p.tickCount = (p.tickCount / 20) * 20 + 19;   // the once-a-second mood check comes next tick, not maybe after the look at t 162
                }
                if (t == 162) {
                    var dm = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (dm == null || dm.getModifier(HungerFx.HUNGRY_DMG) == null) bad.add("starved gave no harder hits");
                    if (p.getHealth() < 3.4f) bad.add("the starved bite took the player below 4 health");
                    p.setHealth(p.getMaxHealth());
                    HungerFx.testHunger(p, 60f);
                    // the throw: away and back into the hand
                    HungerFx.testBond(p, 140);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    p.setShiftKeyDown(true);
                    HungerFx.gnash(p, 10f);
                    p.setShiftKeyDown(false);
                    if (HungerFx.drawn(p)) bad.add("the throw left the blade in the hand");
                }
                if (t == 204) {   // 42 ticks after the throw: it's long back
                    if (!HungerFx.drawn(p)) bad.add("the thrown blade didn't come back to the hand (main hand: " + p.getMainHandItem() + ")");
                    if (!sl().getEntitiesOfClass(com.ironspellgrimoire.entity.ThrownHungerBlade.class, p.getBoundingBox().inflate(40)).isEmpty()) bad.add("a thrown blade is still out");
                }
                if (t == 206) {   // Bond 10 and the titles
                    HungerFx.testBond(p, 1000);
                    if (HungerFx.bond(p) != 10) bad.add("1000 bond XP gave Bond " + HungerFx.bond(p));
                    HungerFx.testDevours(p, 50);
                    int tt = HungerFx.testTitles(p);
                    if ((tt & 1) == 0) bad.add("50 devours didn't earn Glutton");
                    if ((tt & 8) == 0) bad.add("Bond 10 didn't earn Bloodbound");
                    HungerFx.handle(p, 4, 0);
                    if (HungerFx.testTitle(p) != 0) bad.add("couldn't wear Glutton");
                    HungerFx.handle(p, 4, 99);
                    if (HungerFx.testTitle(p) != -1) bad.add("couldn't take a title off");
                }
                if (t == 210) {
                    if (!HungerFx.drawn(p)) bad.add("Bond 10 or the titles took the blade out of the hand (main hand: " + p.getMainHandItem() + ")");
                    // the book taken off: the blade goes with it
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, ItemStack.EMPTY));
                }
                if (t == 212) {
                    if (HungerFx.drawn(p)) bad.add("the blade stayed after the book was taken off");
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, "drew, grew, carried, switched, fed, moods, threw and caught");
                    else fail(name, String.join("; ", bad));
                    HungerFx.testReset(p);
                    return true;
                }
            } catch (Throwable x) { fail(name, "threw " + x); return true; }
            return false;
        }
    }

    /** The Architect of Ruin: building, neighbours, levels and blueprints, passives, the garrison, Siege Mode's walls
     *  (solid, breakable by foes but not by you, giving way if you're pushed in), the Keepsake and the Ward Sigil,
     *  and that everything is cleared and nothing touches a block. */
    static final class ArchitectTest extends Test {
        public ArchitectTest() { super("architect: the fortress"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{FortressFx.class, FortressSiege.class, FortressSpells.class, com.ironspellgrimoire.entity.FortressWall.class,
                com.ironspellgrimoire.entity.FortressTower.class, com.ironspellgrimoire.entity.FortressDefender.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public com.ironspellgrimoire.entity.FortressWall probe;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ARCHITECT_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            FortressFx.testReset(p);
            FortressSpells.testClear();
            before = snapshot();
        }
        @Override public boolean tick(int t) {
            try {
                MagicData.getPlayerMagicData(p).setMana(1000);
                p.setHealth(p.getMaxHealth());
                if (t == 2) {   // fresh, building, Stone, locked rooms, the plan's edge
                    if (FortressFx.level(p) != 1 || FortressFx.gridSize(p) != 3 || FortressFx.stone(p) != 0) bad.add("a fresh fortress isn't level 1, 3x3, no Stone");
                    FortressFx.handle(p, 1, FortressFx.BARRACKS * 100 + 0);
                    if (FortressFx.built(p, FortressFx.BARRACKS)) bad.add("built the Barracks with no Stone");
                    FortressFx.testStone(p, 2000);
                    FortressFx.handle(p, 1, FortressFx.BARRACKS * 100 + 0);
                    if (FortressFx.roomLevel(p, FortressFx.BARRACKS) != 1) bad.add("couldn't build the Barracks with Stone");
                    if (FortressFx.stone(p) != 2000 - FortressFx.COST[0]) bad.add("building cost " + (2000 - FortressFx.stone(p)) + " Stone, not " + FortressFx.COST[0]);
                    if (FortressFx.testSlots(p)[0] != FortressFx.BARRACKS) bad.add("the first room didn't fill the first Room page");
                    FortressFx.handle(p, 1, FortressFx.FORGE * 100 + 1);
                    if (FortressFx.built(p, FortressFx.FORGE)) bad.add("built the Forge without its blueprint");
                    FortressFx.handle(p, 1, FortressFx.ARMOURY * 100 + 3);
                    if (FortressFx.built(p, FortressFx.ARMOURY)) bad.add("built outside the 3x3 plan");
                    FortressFx.testUnlockAll(p);
                    FortressFx.handle(p, 1, FortressFx.FORGE * 100 + 1);
                    FortressFx.handle(p, 1, FortressFx.ARMOURY * 100 + 2);
                    if (!FortressFx.paired(p, FortressFx.FORGE, FortressFx.ARMOURY)) bad.add("the Forge and Armoury side by side don't pair");
                    FortressFx.handle(p, 2, 2 * 100 + 6);   // the Armoury moves below the Barracks (cell 6 is row 1, col 1: below the Forge)
                    if (FortressFx.testCell(p, FortressFx.ARMOURY) != 6) bad.add("couldn't move the Armoury");
                    if (!FortressFx.paired(p, FortressFx.FORGE, FortressFx.ARMOURY)) bad.add("the Forge and Armoury one above the other don't pair");
                    FortressFx.handle(p, 2, 6 * 100 + 8);
                    if (!FortressFx.paired(p, FortressFx.FORGE, FortressFx.ARMOURY) || FortressFx.testCell(p, FortressFx.ARMOURY) != 8) {}   // cell 8 is row 1, col 3: off the plan, so it stays
                    if (FortressFx.testCell(p, FortressFx.ARMOURY) == 8) bad.add("moved a room off the plan");
                    int s0 = FortressFx.stone(p);
                    FortressFx.handle(p, 1, FortressFx.BARRACKS * 100 + 0);
                    if (FortressFx.roomLevel(p, FortressFx.BARRACKS) != 2 || s0 - FortressFx.stone(p) != FortressFx.COST[1]) bad.add("upgrading the Barracks didn't make it level 2 for " + FortressFx.COST[1]);
                    if (FortressSiege.cap(p) != 6) bad.add("Barracks 2 gives a garrison of " + FortressSiege.cap(p) + ", not 6");
                    for (int k = 0; k < 6; k++) FortressFx.handle(p, 1, FortressFx.BARRACKS * 100);
                    if (FortressFx.roomLevel(p, FortressFx.BARRACKS) != 5) bad.add("the Barracks went past level 5 or stopped short (" + FortressFx.roomLevel(p, FortressFx.BARRACKS) + ")");
                    FortressFx.handle(p, 3, 1 * 100 + FortressFx.FORGE + 1);
                    if (FortressFx.testSlots(p)[1] != FortressFx.FORGE) bad.add("couldn't put the Molten Bolt on Room page 2");
                    FortressFx.handle(p, 3, 2 * 100 + FortressFx.FORGE + 1);
                    int[] sl = FortressFx.testSlots(p);
                    if (sl[1] == FortressFx.FORGE && sl[2] == FortressFx.FORGE) bad.add("one spell sat on two Room pages");
                    FortressFx.handle(p, 3, 3 * 100 + FortressFx.CHAPEL + 1);
                    if (FortressFx.testSlots(p)[3] == FortressFx.CHAPEL) bad.add("a room not built went on a Room page");
                }
                if (t == 4) {   // levels: a blueprint each, the plan grows
                    FortressFx.testReset(p);
                    int bp0 = Integer.bitCount(FortressFx.testBlueprints(p));
                    FortressFx.addXp(p, FortressFx.need(1) + FortressFx.need(2) + FortressFx.need(3) + 1);
                    if (FortressFx.level(p) != 4) bad.add("XP for three levels gave level " + FortressFx.level(p));
                    if (Integer.bitCount(FortressFx.testBlueprints(p)) != bp0 + 3) bad.add("three levels gave " + (Integer.bitCount(FortressFx.testBlueprints(p)) - bp0) + " blueprints, not 3");
                    if (FortressFx.gridSize(p) != 4) bad.add("level 4's plan isn't 4x4");
                    FortressFx.testLevel(p, 8);
                    if (FortressFx.gridSize(p) != 5) bad.add("level 8's plan isn't 5x5");
                    FortressFx.testRoot(p).putIntArray("grid", new int[]{99, -7, 3, 0, 1000, 11, 11});   // a broken save
                    FortressFx.testRoot(p);
                    if (FortressFx.builtCount(p) != 0) bad.add("a broken saved plan wasn't cleared");
                }
                if (t == 6) {   // passives while worn, gone when the book is off
                    FortressFx.testReset(p); FortressFx.testUnlockAll(p); FortressFx.testStone(p, 1000);
                    FortressFx.handle(p, 1, FortressFx.ARMOURY * 100);
                    FortressFx.handle(p, 1, FortressFx.LIBRARY * 100 + 1);
                    var ad = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    var mm = p.getAttribute(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get());
                    if (ad.getModifiers().stream().noneMatch(m -> m.getName().equals("Armoury"))) bad.add("the Armoury's passive isn't on");
                    if (mm.getModifiers().stream().noneMatch(m -> m.getName().equals("Library"))) bad.add("the Library's passive isn't on");
                    ItemStack held = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, ItemStack.EMPTY));
                    FortressFx.refreshPassives(p);
                    if (ad.getModifiers().stream().anyMatch(m -> m.getName().equals("Armoury"))) bad.add("the Armoury's passive stayed with the book off");
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, held));
                    FortressFx.refreshPassives(p);
                }
                if (t == 8) {   // banners and the garrison's limit
                    FortressFx.testReset(p);
                    for (int k = 0; k < 6; k++) FortressSiege.testBanner(p, k % 2 == 0 ? "minecraft:zombie" : "minecraft:skeleton");
                    for (int k = 0; k < 6; k++) FortressFx.handle(p, 4, 0);
                    if (FortressSiege.testGarrison(p) != 4) bad.add("the garrison took " + FortressSiege.testGarrison(p) + " with room for 4");
                    if (FortressSiege.roleOf("minecraft:skeleton") != com.ironspellgrimoire.entity.FortressDefender.ARCHER) bad.add("a skeleton isn't an Archer");
                    if (FortressSiege.roleOf("minecraft:ravager") != com.ironspellgrimoire.entity.FortressDefender.BRUTE) bad.add("a ravager isn't a Brute");
                    FortressSiege.testKills(p, 1, 200);
                    if (FortressSiege.rankOf(200) != 3) bad.add("200 kills isn't Captain");
                }
                if (t == 10) {   // Siege Mode: walls, a gate, towers, the garrison out
                    FortressFx.testClearCds(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    FortressFx.siegePage(p, 10);
                    if (!FortressSiege.active(p)) bad.add("Siege Mode didn't start");
                    int w = FortressSiege.testWalls(p);
                    if (w < 30) bad.add("Siege Mode raised " + w + " wall blocks (a 6-wide ring has 41)");
                    if (FortressSiege.testTowers(p) < 2) bad.add("Siege Mode raised " + FortressSiege.testTowers(p) + " towers, not at least 2");
                    if (FortressSiege.testDefenders(p) != 4) bad.add(FortressSiege.testDefenders(p) + " defenders came out, not the garrison's 4");
                    FortressFx.siegePage(p, 10);
                    if (FortressSiege.testWalls(p) != w) bad.add("a second Siege Mode stacked another ring");
                    long gates = FortressSiege.testWallList(p).stream().filter(x -> x.kind() == com.ironspellgrimoire.entity.FortressWall.GATE).count();
                    if (gates != 1) bad.add(gates + " gatehouses, not 1");
                    for (var x : FortressSiege.testWallList(p)) {
                        if (x.kind() == com.ironspellgrimoire.entity.FortressWall.WALL && probe == null) probe = x;
                        if (x.shouldBeSaved()) { bad.add("a wall would be saved with the world"); break; }
                    }
                    if (probe == null) bad.add("no wall block to test");
                    else {
                        if (!probe.canBeCollidedWith()) bad.add("a wall isn't solid");
                        float h0 = probe.hp();
                        probe.hurt(p.damageSources().playerAttack(p), 10);
                        if (probe.hp() != h0) bad.add("the player knocked down their own wall");
                        probe.hurt(dummy.damageSources().mobAttack(dummy), 10);
                        if (probe.hp() >= h0) bad.add("a foe couldn't damage a wall");
                    }
                }
                if (t == 12 && probe != null && probe.isAlive()) p.teleportTo(sl(), probe.getX(), probe.getY(), probe.getZ(), 0f, 0f);   // pushed into a wall
                if (t == 20) {
                    if (probe != null && probe.isAlive()) bad.add("a wall didn't give way with its owner inside it");
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    // the Keepsake and the Ward Sigil
                    FortressFx.testReset(p); FortressFx.testUnlockAll(p); FortressFx.testStone(p, 1000);
                    FortressFx.handle(p, 1, FortressFx.RELIQUARY * 100);
                    FortressFx.castRoom(p, FortressFx.RELIQUARY);
                    // (the harness zeroes every blow to the test player, so the two are asked directly)
                    float kept = FortressSpells.keepsake(p, 500);
                    if (Math.abs(kept - (p.getHealth() - 1)) > 0.01f) bad.add("the Keepsake let a killing blow of 500 through as " + kept);
                    if (FortressFx.testRoot(p).getLong("keep") != 0) bad.add("the Keepsake wasn't used up");
                    if (FortressSpells.keepsake(p, 500) != 500) bad.add("the Keepsake saved twice");
                    p.setHealth(p.getMaxHealth());
                    FortressFx.handle(p, 1, FortressFx.RUNE_VAULT * 100 + 1);
                    FortressFx.castRoom(p, FortressFx.RUNE_VAULT);
                    float took = FortressSpells.ward(p, 10);
                    if (Math.abs(took - 6f) > 0.01f) bad.add("the Ward Sigil turned a hit of 10 into " + took + ", not 6");
                    if (FortressSpells.ward(dummy, 10) != 10) bad.add("the Ward Sigil softened a foe's hit");
                    p.setHealth(p.getMaxHealth());
                }
                if (t == 22) {   // everything goes at once when it ends
                    FortressFx.testClearCds(p);
                    FortressFx.siegePage(p, 10);
                    FortressSiege.endAll(p, false);
                    long left = sl().getEntities((Entity) null, new AABB(home, home).inflate(40), e -> e.isAlive() && (e instanceof com.ironspellgrimoire.entity.FortressWall
                            || e instanceof com.ironspellgrimoire.entity.FortressTower || e instanceof com.ironspellgrimoire.entity.FortressDefender)).size();
                    if (left > 0) bad.add(left + " fortress pieces stayed after the siege ended");
                }
                if (t == 24) {
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, "built, paired, moved, upgraded, levelled, passives, garrison, siege, walls, keepsake, sigil, cleared");
                    else fail(name, String.join("; ", bad));
                    FortressFx.testReset(p);
                    FortressSpells.testClear();
                    return true;
                }
            } catch (Throwable x) { fail(name, "threw " + x); FortressFx.testReset(p); return true; }
            return false;
        }
    }

    /** The Architect of Ruin's siege shapes, the garrison's orders, overcharging a tower, breaches, prestige and the
     *  prestige rooms - and nothing changed in the world. */
    static final class ArchitectCommandTest extends Test {
        public ArchitectCommandTest() { super("architect: shapes, orders, prestige"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{FortressFx.class, FortressSiege.class, FortressSpells.class, com.ironspellgrimoire.entity.FortressWall.class,
                com.ironspellgrimoire.entity.FortressTower.class, com.ironspellgrimoire.entity.FortressDefender.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public com.ironspellgrimoire.entity.FortressTower charged;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ARCHITECT_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            FortressFx.testReset(p);
            FortressSpells.testClear();
            before = snapshot();
        }
        public void fresh(int garrison) {
            FortressSiege.endAll(p, false);
            FortressFx.testReset(p); FortressFx.testUnlockAll(p); FortressFx.testStone(p, 100000); FortressFx.testClearCds(p);
            for (int k = 0; k < garrison; k++) { FortressSiege.testBanner(p, "minecraft:zombie"); FortressFx.handle(p, 4, 0); }
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            p.setYRot(0); p.setXRot(0);
        }
        public int gates() { return (int) FortressSiege.testWallList(p).stream().filter(x -> x.isAlive() && x.kind() == com.ironspellgrimoire.entity.FortressWall.GATE).count(); }
        @Override public boolean tick(int t) {
            try {
                MagicData.getPlayerMagicData(p).setMana(1000);
                p.setHealth(p.getMaxHealth());
                if (t == 2) {   // the three shapes, sneak to switch, the Citadel always a ring
                    fresh(0);
                    FortressFx.siegePage(p, 10);
                    int ringWalls = FortressSiege.testWalls(p), ringTowers = FortressSiege.testTowers(p);
                    if (ringWalls < 30 || gates() != 1 || ringTowers < 2) bad.add("Ring: " + ringWalls + " walls, " + gates() + " gates, " + ringTowers + " towers");
                    fresh(0);
                    p.setShiftKeyDown(true);
                    FortressFx.siegePage(p, 10);
                    p.setShiftKeyDown(false);
                    if (FortressSiege.active(p)) bad.add("sneak-casting Siege Mode cast it instead of switching the shape");
                    if (FortressFx.shape(p) != FortressFx.LINE) bad.add("sneak-casting Siege Mode didn't switch Ring to Line (shape " + FortressFx.shape(p) + ")");
                    FortressFx.siegePage(p, 10);
                    int lw = FortressSiege.testWalls(p), lt = FortressSiege.testTowers(p);
                    if (lw < 10 || lw > 13 || gates() != 0 || lt < 2 || lt > 3) bad.add("Line: " + lw + " walls, " + gates() + " gates, " + lt + " towers (want 13, 0, 2-3)");
                    var any = FortressSiege.testWallList(p).stream().filter(x -> x.isAlive()).findFirst();
                    if (any.isPresent() && Math.abs(any.get().hp() - FortressSiege.wallHp(p, false) * 1.25f) > 0.01f) bad.add("the Line's walls aren't 25% tougher");
                    for (var x : FortressSiege.testWallList(p)) if (x.isAlive() && x.getZ() < home.z) { bad.add("the Line's wall stands behind you, not in front"); break; }
                    FortressSiege.endAll(p, false); FortressFx.testClearCds(p);
                    FortressFx.handle(p, 10, FortressFx.HORSESHOE);
                    FortressFx.siegePage(p, 10);
                    int hw = FortressSiege.testWalls(p), ht = FortressSiege.testTowers(p);
                    if (hw < 25 || hw > 33 || gates() != 0 || ht < 3 || ht > 5) bad.add("Horseshoe: " + hw + " walls, " + gates() + " gates, " + ht + " towers (want 33, 0, 3-5)");
                    for (var x : FortressSiege.testWallList(p)) if (x.isAlive() && x.getZ() < home.z - 5) { bad.add("the Horseshoe isn't open behind you"); break; }
                    FortressSiege.endAll(p, false); FortressFx.testClearCds(p);
                    FortressFx.testLevel(p, 10);
                    FortressFx.handle(p, 10, FortressFx.LINE);
                    FortressFx.citadelPage(p, 10);
                    if (!FortressSiege.active(p) || gates() != 1) bad.add("the Citadel wasn't a ring with its gate (" + gates() + " gates)");
                    FortressSiege.endAll(p, false);
                }
                if (t == 4) {   // the orders
                    fresh(4);
                    FortressFx.handle(p, 12, FortressSiege.HOLD);
                    if (FortressSiege.testOrder(p) != FortressSiege.FREE) bad.add("an order was given with no defenders out");
                    FortressFx.siegePage(p, 10);
                    var ds = FortressSiege.testDefenderList(p);
                    if (ds.size() != 4) bad.add(ds.size() + " defenders out, not 4");
                    FortressFx.handle(p, 12, FortressSiege.HOLD);
                    if (FortressSiege.testOrder(p) != FortressSiege.HOLD) bad.add("Hold the Gate didn't take");
                    var foot = ds.stream().filter(d -> !d.ranged()).findFirst().orElse(null);
                    var gate = FortressSiege.testGate(p);
                    if (foot != null && gate != null) {
                        var h = FortressSiege.orderHome(foot);
                        if (h == null || h.distanceTo(gate) > 3.5) bad.add("Hold the Gate didn't send a footman to the gate");
                    }
                    FortressFx.handle(p, 12, FortressSiege.HOLD);
                    if (FortressSiege.testOrder(p) != FortressSiege.FREE) bad.add("giving Hold the Gate again didn't lift it");
                    FortressFx.handle(p, 12, FortressSiege.CHARGE);
                    if (FortressSiege.testOrder(p) != FortressSiege.CHARGE) bad.add("Charge didn't take with a foe near");
                    if (!ds.isEmpty() && FortressSiege.chargeTarget(ds.get(0)) != dummy) bad.add("Charge didn't go for the dummy");
                    if (!ds.isEmpty() && ds.get(0).getAttribute(Attributes.MOVEMENT_SPEED).getModifier(FortressSiege.CHARGE_SPEED) == null) bad.add("charging defenders aren't faster");
                    FortressFx.handle(p, 12, FortressSiege.FALL_BACK);
                    if (FortressSiege.testOrder(p) != FortressSiege.FALL_BACK) bad.add("Fall Back didn't take");
                    if (!ds.isEmpty() && ds.get(0).getAttribute(Attributes.MOVEMENT_SPEED).getModifier(FortressSiege.CHARGE_SPEED) != null) bad.add("the charge's speed stayed after Fall Back");
                    if (!ds.isEmpty() && (FortressSiege.orderHome(ds.get(0)) == null || FortressSiege.orderHome(ds.get(0)).distanceTo(p.position()) > 0.01)) bad.add("Fall Back doesn't send defenders to the player");
                    dummy.teleportTo(home.x, home.y, home.z + 12);
                    if (!ds.isEmpty() && FortressSiege.mayChase(ds.get(0), dummy)) bad.add("on Fall Back a defender would chase a foe 12 blocks away");
                    dummy.teleportTo(home.x, home.y, home.z + 6);
                    // a breach: an enemy breaks a wall; Hold the Gate sends defenders to fill it
                    FortressFx.handle(p, 12, FortressSiege.HOLD);
                    var w = FortressSiege.testWallList(p).stream().filter(x -> x.isAlive() && x.kind() == com.ironspellgrimoire.entity.FortressWall.WALL).findFirst().orElse(null);
                    if (w == null) bad.add("no wall to breach");
                    else {
                        w.hurt(dummy.damageSources().mobAttack(dummy), 100000);
                        var b = FortressSiege.testBreach(p);
                        if (b == null) bad.add("a wall broken by a foe made no breach");
                        else if (foot != null && (FortressSiege.orderHome(foot) == null || FortressSiege.orderHome(foot).distanceTo(b) > 0.01)) bad.add("Hold the Gate didn't send defenders to the breach");
                    }
                }
                if (t == 6) {   // overcharging the tower you look at
                    var towers = FortressSiege.testTowerList(p);
                    if (towers.isEmpty()) bad.add("no tower to overcharge");
                    else {
                        charged = towers.get(0);
                        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, charged.position().add(0, charged.getBbHeight() * 0.5, 0));
                        MagicData.getPlayerMagicData(p).setMana(100);
                        FortressSiege.testOvercharge(p);
                        if (!charged.overcharged()) bad.add("looking at a tower and overcharging didn't overcharge it");
                        if (Math.abs(MagicData.getPlayerMagicData(p).getMana() - (100 - FortressSiege.OVER_MANA)) > 0.5f) bad.add("overcharging cost " + (100 - MagicData.getPlayerMagicData(p).getMana()) + " mana, not " + FortressSiege.OVER_MANA);
                        float m0 = MagicData.getPlayerMagicData(p).getMana();
                        FortressSiege.testOvercharge(p);
                        if (MagicData.getPlayerMagicData(p).getMana() != m0) bad.add("overcharged the same tower again straight away");
                        p.setXRot(-80);   // looking at the sky: nothing to overcharge
                    }
                }
                if (t == 6 + FortressSiege.OVER_TICKS + 4) {
                    if (charged != null && charged.isAlive() && charged.overcharged()) bad.add("the overcharge didn't wear off after 5 s");
                }
                if (t == 112) {   // prestige
                    fresh(2);
                    FortressFx.handle(p, 11, 0);
                    if (FortressFx.stars(p) != 0) bad.add("prestiged at book level 1");
                    FortressFx.testLevel(p, 10);
                    FortressFx.handle(p, 1, FortressFx.BARRACKS * 100);
                    FortressFx.handle(p, 1, FortressFx.FORGE * 100 + 1);
                    int stone = FortressFx.stone(p), bp = FortressFx.testBlueprints(p);
                    float m0 = FortressFx.mult(p, -1) / FortressFx.mult(p, 0);
                    FortressFx.handle(p, 11, 0);
                    if (FortressFx.stars(p) != 1) bad.add("prestige at level 10, mastered, gave " + FortressFx.stars(p) + " stars");
                    if (FortressFx.level(p) != 1 || FortressFx.builtCount(p) != 0) bad.add("prestige didn't reset the level and the plan");
                    if (FortressSiege.testGarrison(p) != 2) bad.add("prestige lost the garrison");
                    if (FortressFx.stone(p) != stone || FortressFx.testBlueprints(p) != bp) bad.add("prestige lost Stone or blueprints");
                    float m1 = FortressFx.mult(p, -1) / FortressFx.mult(p, 0);
                    if (Math.abs(m1 / m0 - 1.05f) > 0.001f) bad.add("one star made towers " + m1 / m0 + "x, not 1.05x");
                    if (!FortressFx.unlocked(p, FortressFx.HERALD) || FortressFx.unlocked(p, FortressFx.MAP_ROOM)) bad.add("star 1 didn't open the Herald's Gate alone");
                    FortressSiege.banners(p).clear();
                    for (int k = 0; k < 10; k++) FortressSiege.maybeBanner(p, dummy, true);
                    if (FortressSiege.banners(p).size() != FortressSiege.MAX_BANNERS + 1) bad.add(FortressSiege.banners(p).size() + " banners wait with one star, not " + (FortressSiege.MAX_BANNERS + 1));
                    FortressFx.testStars(p, FortressFx.MAX_STARS);
                    FortressFx.testLevel(p, 10);
                    FortressFx.handle(p, 11, 0);
                    if (FortressFx.stars(p) != FortressFx.MAX_STARS || FortressFx.level(p) != 10) bad.add("prestiged past " + FortressFx.MAX_STARS + " stars");
                }
                if (t == 114) {   // the prestige rooms
                    fresh(1);
                    FortressFx.testStars(p, FortressFx.MAX_STARS);
                    FortressFx.handle(p, 1, FortressFx.THRONE * 100);
                    FortressFx.handle(p, 1, FortressFx.MAP_ROOM * 100 + 1);
                    FortressFx.handle(p, 1, FortressFx.HERALD * 100 + 2);
                    if (!FortressFx.built(p, FortressFx.THRONE) || !FortressFx.built(p, FortressFx.MAP_ROOM) || !FortressFx.built(p, FortressFx.HERALD)) bad.add("couldn't build the prestige rooms with five stars");
                    FortressFx.siegePage(p, 10);
                    var ds = FortressSiege.testDefenderList(p);
                    if (ds.isEmpty() || ds.get(0).rank() != 1) bad.add("with the Throne Room a recruit didn't fight a rank higher (" + (ds.isEmpty() ? "none out" : "rank " + ds.get(0).rank()) + ")");
                    FortressFx.castRoom(p, FortressFx.MAP_ROOM);
                    if (!FortressSpells.revealed(p, dummy)) bad.add("Survey didn't reveal the dummy");
                    FortressFx.castRoom(p, FortressFx.THRONE);
                    if (!ds.isEmpty() && ds.get(0).getAttribute(Attributes.ATTACK_DAMAGE).getModifier(FortressSpells.DECREE) == null) bad.add("Royal Decree didn't strengthen the defenders");
                    dummy.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    p.setXRot(0); p.setYRot(180);   // look away from the dummy: the horn drags it toward that spot
                    FortressFx.castRoom(p, FortressFx.HERALD);
                    if (dummy.getDeltaMovement().horizontalDistanceSqr() < 1e-4) bad.add("the Lure Horn didn't drag the dummy");
                    FortressSiege.endAll(p, false);
                    FortressFx.testStars(p, 0);
                    if (FortressFx.unlocked(p, FortressFx.THRONE)) bad.add("the Throne Room stayed open with no stars");
                }
                if (t == 118) {
                    ensureDummy();
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, "ring, line, horseshoe, sneak to switch, citadel ring, hold, charge, fall back, breach, overcharge, prestige, stars, prestige rooms");
                    else fail(name, String.join("; ", bad));
                    FortressFx.testReset(p);
                    FortressSpells.testClear();
                    return true;
                }
            } catch (Throwable x) { fail(name, "threw " + x); FortressFx.testReset(p); return true; }
            return false;
        }
    }

    /** The Grimoire of Ill Omen: who counts as a pursuer (a monster that targets you, a villager that struck you - not a
     *  cow minding its business), Misfortune building and calamity landing, Domino's leap, Stillness turning a blow back. */
    public static final class OmenTest extends Test {
        public OmenTest() { super("omen: pursuers incl. NPCs, misfortune, calamity, domino, stillness"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{OmenFx.class, com.ironspellgrimoire.entity.OmenAfterimage.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public ItemStack prev = ItemStack.EMPTY;
        public BlockState[] before;
        public net.minecraft.world.entity.Mob villager, husk, cow;
        public float vHp;
        public int huskCal;

        public net.minecraft.world.entity.Mob put(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, double dx, double dz) {
            var m = type.create(sl());
            if (m == null) return null;
            m.moveTo(home.x + dx, home.y, home.z + dz, 180f, 0f);
            m.setNoAi(true); m.setPersistenceRequired();
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500); m.setHealth(500);
            sl().addFreshEntity(m);
            return m;
        }
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            ItemStack bk = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
            OmenFx.testReset(p);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            villager = put(net.minecraft.world.entity.EntityType.VILLAGER, 1.5, 3);
            husk = put(net.minecraft.world.entity.EntityType.HUSK, -1.5, 4);
            cow = put(net.minecraft.world.entity.EntityType.COW, 4, -3);
            before = snapshot();
        }
        public void end() {
            for (var m : new net.minecraft.world.entity.Mob[]{villager, husk, cow}) if (m != null) m.discard();
            for (var a : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.OmenAfterimage.class, new AABB(home, home).inflate(40))) a.discard();
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            OmenFx.testReset(p);
            p.setHealth(p.getMaxHealth());
        }
        @Override public boolean tick(int t) {
            try {
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                if (t == 2) {
                    if (villager == null || husk == null || cow == null) { fail(name, "couldn't place the villager, husk and cow"); end(); return true; }
                    husk.setTarget(p);
                    // the villager strikes you: an NPC that hurt you is a pursuer
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().mobAttack(villager), 2f);
                    if (!OmenFx.pursues(villager, p)) bad.add("a villager that struck you isn't a pursuer");
                    if (OmenFx.testMisfortune(villager) < 15f) bad.add("striking you gave the villager only " + OmenFx.testMisfortune(villager) + " Misfortune");
                    if (!OmenFx.pursues(husk, p)) bad.add("a husk targeting you isn't a pursuer");
                    if (OmenFx.pursues(cow, p)) bad.add("a cow minding its business counts as a pursuer");
                }
                if (t == 32) {
                    if (OmenFx.testMisfortune(husk) <= 0f) bad.add("the husk built no Misfortune in 1.5 s of pursuit");
                    if (OmenFx.testMisfortune(cow) > 0f) bad.add("the cow built Misfortune");
                    // Domino, then the villager's luck runs out: the calamity must land, then leap to the husk
                    OmenFx.domino(p, 0);
                    vHp = villager.getHealth();
                    huskCal = OmenFx.testCalamities(husk);
                    OmenFx.testSet(villager, 99.5f, 4f);
                }
                if (t == 66) {
                    if (OmenFx.testCalamities(villager) < 1) bad.add("a full villager had no calamity (misfortune " + OmenFx.testMisfortune(villager) + ")");
                    else if (villager.getHealth() >= vHp) bad.add("the villager's calamity did no damage");
                    if (OmenFx.testCalamities(husk) <= huskCal) bad.add("Domino didn't carry the calamity on to the husk");
                    // Stillness: stand still, the husk strikes - the blow never lands and turns back on it
                    OmenFx.stillness(p, 0);
                    huskCal = OmenFx.testCalamities(husk);
                    float hp = p.getHealth();
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().mobAttack(husk), 4f);
                    if (p.getHealth() < hp) bad.add("Stillness let a blow through standing still");
                }
                if (t == 70) {
                    if (OmenFx.testCalamities(husk) <= huskCal) bad.add("Stillness didn't turn the husk's blow back as calamity");
                    // every one of the twenty calamities, once each, on the husk (the villager nearby for Collision and Ricochet)
                    villager.setHealth(villager.getMaxHealth()); husk.setHealth(husk.getMaxHealth());
                    vHp = husk.getHealth();
                    for (int k = 0; k < OmenFx.KINDS.length; k++) {
                        OmenFx.testForce = k;
                        try { OmenFx.calamity(p, husk, false); } catch (Throwable x) { bad.add(OmenFx.KINDS[k] + " threw " + x); }
                        if (OmenFx.lastKind != k) bad.add(OmenFx.KINDS[k] + " wasn't the calamity that struck");
                        husk.invulnerableTime = 0;
                    }
                }
                if (t == 130) {
                    if (!husk.isAlive() || husk.getHealth() >= vHp) bad.add("twenty calamities did no damage to the husk");
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, String.format("a villager that struck you and a husk that hunts you pursue, a cow doesn't; misfortune builds; calamity lands; Domino leaps; Stillness rebounds; all 20 calamities land (%.0f damage)", vHp - husk.getHealth()));
                    else fail(name, String.join("; ", bad));
                    end();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
    }

    /** The Parasite Grimoire's strain: devouring, the arm forms (and the item they put away and give back), locked
     *  forms, evolving, a Strain, the Bulwark, the frenzy and its end, and everything dropped when the book is. */
    /** The Masked Twins: levels and the balance rule, choosing arts for the wheel, swapping (Resonance spent, the
     *  cooldown), what may be cast, stones and sockets growing the mask, titles, Mirror Double, Lunar Veil, the trial
     *  won by beating both wardens - and nothing changed in the world, no status effects. */
    static final class TwinsTest extends Test {
        public TwinsTest() { super("twins: the masks"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{TwinsFx.class, com.ironspellgrimoire.entity.TwinWarden.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before; public Set<MobEffect> pe, de;
        public float hp;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.TWINS_GRIMOIRE.get());
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            TwinsFx.testReset(p);
            before = snapshot(); pe = effects(p); de = effects(dummy);
        }
        @Override public boolean tick(int t) {
            try {
                MagicData.getPlayerMagicData(p).setMana(1000);
                if (t == 2) {   // fresh: Sol worn, both at level 1; levelling; the balance rule
                    if (TwinsFx.active(p) != TwinsFx.SOL) bad.add("a fresh pair doesn't start with Sol worn");
                    if (TwinsFx.level(p, 0) != 1 || TwinsFx.level(p, 1) != 1) bad.add("a fresh pair isn't level 1/1");
                    TwinsFx.testXp(p, 0, TwinsFx.need(1) + TwinsFx.need(2) + 1);
                    if (TwinsFx.level(p, 0) != 3) bad.add("XP for two levels gave level " + TwinsFx.level(p, 0));
                    if (TwinsFx.level(p, 1) != 1) bad.add("Sol's XP raised Nyx");
                    TwinsFx.testLevels(p, 30, 10);
                    if (TwinsFx.weigh(p, 0) > TwinsFx.weigh(p, 1) * 0.65f) bad.add("a twin 20 levels ahead isn't slowed (" + TwinsFx.weigh(p, 0) + " vs " + TwinsFx.weigh(p, 1) + ")");
                }
                if (t == 4) {   // choosing arts: only known ones; one art in one slot
                    TwinsFx.testLevels(p, 1, 1);
                    TwinsFx.handle(p, 3, 0 * 100 + 1 * 10 + 5);
                    if (TwinsFx.testSlot(p, 0, 1) == 5) bad.add("Zenith Leap went on the wheel at level 1");
                    TwinsFx.testLevels(p, 50, 50);
                    TwinsFx.handle(p, 3, 0 * 100 + 1 * 10 + 5);
                    if (TwinsFx.testSlot(p, 0, 1) != 5) bad.add("Zenith Leap didn't go into slot 2");
                    TwinsFx.handle(p, 3, 0 * 100 + 2 * 10 + 5);
                    int n = 0;
                    for (int s = 0; s < 4; s++) if (TwinsFx.testSlot(p, 0, s) == 5) n++;
                    if (n != 1) bad.add("one art sits in " + n + " slots");
                    TwinsFx.handle(p, 3, 0 * 100 + 2 * 10 + 9);
                    if (TwinsFx.testSlot(p, 0, 2) != -1) bad.add("a slot didn't empty");
                }
                if (t == 6) {   // swapping: Resonance spent, then a cooldown
                    TwinsFx.testCooldowns(p); TwinsFx.testRes(p, 80);
                    TwinsFx.swap(p);
                    if (TwinsFx.active(p) != TwinsFx.NYX) bad.add("swapping didn't put Nyx on");
                    if (TwinsFx.resonance(p) != 0) bad.add("the burst didn't spend the Resonance");
                    if (TwinsFx.testSwapCd(p) <= 0) bad.add("no cooldown after a swap");
                    TwinsFx.swap(p);
                    if (TwinsFx.active(p) != TwinsFx.NYX) bad.add("swapped again during the cooldown");
                    int code = TwinsFx.testLookCode(p);
                    if (code / 16 - 2 != TwinsFx.maskForm(p, TwinsFx.NYX) || code % 16 - 2 != TwinsFx.maskForm(p, TwinsFx.SOL)) bad.add("the masks others see are wrong (" + code + ")");
                }
                if (t == 8) {   // what may be cast: the worn twin's chosen arts, off cooldown
                    TwinsFx.testCooldowns(p);
                    if (TwinsArts.cast(p, TwinsFx.SOL, 0)) bad.add("cast Sol's art while wearing Nyx");
                    TwinsFx.testLoad(p, 1, 0, 1, 2, 3);
                    if (TwinsArts.cast(p, TwinsFx.NYX, 7)) bad.add("cast an art that isn't on the wheel");
                    TwinsFx.testLoad(p, 1, 7, 1, 2, 3);
                    if (!TwinsArts.cast(p, TwinsFx.NYX, 7)) bad.add("couldn't cast Void Rift from the wheel");
                    if (TwinsArts.cast(p, TwinsFx.NYX, 7)) bad.add("cast Void Rift again during its cooldown");
                }
                if (t == 10) {   // stones and sockets; the mask grows
                    TwinsFx.testStones(p, 1, 0);
                    TwinsFx.handle(p, 4, 0);
                    if ((TwinsFx.testSocketMask(p, 0) & 1) == 0) bad.add("a Sunstone didn't set");
                    if (TwinsFx.testStone(p, 0) != 0) bad.add("setting a stone didn't use it");
                    TwinsFx.handle(p, 4, 1);
                    if ((TwinsFx.testSocketMask(p, 0) & 2) != 0) bad.add("a socket filled with no stone");
                    if (TwinsFx.maskForm(p, TwinsFx.SOL) != 1) bad.add("Sol's mask didn't grow to stage 2");
                    TwinsFx.testSockets(p, 7, 7);
                    if (TwinsFx.maskForm(p, TwinsFx.NYX) != 5) bad.add("Nyx's mask with three stones isn't stage 3");
                }
                if (t == 12) {   // titles: earned on the level, worn one at a time
                    TwinsFx.testLevels(p, 24, 1);
                    TwinsFx.testXp(p, 0, TwinsFx.need(24));
                    TwinsFx.handle(p, 5, 0);
                    TwinsFx.handle(p, 5, 2);
                    if (TwinsFx.root(p).getInt("title") != 0) bad.add("wore a title not earned, or couldn't wear Dawnchild");
                    if (TwinsFx.canEclipse(p)) bad.add("Eclipse Union open with no trial");
                }
                if (t == 14) {   // Mirror Double: a blow strikes twice
                    ensureDummy();
                    TwinsFx.testLevels(p, 50, 50); TwinsFx.testCooldowns(p); TwinsFx.testActive(p, TwinsFx.NYX); TwinsFx.testLoad(p, 1, 3, 4, 1, 2);
                    TwinsArts.cast(p, TwinsFx.NYX, 3);
                    if (!TwinsFx.testDoubleUp(p)) bad.add("Mirror Double didn't start");
                    hp = dummy.getHealth();
                    dummy.invulnerableTime = 0;
                    dummy.hurt(p.damageSources().playerAttack(p), 4f);
                }
                if (t == 26) {
                    float lost = hp - dummy.getHealth();
                    if (lost < 5f) bad.add("Mirror Double's echo didn't land (lost " + lost + ")");
                    TwinsArts.cast(p, TwinsFx.NYX, 4);
                    if (!TwinsFx.testVeilUp(p)) bad.add("Lunar Veil didn't start");
                    p.hurt(p.damageSources().mobAttack(dummy), 5f);
                    if (TwinsFx.testVeilUp(p)) bad.add("Lunar Veil didn't take the blow");
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                }
                if (t == 28) {   // the trial: both wardens beaten
                    TwinsFx.testLevels(p, 40, 40);
                    TwinsFx.handle(p, 6, 0);
                    if (!TwinsFx.testTrialRunning(p)) bad.add("the trial didn't begin");
                    var ws = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.TwinWarden.class, p.getBoundingBox().inflate(20));
                    if (ws.size() != 2) bad.add(ws.size() + " wardens came, not 2");
                    for (var w : ws) w.hurt(p.damageSources().playerAttack(p), 100000f);
                }
                if (t == 32) {
                    if (!TwinsFx.trialWon(p)) bad.add("beating both wardens didn't win the trial");
                    if (!TwinsFx.canEclipse(p)) bad.add("Eclipse Union not open after the trial");
                    if ((TwinsFx.root(p).getInt("titles") & 8) == 0) bad.add("no Eclipse-Touched title");
                    TwinsArts.eclipseUnion(p, 10f);
                    if (!TwinsFx.eclipse(p)) bad.add("Eclipse Union didn't start");
                    if (!TwinsArts.cast(p, TwinsFx.SOL, 1) || !TwinsArts.cast(p, TwinsFx.SOL, 1)) bad.add("in the eclipse, an art had a cooldown");
                    TwinsFx.testEndEclipse(p);
                }
                if (t == 40) {   // a socket re-cut for a stone; mastery counts up
                    TwinsFx.testLevels(p, 50, 50); TwinsFx.testSockets(p, 0, 0); TwinsFx.testStones(p, 2, 0);
                    TwinsFx.handle(p, 4, 0 * 100 + 1 * 10 + 2);
                    if (!TwinsFx.testPerk(p, 0, 1, 2)) bad.add("Pyre Heart didn't set");
                    TwinsFx.handle(p, 4, 0 * 100 + 1 * 10 + 1);
                    if (!TwinsFx.testPerk(p, 0, 1, 1) || TwinsFx.testStone(p, 0) != 0) bad.add("re-cutting to Blazing Rush didn't take a stone and change the cut");
                    TwinsFx.handle(p, 4, 0 * 100 + 1 * 10 + 0);
                    if (TwinsFx.testCut(p, 0, 1) != 1) bad.add("re-cut with no stone left");
                    TwinsFx.testCooldowns(p); TwinsFx.testActive(p, 0); TwinsFx.testLoad(p, 0, 1, -1, -1, -1); TwinsFx.testUses(p, 0, 1, 29);
                    TwinsArts.cast(p, 0, 1);
                    if (TwinsFx.testUsesOf(p, 0, 1) != 30 || TwinsFx.mastery(30) != 1) bad.add("casting didn't count toward mastery");
                }
                if (t == 44) {   // the Echo comes out in a fight, and the hip empties
                    TwinsFx.testActive(p, 0); TwinsFx.testCombat(p);
                    TwinsFx.testEcho(p);
                    if (!TwinsFx.testEchoOut(p)) bad.add("the Echo didn't come out in a fight");
                    if (sl().getEntitiesOfClass(com.ironspellgrimoire.entity.TwinEcho.class, p.getBoundingBox().inflate(10)).size() != 1) bad.add("no Echo beside the player");
                    if (TwinsFx.testLookCode(p) % 16 - 2 != -1) bad.add("the resting mask still shows at the hip while its Echo fights");
                }
                if (t == 48) {   // the ultimates
                    TwinsFx.testCooldowns(p); TwinsFx.testActive(p, 0);
                    TwinsArts.cast(p, 0, 1);
                    TwinsFx.highNoon(p, 10f);
                    if (!TwinsFx.testNoon(p)) bad.add("High Noon didn't start");
                    if (!TwinsArts.cast(p, 0, 1)) bad.add("High Noon didn't clear Sol's cooldowns");
                    TwinsFx.testActive(p, 1);
                    TwinsFx.eventide(p, 10f);
                    if (!TwinsFx.testEventide(p)) bad.add("Eventide didn't start");
                    for (int k = 0; k < 3; k++) p.hurt(p.damageSources().mobAttack(dummy), 4f);
                    if (TwinsFx.testVeilUp(p)) bad.add("Eventide's three misses weren't used up by three blows");
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                }
                if (t == 120) {
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    Set<MobEffect> np = effects(p), nd = effects(dummy);
                    np.removeAll(pe); nd.removeAll(de);
                    if (!np.isEmpty() || !nd.isEmpty()) bad.add("gave status effects: " + np + " " + nd);
                    TwinsFx.testReset(p);
                    if (bad.isEmpty()) pass(name, "levels, the wheel, swaps, casting rules, stones, titles, Mirror Double, Lunar Veil and the trial");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
            } catch (Throwable x) { fail(name, "threw " + x); TwinsFx.testReset(p); return true; }
            return false;
        }
    }

    static final class ParasiteTest extends Test {
        public ParasiteTest() { super("parasite: the strain"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{ParasiteFx.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public net.minecraft.world.entity.monster.Zombie prey;
        public double baseHp;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.PARASITE_GRIMOIRE.get());
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            ParasiteFx.testReset(p);
            before = snapshot();
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {   // a weakened zombie in front: devoured whole
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    prey = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                    if (prey != null) {
                        prey.moveTo(home.x, home.y, home.z + 2.5, 180, 0); prey.setNoAi(true);
                        sl().addFreshEntity(prey);
                        prey.setHealth(3);
                    }
                    ParasiteFx.consume(p, 8f);
                }
                if (t == 14) {
                    if (prey != null && prey.isAlive()) { bad.add("Consume didn't devour a zombie at 3 health"); prey.discard(); }
                    if (ParasiteFx.devoured(p) != 1) bad.add("devoured count is " + ParasiteFx.devoured(p));
                    if (ParasiteFx.points(p) < 1) bad.add("no evolution point for devouring");
                    if (ParasiteFx.biomass(p) <= 0) bad.add("no biomass for devouring");
                }
                if (t == 16) {   // an arm form puts the held item away, and gives it back
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
                    ParasiteFx.setForm(p, ParasiteFx.REAPER, false);
                    if (ParasiteFx.form(p) != ParasiteFx.REAPER) bad.add("Reaper Edge didn't take");
                    if (!p.getMainHandItem().isEmpty()) bad.add("the hand still holds " + p.getMainHandItem());
                    if (!p.getInventory().contains(new ItemStack(net.minecraft.world.item.Items.STICK))) bad.add("the held stick went missing");
                    var dmg = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (dmg == null || dmg.getModifiers().stream().noneMatch(m -> m.getName().equals("Parasite arm"))) bad.add("no arm damage while a form is out");
                    ParasiteFx.setForm(p, ParasiteFx.NONE, false);
                    if (!p.getMainHandItem().is(net.minecraft.world.item.Items.STICK)) bad.add("the stick didn't come back to the hand (" + p.getMainHandItem() + ")");
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    ParasiteFx.setForm(p, ParasiteFx.SPINE, false);
                    if (ParasiteFx.form(p) == ParasiteFx.SPINE) bad.add("the Spine Launcher came out before it was evolved");
                }
                if (t == 18) {   // evolving it
                    ParasiteFx.testFill(p);
                    ParasiteFx.handle(p, 7, ParasiteFx.F_SPINE);
                    if (ParasiteFx.rank(p, ParasiteFx.F_SPINE) != 1) bad.add("buying the Spine Launcher didn't take");
                    ParasiteFx.setForm(p, ParasiteFx.SPINE, false);
                    if (ParasiteFx.form(p) != ParasiteFx.SPINE) bad.add("the evolved Spine Launcher didn't come out");
                    ParasiteFx.setForm(p, ParasiteFx.NONE, false);
                    for (int k = 0; k < 6; k++) ParasiteFx.handle(p, 7, ParasiteFx.LEAP + (k % 3));
                    baseHp = p.getMaxHealth();
                    ParasiteFx.handle(p, 8, ParasiteFx.BRUTE);
                    if (ParasiteFx.strain(p) != ParasiteFx.BRUTE) bad.add("the Brute strain didn't settle (spent " + ParasiteFx.spent(p) + ")");
                }
                if (t == 20) {
                    if (p.getMaxHealth() < baseHp + 5.9) bad.add(String.format("Brute didn't raise max health (%.1f -> %.1f)", baseHp, p.getMaxHealth()));
                    ParasiteFx.handle(p, 8, ParasiteFx.HIVE);
                    if (ParasiteFx.strain(p) != ParasiteFx.BRUTE) bad.add("a second Strain replaced the first");
                    // the Bulwark: a blow from in front loses most of its weight
                    ParasiteFx.handle(p, 7, ParasiteFx.F_BULWARK);
                    ParasiteFx.toggleBulwark(p);
                    if (!ParasiteFx.bulwark(p)) bad.add("the Bulwark didn't come out");
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    net.minecraft.world.phys.Vec3 front = new net.minecraft.world.phys.Vec3(home.x, home.y, home.z + 2), back = new net.minecraft.world.phys.Vec3(home.x, home.y, home.z - 2);
                    float ff = ParasiteFx.bulwarkFactor(p, front), fb = ParasiteFx.bulwarkFactor(p, back);
                    if (ff > 0.5f) bad.add("the Bulwark lets " + ff + " of a blow from the front through (Brute)");
                    if (fb < 0.8f || fb >= 1f) bad.add("the Bulwark lets " + fb + " of a blow from behind through");
                    ParasiteFx.toggleBulwark(p);
                    p.setHealth(p.getMaxHealth());
                    ParasiteFx.testFrenzy(p);
                    if (!ParasiteFx.frenzied(p)) bad.add("a full Frenzy didn't start");
                }
                if (t == 22) {   // the hybrids need their parents; the Whip-Spear comes out once evolved
                    ParasiteFx.testReset(p); ParasiteFx.testFill(p);
                    ParasiteFx.handle(p, 7, ParasiteFx.F_WHIP);
                    if (ParasiteFx.rank(p, ParasiteFx.F_WHIP) != 0) bad.add("the Whip-Spear evolved without the Bone Lance");
                    ParasiteFx.handle(p, 7, ParasiteFx.F_LANCE);
                    ParasiteFx.handle(p, 7, ParasiteFx.F_WHIP);
                    if (ParasiteFx.rank(p, ParasiteFx.F_WHIP) != 1) bad.add("the Whip-Spear didn't evolve after the Bone Lance");
                    ParasiteFx.setForm(p, ParasiteFx.WHIP, false);
                    if (ParasiteFx.form(p) != ParasiteFx.WHIP) bad.add("the Whip-Spear didn't come out");
                    ParasiteFx.setForm(p, ParasiteFx.NONE, false);
                    // an ultimate's path, for good
                    ParasiteFx.handle(p, 7, ParasiteFx.U_STORM + 200);
                    ParasiteFx.handle(p, 7, ParasiteFx.U_STORM + 100);
                    if (ParasiteFx.path(p, ParasiteFx.U_STORM) != 2) bad.add("Spine Storm's path is " + ParasiteFx.path(p, ParasiteFx.U_STORM) + ", not Impaler");
                    // mutations: wearing Thick Gut lets biomass past 100; a fourth won't fit
                    ParasiteFx.testMutations(p);
                    for (int m : new int[]{ParasiteFx.THICK, ParasiteFx.ACID, ParasiteFx.ECHO, ParasiteFx.KEEN}) ParasiteFx.handle(p, 10, m);
                    if (!ParasiteFx.wears(p, ParasiteFx.THICK) || ParasiteFx.wears(p, ParasiteFx.KEEN)) bad.add("mutation slots wrong: " + java.util.Arrays.toString(ParasiteFx.slots(p)));
                    ParasiteFx.feed(p, 40);
                    if (ParasiteFx.biomass(p) <= 100.5f) bad.add("Thick Gut didn't hold more than 100 (" + ParasiteFx.biomass(p) + ")");
                    // the awakening: everything evolved and a strain settled
                    ParasiteFx.testUnlockAll(p); ParasiteFx.testStrain(p, ParasiteFx.BRUTE); ParasiteFx.testCooldowns(p);
                    if (!ParasiteFx.awakened(p)) bad.add("not awakened with every node evolved");
                    ParasiteMoves.strainArt(p);
                    if (!ParasiteFx.colossus(p)) bad.add("Colossus didn't start");
                    ParasiteFx.testFill(p);
                    ParasiteMoves.finalFormStart(p);
                    if (!ParasiteFx.finalForm(p)) bad.add("the Final Form didn't start");
                    if (ParasiteFx.biomass(p) > 50.5f) bad.add("the Final Form cost only " + (150 - ParasiteFx.biomass(p)) + " biomass");
                    ParasiteFx.feed(p, 500);
                    if (ParasiteFx.frenzied(p)) bad.add("the Final Form let a Frenzy start");
                    ParasiteFx.testReset(p);
                    // starving weakens
                    ParasiteFx.testStarve(p);
                    var dmg = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (dmg == null || dmg.getModifiers().stream().noneMatch(m -> m.getName().equals("Hunger") && m.getAmount() < 0)) bad.add("starving didn't weaken");
                    // organs and the second strain: an Iron Heart and a grafted Brute add health; a Double Stomach feeds more
                    ParasiteFx.testReset(p);
                    double hp0 = p.getMaxHealth();
                    ParasiteFx.testFill(p); ParasiteFx.handle(p, 17, 0 * 10 + 1);   // Iron Heart (4 EP)
                    if (ParasiteFx.organ(p, ParasiteFx.HEART) != 1) bad.add("the Iron Heart didn't grow");
                    if (p.getMaxHealth() < hp0 + 3.9) bad.add(String.format("the Iron Heart didn't add health (%.1f -> %.1f)", hp0, p.getMaxHealth()));
                    ParasiteFx.testUnlockAll(p); ParasiteFx.testStrain(p, ParasiteFx.HUNTER);
                    ParasiteFx.handle(p, 16, ParasiteFx.BRUTE);
                    if (ParasiteFx.strain2(p) != ParasiteFx.BRUTE) bad.add("the Brute strain didn't graft");
                    if (p.getMaxHealth() < hp0 + 6.9) bad.add(String.format("a grafted Brute didn't add half its health (%.1f -> %.1f)", hp0, p.getMaxHealth()));
                    ParasiteFx.root(p).putFloat("bio", 0);
                    ParasiteFx.handle(p, 17, 1 * 10 + 1);   // Double Stomach
                    ParasiteFx.feed(p, 10);
                    if (ParasiteFx.biomass(p) < 13.9f) bad.add("the Double Stomach didn't feed more (10 -> " + ParasiteFx.biomass(p) + ")");
                    // adaptation: fire hurts less the more of it you've taken
                    ParasiteFx.testReset(p); ParasiteFx.testUnlockAll(p);
                    p.setHealth(p.getMaxHealth());
                    float h0 = p.getHealth(); p.invulnerableTime = 0; p.hurt(p.damageSources().onFire(), 10f); float first = h0 - p.getHealth();
                    for (int k = 0; k < 4; k++) { p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; p.hurt(p.damageSources().onFire(), 10f); }
                    p.setHealth(p.getMaxHealth()); h0 = p.getHealth(); p.invulnerableTime = 0; p.hurt(p.damageSources().onFire(), 10f); float later = h0 - p.getHealth();
                    if (ParasiteFx.adapted(p, 0) < 30) bad.add("adaptation to fire is only " + ParasiteFx.adapted(p, 0) + "%");
                    else if (first > 0 && later >= first * 0.8f) bad.add(String.format("fire didn't hurt less after adapting (%.1f -> %.1f)", first, later));
                    p.clearFire();
                    // the tendril yanks a light foe in; burrowing hides and then erupts
                    var light = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    if (light != null) {
                        light.moveTo(home.x, home.y, home.z + 8, 180, 0); light.setNoAi(true); sl().addFreshEntity(light);
                        ParasiteMoves.grapple(p);
                        if (light.getDeltaMovement().z > -0.3) bad.add(String.format("the tendril didn't yank the zombie in (dz %.2f)", light.getDeltaMovement().z));
                        light.discard();
                    }
                    ParasiteMoves.burrow(p);
                    if (!ParasiteFx.burrowed(p)) bad.add("Burrow didn't start (on the ground: " + p.onGround() + ")");
                    ParasiteMoves.burrow(p);
                    if (ParasiteFx.burrowed(p)) bad.add("Burrow didn't end when pressed again");
                    // ranks: by everything eaten - a rank adds health
                    ParasiteFx.testReset(p);
                    double hpR = p.getMaxHealth();
                    ParasiteFx.testEaten(p, 1600);
                    if (ParasiteFx.evoRank(p) != 2) bad.add("1600 eaten should be Predator, is rank " + ParasiteFx.evoRank(p));
                    if (p.getMaxHealth() < hpR + 1.9) bad.add(String.format("ranks didn't add health (%.1f -> %.1f)", hpR, p.getMaxHealth()));
                    // regenerating limbs: the Bulwark worn through tears off, then regrows
                    ParasiteFx.testReset(p); ParasiteFx.testUnlockAll(p); ParasiteFx.testFill(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    ParasiteFx.toggleBulwark(p);
                    ParasiteFx.wear(p, 31f);
                    if (ParasiteFx.bulwark(p) || !ParasiteFx.limbGone(p)) bad.add("a worn-through Bulwark didn't tear off");
                    // the nest: grows where you stand, takes the spill past a full gut
                    ParasiteFx.testReset(p); ParasiteFx.testFill(p);
                    ParasiteFx.handle(p, 19, 0);
                    var nest = ParasiteNest.nestOf(p);
                    if (nest == null) bad.add("no Hive Nest grew (on the ground: " + p.onGround() + ")");
                    else {
                        ParasiteFx.root(p).putFloat("bio", 100);
                        ParasiteFx.feed(p, 20);
                        if (nest.stored() <= 0) bad.add("the nest didn't keep the spill past a full gut");
                        if (ParasiteFx.frenzy(p) > 0) bad.add("the spill went into Frenzy with a nest out");
                        nest.discard();
                    }
                    // Predator Sight toggles (with the node); the looks change the hide's armour
                    ParasiteFx.testReset(p); ParasiteFx.testUnlockAll(p); ParasiteFx.testFill(p);
                    ParasiteFx.handle(p, 27, 0);
                    if (!ParasiteFx.sight(p)) bad.add("Predator Sight didn't switch on");
                    ParasiteFx.handle(p, 27, 0);
                    ParasiteFx.toggleHide(p);
                    var armor = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                    double a0 = armor == null ? 0 : armor.getValue();
                    ParasiteFx.handle(p, 29, 3);   // Plated
                    if (armor != null && armor.getValue() < a0 + 3.9) bad.add(String.format("the Plated hide didn't add armour (%.1f -> %.1f)", a0, armor.getValue()));
                    // Molting: a blow to under 30% sheds a husk
                    ParasiteFx.testReset(p); ParasiteFx.testUnlockAll(p);
                    p.setHealth(p.getMaxHealth() * 0.2f);
                    ParasiteMoves.molt(p);
                    var husks = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.MoltHusk.class, p.getBoundingBox().inflate(4));
                    if (husks.isEmpty()) bad.add("Molting shed no husk");
                    for (var h : husks) h.discard();
                    p.setHealth(p.getMaxHealth());
                    // Pack Call: three brutes in the Brute strain's shape, none of them after their master
                    ParasiteFx.testReset(p); ParasiteFx.testStrain(p, ParasiteFx.BRUTE); ParasiteFx.testFill(p);
                    ParasiteMoves.packCall(p, 0f);
                    var pack = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.InfectedBrute.class, p.getBoundingBox().inflate(8));
                    if (pack.size() != 3) bad.add("Pack Call raised " + pack.size() + " brutes, not 3");
                    for (var b : pack) {
                        if (b.kind() != ParasiteFx.BRUTE) bad.add("a brute wasn't shaped by the Brute strain (" + b.kind() + ")");
                        if (b.canAttack(p)) bad.add("a brute could attack its master");
                        b.discard();
                    }
                    // Hive Network: three nests at once
                    ParasiteFx.testReset(p); ParasiteFx.testUnlockAll(p);
                    for (int k = 0; k < 3; k++) { ParasiteFx.testFill(p); ParasiteFx.handle(p, 19, 0); }
                    if (ParasiteNest.nests(p).size() != 3) bad.add("Hive Network holds " + ParasiteNest.nests(p).size() + " nests, not 3");
                    for (var n : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.HiveNest.class, p.getBoundingBox().inflate(8))) n.discard();
                    ParasiteFx.testReset(p);
                    ParasiteFx.testFrenzy(p);   // back into the frenzy the next checks wait out
                }
                if (t > 20 && t < 290) p.setHealth(p.getMaxHealth());
                if (t == 286) {   // the quick ring's pins; the Apex Mutation; the lessons
                    ParasiteFx.handle(p, 32, 2 * 10 + ParasiteFx.LANCE);
                    if (ParasiteExtras.pins(p)[2] != ParasiteFx.LANCE) bad.add("pinning the Bone Lance didn't take");
                    ParasiteFx.handle(p, 32, 0 * 10 + ParasiteFx.LANCE);
                    int lances = 0;
                    for (int f : ParasiteExtras.pins(p)) if (f == ParasiteFx.LANCE) lances++;
                    if (lances != 1) bad.add("one form pinned " + lances + " times");
                    ParasiteExtras.testApex(p, 0);
                    ParasiteFx.testEaten(p, 0);
                    ParasiteFx.handle(p, 31, 1);
                    if (ParasiteExtras.apex(p) != 0) bad.add("an Apex Mutation was chosen below the Sovereign rank");
                    ParasiteFx.testEaten(p, ParasiteFx.RANK_AT[ParasiteFx.RANK_AT.length - 1]);
                    ParasiteFx.handle(p, 31, 1);
                    if (ParasiteExtras.apex(p) != 1) bad.add("couldn't choose Hydra Heart at Sovereign");
                    ParasiteFx.handle(p, 31, 2);
                    if (ParasiteExtras.apex(p) != 1) bad.add("the Apex Mutation could be changed");
                    // Hydra Heart: a killing blow leaves you standing
                    p.setHealth(p.getMaxHealth());
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().genericKill(), 1000f);
                    if (!p.isAlive() || p.getHealth() < p.getMaxHealth() * 0.3f) bad.add("Hydra Heart didn't cheat death (health " + p.getHealth() + ")");
                    p.setHealth(p.getMaxHealth());
                    // Living Armory: the last form moves to the other arm
                    ParasiteExtras.testApex(p, 2);
                    ParasiteFx.setForm(p, ParasiteFx.REAPER, true);
                    ParasiteFx.setForm(p, ParasiteFx.TITAN, true);
                    if (ParasiteExtras.form2(p) != ParasiteFx.REAPER) bad.add("Living Armory put form " + ParasiteExtras.form2(p) + " on the other arm, not the Reaper Edge");
                    ParasiteFx.setForm(p, ParasiteFx.NONE, true);
                    if (ParasiteExtras.form2(p) != ParasiteFx.NONE) bad.add("retracting left a form on the other arm");
                    ParasiteExtras.testApex(p, 0);
                    int taught = ParasiteExtras.testTaught(p);
                    if ((taught & 1) == 0) bad.add("the parasite taught nothing");
                }
                if (t == 290) {
                    if (ParasiteFx.frenzied(p)) bad.add("the frenzy never ended");
                    if (ParasiteFx.biomass(p) > 50.5f) bad.add("biomass after the frenzy is " + ParasiteFx.biomass(p));
                    ParasiteFx.setForm(p, ParasiteFx.TITAN, false);
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, ItemStack.EMPTY));
                }
                if (t == 294) {
                    if (ParasiteFx.form(p) != ParasiteFx.NONE) bad.add("the arm form stayed out after the book was put away");
                    var dmg = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (dmg != null && dmg.getModifiers().stream().anyMatch(m -> m.getName().equals("Parasite arm"))) bad.add("the arm's damage stayed after the book was put away");
                    if (p.getMaxHealth() > baseHp + 0.1) bad.add("Brute's health stayed after the book was put away");
                }
            } catch (Throwable x) { bad.add("threw " + x); }
            if (t < 296) return false;
            String ch = changes(before);
            if (!ch.isEmpty()) bad.add("changed the world: " + ch);
            ParasiteFx.testReset(p);
            if (bad.isEmpty()) pass(name, "devour, forms, evolution, strain, bulwark, frenzy");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    static final class HunterTest extends Test {
        public HunterTest() { super("shadow: hunter's ascension"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{HunterAscension.class, ShadowArmy.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public double baseHp;
        public boolean bonded;
        public final java.util.Map<String, Float> knifeHp = new java.util.HashMap<>();
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SHADOW_GRIMOIRE.get());
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            HunterAscension.testReset(p);
            before = snapshot();
        }
        @Override public boolean tick(int t) {
            p.setHealth(p.getMaxHealth());
            try {
                if (t == 2) {
                    HunterAscension.start(p);
                    baseHp = p.getMaxHealth();
                    io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p).setMana(0);
                    HunterAscension.gainXp(p, HunterAscension.xpNext(1) + HunterAscension.xpNext(2));
                    if (HunterAscension.level(p) != 3) bad.add("two levels of XP gave level " + HunterAscension.level(p));
                    if (io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p).getMana() < 50) bad.add("the Level-Up Surge didn't fill mana");
                    var surge = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (surge == null || surge.getModifiers().stream().noneMatch(m -> m.getName().equals("Level-Up Surge"))) bad.add("no Level-Up Surge damage boost");
                    int pts = HunterAscension.d(p).getInt(HunterAscension.PTS);
                    if (pts != 6) bad.add("expected 6 points, had " + pts);
                    for (int i = 0; i < 4; i++) HunterAscension.handle(p, 11, 2);   // four into Vitality
                    if (HunterAscension.stat(p, 2) != 4) bad.add("Vitality is " + HunterAscension.stat(p, 2) + " after spending 4");
                }
                if (t == 30 && p.getMaxHealth() < baseHp + 1.9) bad.add(String.format("Vitality didn't raise max health (%.1f -> %.1f)", baseHp, p.getMaxHealth()));
                if (t == 32) {
                    for (int k = 0; k < 4; k++) HunterAscension.progress(p, k, 100000);
                    if (!HunterAscension.d(p).getBoolean(HunterAscension.DONE)) bad.add("the Daily Trial didn't complete");
                    int m = HunterAscension.marks(p);
                    HunterAscension.handle(p, 13, 1);   // a Mana Tonic
                    if (HunterAscension.marks(p) != m - 40) bad.add("buying a tonic took " + (m - HunterAscension.marks(p)) + " marks");
                    if (!p.getInventory().contains(new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.MANA_TONIC.get()))) bad.add("no Mana Tonic in the inventory");
                    HunterAscension.startReckoning(p);
                }
                if (t == 100) {   // the knives' moves: each must hurt the dummy
                    for (String k : new String[]{"thousand_cuts", "wyrmfang_lunge", "phantom_edges", "thornbite", "crimson_rend", "crimson_fracture", "sovereigns_verdict"}) {
                        ensureDummy();
                        p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                        float hp0 = dummy.getHealth();
                        boolean did = switch (k) {
                            case "thousand_cuts" -> ShadowFx.thousandCuts(p);
                            case "wyrmfang_lunge" -> ShadowFx.wyrmfangLunge(p);
                            case "thornbite" -> ShadowFx.thornbite(p);
                            case "crimson_rend" -> ShadowFx.crimsonRend(p);
                            case "crimson_fracture" -> ShadowFx.crimsonFracture(p);
                            case "sovereigns_verdict" -> ShadowFx.sovereignsVerdict(p);
                            default -> ShadowFx.phantomEdges(p);
                        };
                        if (!did) bad.add(k + " did nothing");
                        knifeHp.put(k, hp0);
                    }
                }
                if (t == 140) {
                    if (dummy != null && dummy.getHealth() >= 1000) bad.add("the knives' moves did no damage");
                    int n = HunterAscension.testEndReckoning(p, true);
                    if (n <= 0) bad.add("the Reckoning raised no mobs (" + n + ")");
                    else if (!sl().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), m -> m.getPersistentData().getBoolean("isg_reckoning")).isEmpty())
                        bad.add("the Reckoning's mobs were left behind");
                }
                if (t == 142) {   // Job Change: to level 40, the trial, passing it, choosing the Warlord
                    baseHp = p.getMaxHealth();
                    HunterAscension.testGrant(p, Math.max(0, HunterAscension.JOB_LEVEL - HunterAscension.level(p)), 0);
                    if (HunterAscension.level(p) < HunterAscension.JOB_LEVEL) bad.add("couldn't reach level " + HunterAscension.JOB_LEVEL);
                    HunterAscension.handle(p, 15, 3);
                    if (HunterAscension.job(p) != 0) bad.add("chose a job without passing the trial");
                    HunterAscension.handle(p, 14, 0);
                    if (!HunterAscension.testInTrial(p)) bad.add("the Job Change Trial didn't start");
                    HunterAscension.testEndReckoning(p, true);
                    if (!HunterAscension.d(p).getBoolean(HunterAscension.JOB_READY)) bad.add("passing the trial didn't let you choose");
                    HunterAscension.handle(p, 15, 3);
                    if (HunterAscension.job(p) != 3) bad.add("choosing the Warlord gave job " + HunterAscension.job(p));
                    HunterAscension.handle(p, 15, 1);
                    if (HunterAscension.job(p) != 3) bad.add("the job could be changed again");
                }
                if (t == 146 && p.getMaxHealth() < baseHp + 7.9) bad.add(String.format("the Warlord's +4 hearts weren't applied (%.1f -> %.1f)", baseHp, p.getMaxHealth()));
                if (t == 148) {   // Job Advancement: to level 80, the trial, the Conqueror
                    baseHp = p.getMaxHealth();
                    HunterAscension.handle(p, 20, 0);
                    if (HunterAscension.testInTrial(p)) bad.add("the Advancement Trial started below level 80");
                    HunterAscension.testGrant(p, Math.max(0, HunterAscension.ADV_LEVEL - HunterAscension.level(p)), 0);
                    HunterAscension.handle(p, 20, 0);
                    if (!HunterAscension.testInTrial(p)) bad.add("the Advancement Trial didn't start at level 80");
                    HunterAscension.testEndAdv(p, true);
                    if (!HunterAscension.advanced(p)) bad.add("passing the Advancement Trial didn't advance the job");
                    if ((HunterAscension.titles(p) & (1 << 4)) == 0) bad.add("advancing didn't earn the Ascendant title");
                    if ((HunterAscension.titles(p) & (1 << 3)) == 0) bad.add("passing the Job Change Trial didn't earn Trialbreaker");
                }
                if (t == 152) {
                    if (p.getMaxHealth() < baseHp + 3.9) bad.add(String.format("the Conqueror's +2 hearts weren't applied (%.1f -> %.1f)", baseHp, p.getMaxHealth()));
                    // a title worn: its passive on, and off again
                    var arm = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                    double a0 = arm.getValue();
                    HunterAscension.testTitles(p, 1 << 1, -1);
                    HunterAscension.handle(p, 19, 1);
                    if (arm.getValue() < a0 + 1.9) bad.add(String.format("wearing Unbroken gave %.1f armour, not +2", arm.getValue() - a0));
                    HunterAscension.handle(p, 19, 1);
                    if (arm.getValue() > a0 + 0.1) bad.add("taking Unbroken off left its armour");
                    HunterAscension.handle(p, 19, 2);
                    if (HunterAscension.title(p) == 2) bad.add("wore a title not earned");
                    // the System's lessons
                    int taught = HunterAscension.testTaught(p);
                    for (int bit : new int[]{0, 1, 2}) if ((taught & (1 << bit)) == 0) bad.add("the System never taught lesson " + bit);
                    // loadouts: save one, change who's equipped, apply it back
                    ShadowArmy.list(p).clear();
                    for (int k = 0; k < 3; k++) ShadowArmy.add(p, "minecraft:zombie", false);
                    ShadowArmy.handle(p, 16, 0, "");
                    for (net.minecraft.nbt.Tag tg : ShadowArmy.list(p)) ((net.minecraft.nbt.CompoundTag) tg).putBoolean("eq", false);
                    ShadowArmy.handle(p, 17, 0, "");
                    int eq = 0;
                    for (net.minecraft.nbt.Tag tg : ShadowArmy.list(p)) if (((net.minecraft.nbt.CompoundTag) tg).getBoolean("eq")) eq++;
                    if (eq != 3) bad.add("applying a saved loadout equipped " + eq + " of 3");
                    ShadowArmy.handle(p, 18, 0, "Vanguard");
                    if (!"Vanguard".equals(ShadowArmy.loadouts(p).getCompound(0).getString("name"))) bad.add("renaming a loadout didn't take");
                }
                if (t >= 156 && !bonded) {   // a bond: 50 kills with a shadow at your side (the shadows rise on the army's own tick: give them up to a second)
                    var out = ShadowArmy.out(p);
                    if (out.isEmpty() && t < 178) return false;
                    bonded = true;
                    if (out.isEmpty()) bad.add("no shadow out to bond");
                    else {
                        var e0 = ShadowArmy.find(p, out.get(0).armyId());
                        for (int k = 0; k < ShadowArmy.BOND_KILLS; k++) ShadowArmy.bondKill(p);
                        if (e0 == null || e0.getInt("trait") < 1) bad.add("50 kills side by side gave no trait");
                    }
                }
            } catch (Throwable x) { bad.add("threw " + x); }
            if (t < 180) return false;
            String ch = changes(before);
            if (!ch.isEmpty()) bad.add("changed the world: " + ch);
            ShadowArmy.recallAll(p); ShadowArmy.list(p).clear();
            if (bad.isEmpty()) pass(name, "level " + HunterAscension.level(p) + ", stats applied, trial done, market and Reckoning work, level-up surge, job change, advancement, titles, lessons, loadouts, bonds");
            else fail(name, String.join("; ", bad));
            HunterAscension.testReset(p);
            clearArea();
            return true;
        }
    }
}
