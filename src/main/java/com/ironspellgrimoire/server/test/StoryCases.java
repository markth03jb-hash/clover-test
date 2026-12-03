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

/** Game tests (queued by GameTestCases.build): Story. */
final class StoryCases {
    private StoryCases() {}


    /** Emberfall from waking to walking out with Corvin, then Corvin's first lesson. */
    public static final class StoryFlowTest extends Test {
        public StoryFlowTest() { super("ASHFALL: Emberfall, the Penitents, Corvin, the first lesson"); }
        @Override public Class<?>[] roots() { return STORY_ROOTS; }
        public final List<String> bad = new ArrayList<>();
        public Story.Party pt;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            pt = Story.testParty(p);
            Story.begin(p);
        }
        @Override public boolean tick(int t) {
            try {
                var s = p.server;
                if (t == 1) {
                    if (pt.ch != 0) bad.add("begin didn't start chapter 1 (ch " + pt.ch + ")");
                    if (!StoryStage.inside(p, pt, StoryStage.EMBER)) bad.add("begin didn't take the party into Emberfall");
                    if (pt.talk == null || !pt.talk.id.equals("wake")) bad.add("no opening scene");
                    if (!pt.flag("sun0")) bad.add("Emberfall wasn't built");
                    if (!p.getInventory().contains(new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.STORY_JOURNAL.get()))) bad.add("no Story Journal given");
                    Story.resolve(s, pt);
                }
                if (t == 25) {
                    var rift = StoryStage.rift(s);
                    if (StoryArc1.npcs(rift, pt, AddonEntities.STORY_ILSA.get()).isEmpty()) bad.add("Ilsa isn't in the village");
                    var at = StoryArc1.pos(pt, StoryStage.EMBER, StoryArc1.ILSA);
                    p.teleportTo(at.x + 2, at.y, at.z);
                }
                if (t == 45) {
                    if (pt.step != 1 || pt.talk == null || !pt.talk.id.equals("ilsa")) bad.add("reaching Ilsa didn't start her scene (step " + pt.step + ")");
                    Story.resolve(s, pt);
                    if (pt.step != 2) bad.add("after her scene the Penitents don't come");
                }
                if (t == 60 || t == 80) {
                    if (StoryArc1.penitents(StoryStage.rift(s), pt, StoryStage.EMBER).isEmpty()) bad.add("wave " + pt.count("wave") + " didn't come");
                    StoryArc1.testWaveClear(s, pt);
                }
                if (t == 100) {
                    boolean hand = false;
                    for (var m : StoryArc1.penitents(StoryStage.rift(s), pt, StoryStage.EMBER)) hand |= m.getPersistentData().getBoolean("isg_hand");
                    if (!hand) bad.add("Sallow's Hand isn't in the third wave");
                }
                if (t == 200) {
                    if (!pt.flag("ilsaTaken")) bad.add("they didn't take Ilsa");
                    StoryArc1.testWaveClear(s, pt);
                }
                if (t == 380) {
                    if (pt.step != 3 || pt.talk == null || !pt.talk.id.equals("corvin_meet")) bad.add("Corvin didn't come (step " + pt.step + ")");
                    Story.resolve(s, pt);
                    var pad = StoryArc1.pos(pt, StoryStage.EMBER, StoryArc1.GATE_PAD);
                    p.teleportTo(pad.x, pad.y, pad.z);
                }
                if (t == 470) {
                    if (pt.ch != 1) bad.add("the gate's circle didn't end the chapter (ch " + pt.ch + ", step " + pt.step + ")");
                    if (StoryStage.inStage(p)) bad.add("still in Emberfall after leaving");
                    if (p.level() != s.overworld()) p.teleportTo(s.overworld(), home.x, home.y, home.z, 0f, 0f);
                }
                if (t == 520) {
                    var c = pt.corvin == null ? null : sl().getEntity(pt.corvin);
                    if (!(c instanceof com.ironspellgrimoire.entity.StoryNpc n) || !n.follower) bad.add("Corvin doesn't walk with the party");
                    pt.add("cast", 40); pt.add("night", 12); pt.add("elite", 1);
                    if (c instanceof com.ironspellgrimoire.entity.StoryNpc n) StoryArc1.talkTo(p, n);
                    if (pt.talk == null || !pt.talk.id.equals("corvin_lesson")) bad.add("Corvin's lesson didn't play when the goals were met");
                    Story.resolve(s, pt);
                    if (pt.ch != 2) bad.add("the lesson didn't open chapter 3");
                    storyHome(); clearArea();
                    if (bad.isEmpty()) pass(name, "began in Emberfall (built, journal given), Ilsa's scene, three waves with the Hand, Ilsa taken, Corvin came, out through the gate, Corvin follows, his lesson opened chapter 3");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); try { storyHome(); } catch (Throwable ignored) {} clearArea(); return true; }
        }
    }

    /** The vote, the Brand, the patrols' pages, Sallow's Rosary. */
    public static final class StoryPartsTest extends Test {
        public StoryPartsTest() { super("ASHFALL: votes, the Brand, pages, the Rosary"); }
        @Override public Class<?>[] roots() { return STORY_ROOTS; }
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); Story.testClear(p.server); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            try {
                var s = p.server;
                Story.Party pt = Story.testParty(p);
                // the vote: majority, a tie to the leader, a tie without the leader to the first
                UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
                pt.leader = a;
                var talk = new Story.Talk("x", Story.lines("narrator", "."), new String[]{"one", "two"}, 0);
                talk.votes.put(a, 0); talk.votes.put(b, 1); talk.votes.put(c, 1);
                if (Story.decide(pt, talk) != 1) bad.add("the majority didn't win");
                talk.votes.remove(c);
                if (Story.decide(pt, talk) != 0) bad.add("a tie didn't go the leader's way");
                talk.votes.clear(); talk.votes.put(b, 1); talk.votes.put(c, 0);
                if (Story.decide(pt, talk) != 0) bad.add("a tie without the leader didn't go to the first choice");
                pt.leader = p.getUUID();
                // the Brand
                Brand.testReset(p);
                Story.setBrand(p, 0);
                Brand.use(p);
                var sp = p.getAttribute(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.SPELL_POWER.get());
                if (sp != null && sp.getModifier(Brand.POWER) != null) bad.add("the Brand burned before it woke");
                Story.setBrand(p, 1);
                Brand.use(p);
                if (sp == null || sp.getModifier(Brand.POWER) == null) bad.add("Brand I didn't raise spell power");
                if (!Brand.burning(p)) bad.add("Brand I isn't burning");
                long sleeps = Brand.st(p)[1];
                Brand.use(p);
                if (Brand.st(p)[1] != sleeps) bad.add("the Brand burned again while it slept");
                // a patrol's last Penitent drops a page; reading it counts
                StoryArc1.toChapter(s, pt, 2);
                var m = AddonEntities.PENITENT.get().create(sl());
                if (m != null) {
                    m.moveTo(home.x + 3, home.y, home.z + 3, 0, 0);
                    StoryArc1.tag(m, pt, -1);
                    m.getPersistentData().putInt("isg_patrol", 1);
                    sl().addFreshEntity(m);
                    m.hurt(p.damageSources().playerAttack(p), 999f);
                    boolean page = !sl().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, m.getBoundingBox().inflate(4), i -> i.getItem().is(com.ironspellgrimoire.registry.AddonItemRegistry.ASHEN_PAGE.get())).isEmpty();
                    if (!page) bad.add("the patrol's last Penitent dropped no page");
                }
                StoryArc1.readPage(p, 0);
                StoryArc1.readPage(p, 0);
                if (pt.count("pages") != 1) bad.add("reading a page counted " + pt.count("pages") + " (want 1, once)");
                // Sallow's Rosary: the killing blow leaves you at 1, once
                ItemStack r = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SALLOW_ROSARY.get());
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, r));
                FolkCharms.ROSARY.remove(p.getUUID());
                var e1 = new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().generic());
                FolkCharms.onDeath(e1);
                if (!e1.isCanceled() || p.getHealth() > 1.01f) bad.add("the Rosary didn't hold off death");
                var e2 = new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().generic());
                FolkCharms.onDeath(e2);
                if (e2.isCanceled()) bad.add("the Rosary held twice in two minutes");
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, ItemStack.EMPTY));
                Story.sync(p, "journal");
            } catch (Throwable x) { bad.add("threw " + x); }
            try { storyHome(); } catch (Throwable ignored) {}
            resetPlayer(true); clearArea();
            if (bad.isEmpty()) pass(name, "majority wins, ties to the leader, Brand I burns once per sleep, a patrol's page drops and counts once, the Rosary holds once");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The chapel: the nave, Sallow's fight to his knees, the vote, the arc's end. */
    public static final class SallowTest extends Test {
        public SallowTest() { super("ASHFALL: the chapel and Father Sallow"); }
        @Override public Class<?>[] roots() { return STORY_ROOTS; }
        public final List<String> bad = new ArrayList<>();
        public Story.Party pt;
        public com.ironspellgrimoire.entity.FatherSallow b;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            pt = Story.testParty(p);
            StoryArc1.toChapter(p.server, pt, 3);
            StoryArc1.enterChapel(p.server, pt, p);
        }
        public void go(double z) { var at = StoryStage.at(pt.id, StoryStage.CHAPEL, 0, 0, z); p.teleportTo(at.x, at.y, at.z); }
        @Override public boolean tick(int t) {
            try {
                var s = p.server;
                var rift = StoryStage.rift(s);
                if (t == 1) {
                    if (pt.ch != 4 || !StoryStage.inside(p, pt, StoryStage.CHAPEL)) bad.add("the door didn't take the party into the chapel (ch " + pt.ch + ")");
                    if (!pt.flag("sun1")) bad.add("the chapel wasn't built");
                }
                if (t == 15) { if (pt.talk == null || !pt.talk.id.equals("chapel_enter")) bad.add("no scene on entering"); Story.resolve(s, pt); go(15); }
                if (t == 30) { if (pt.step != 2 || StoryArc1.penitents(rift, pt, StoryStage.CHAPEL).isEmpty()) bad.add("the nave's Penitents didn't rise (step " + pt.step + ")"); StoryArc1.testWaveClear(s, pt); }
                if (t == 45) go(29);
                if (t == 60) { if (pt.talk == null || !pt.talk.id.equals("sallow_meet")) bad.add("no scene at the altar (step " + pt.step + ")"); Story.resolve(s, pt); }
                if (t == 75) {
                    var l = StoryArc1.sallow(rift, pt);
                    if (l.isEmpty()) { bad.add("Father Sallow didn't come"); fail(name, String.join("; ", bad)); storyHome(); clearArea(); return true; }
                    b = l.get(0);
                    if (Math.abs(b.getMaxHealth() - 320f) > 1f) bad.add("his health is " + b.getMaxHealth() + " for one mage (want 320)");
                    b.setPhase(3); SallowAI.phase(b, 3);
                    if (!pt.flag("ilsaFled") || !StoryArc1.npcs(rift, pt, AddonEntities.STORY_ILSA.get()).isEmpty()) bad.add("Ilsa didn't break out at stage 3");
                    b.setTransforming(0);
                    b.setHealth(5f);
                    b.hurt(p.damageSources().playerAttack(p), 30f);
                    if (!b.isAlive()) bad.add("a blow killed him - he should yield");
                    if (!b.yielded()) bad.add("he didn't yield at the last of his health");
                    if (pt.step != 6 || pt.talk == null || pt.talk.choices.length != 2) bad.add("no vote when he yielded (step " + pt.step + ")");
                    Story.vote(p, pt, "sallow_yield", 1);
                    if (!pt.flag("sallowKilled")) bad.add("the vote to end him didn't");
                    if (pt.talk == null || !pt.talk.id.equals("sallow_killed")) bad.add("no scene after the vote");
                    Story.resolve(s, pt);
                    boolean hook = p.getInventory().contains(new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SALLOW_HOOK.get()));
                    if (!hook) bad.add("no Sallow's Hook for ending him");
                    if (pt.talk == null || !pt.talk.id.equals("arc1_end")) bad.add("no closing scene");
                    Story.resolve(s, pt);
                    go(1);
                }
                if (t == 160) {
                    if (pt.ch != 5) bad.add("the circle didn't end the arc (ch " + pt.ch + ", step " + pt.step + ")");
                    if (StoryStage.inStage(p)) bad.add("still in the chapel");
                    boolean core = false;
                    for (ItemStack it : p.getInventory().items) core |= it.is(com.ironspellgrimoire.registry.AddonItemRegistry.MANA_CORE.get()) && BossRules.coreTier(it) == 2;
                    if (!core) bad.add("no tier II core for the arc");
                    p.getInventory().clearContent();
                    storyHome(); clearArea();
                    if (bad.isEmpty()) pass(name, "entered by the door, the nave rose, the altar scene, Sallow at 320 health, Ilsa broke out at stage 3, he yielded instead of dying, the vote ended him, the Hook, the closing scene, out through the circle with the arc's reward");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); try { storyHome(); } catch (Throwable ignored) {} clearArea(); return true; }
        }
    }


    /**
     * ASHFALL, Arc II, played through by a script: whatever the story is waiting for, the test does - reads the
     * scenes, steps on the circles, brings the bouts down, walks the catacomb - and checks the milestones on the way.
     * From the start (to the ledger), or from the ledger to the end (throwing the final).
     */
    public static final class ProvingTest extends Test {
        public final boolean late;
        public ProvingTest(boolean late) { super(late ? "ASHFALL Arc II: the catacomb, the semifinal, the thrown final, the vault, Brand II" : "ASHFALL Arc II: Cindermarch, the qualifiers, Brannoch, Tamsin"); this.late = late; }
        @Override public Class<?>[] roots() { return new Class<?>[]{Story.class, StoryArc1.class, StoryArc2.class, StoryStage.class, StoryStage2.class, Brand.class, TamsinAI.class, VeyAI.class, Rivals.class,
                com.ironspellgrimoire.entity.TamsinDuelist.class, com.ironspellgrimoire.entity.MagistrateVey.class, com.ironspellgrimoire.entity.Warden.class, com.ironspellgrimoire.entity.YieldingBoss.class}; }
        public final List<String> bad = new ArrayList<>(), seen = new ArrayList<>();
        public Story.Party pt;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            Brand.testReset(p);
            pt = Story.testParty(p);
            StoryArc1.toChapter(p.server, pt, 5);
            Story.begin(p);
            if (late) StoryArc2.toChapter(p.server, pt, 3);
        }
        public void go(int place, double x, double y, double z) { var at = StoryStage.at(pt.id, place, x, y, z); p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 0, 0); }
        public void mark(String m) { if (!seen.contains(m)) seen.add(m); }
        @Override public boolean tick(int t) {
            try {
                var s = p.server;
                var rift = StoryStage.rift(s);
                if (t == 1) {
                    if (pt.arc != 2 || !pt.flag("sun2") || !StoryStage.inside(p, pt, StoryStage.ARENA)) bad.add("Arc II didn't begin in the arena (arc " + pt.arc + ", ch " + pt.ch + ")");
                    return false;
                }
                if (t > (late ? 2200 : 1800)) {
                    bad.add("stuck at chapter " + pt.ch + " step " + pt.step + " (seen: " + String.join(", ", seen) + ")");
                    finish();
                    return true;
                }
                if (t % 5 != 0) return false;
                if (pt.talk != null) {
                    mark(pt.talk.id);
                    if (pt.talk.choices.length > 0) Story.vote(p, pt, pt.talk.id, 1);   // throw the final
                    else Story.resolve(s, pt);
                    return false;
                }
                if (!late && pt.ch >= 3) { finish(); return true; }
                if (pt.ch >= 7) { finish(); return true; }
                switch (pt.ch) {
                    case 0 -> {
                        if (pt.step == 1) go(StoryStage.ARENA, 0, 0, 0);
                        if (pt.step == 2) { if (!StoryArc2.bouts(rift, pt).isEmpty()) mark("qualifier"); StoryArc2.testClearBout(s, pt); }
                        if (pt.step == 3) go(StoryStage.ARENA, 2, 0, 34);
                    }
                    case 1, 4 -> {
                        if (pt.step == 0) go(StoryStage.ARENA, 0, 0, 0);
                        if (pt.step == 1) for (var m : StoryArc2.bouts(rift, pt)) if (m instanceof com.ironspellgrimoire.entity.Rival r && !r.yielded) { mark("rival" + pt.ch); Rivals.yieldNow(r); }
                    }
                    case 2 -> {
                        if (pt.step == 0) go(StoryStage.ARENA, 0, 0, 0);
                        if (pt.step == 1) for (var m : StoryArc2.bouts(rift, pt)) if (m instanceof com.ironspellgrimoire.entity.TamsinDuelist d) {
                            mark("tamsin bout");
                            d.setTransforming(0); d.setHealth(3f); d.hurt(p.damageSources().playerAttack(p), 10f);
                            if (!d.isAlive()) bad.add("a blow killed Tamsin - she should yield");
                        }
                        if (pt.step == 4) go(StoryStage.ARENA, 2, 0, 34);
                    }
                    case 3 -> {
                        for (int i = 0; i < StoryStage2.ROOMS.length; i++) {
                            int[] rm = StoryStage2.ROOMS[i];
                            if (pt.flag("room" + i + "read")) continue;
                            if (pt.flag("room" + i + "woke")) { mark("wardens"); StoryArc2.testClearBout(s, pt); }
                            go(StoryStage.ARENA, rm[0], StoryStage2.CY, rm[1]);
                            break;
                        }
                    }
                    case 5 -> {
                        if (pt.step == 1) go(StoryStage.ARENA, 0, 0, 0);
                        if (pt.step == 2) mark("final bout");
                    }
                    case 6 -> {
                        if (pt.step == 1) for (var b : StoryArc2.vey(rift, pt)) { mark("vey"); b.hurt(b.damageSources().fellOutOfWorld(), Float.MAX_VALUE); }
                        if (pt.step == 5) go(StoryStage.VAULT, 0, 0, 0);
                    }
                    default -> {}
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); try { storyHome(); } catch (Throwable ignored) {} clearArea(); return true; }
        }
        public void finish() {
            String[] want = late ? new String[]{"wardens", "proof", "rival4", "twins_after", "vey_offer", "final bout", "throw_final", "vault_throw", "vey", "tamsin_grimoire", "brand2"}
                    : new String[]{"trials_arrive", "qualifier", "tamsin_meet", "rival1", "brannoch_after", "tamsin bout", "tamsin_taken", "cell_empty"};
            for (String w : want) if (!seen.contains(w)) bad.add("never saw " + w);
            if (late) {
                if (pt.ch != 7) bad.add("the arc didn't end (ch " + pt.ch + ")");
                if (pt.count("ledger") < 3 && pt.ch == 3) bad.add("the ledger pages didn't count");
                if (!pt.flag("threw")) bad.add("the vote to throw the final wasn't kept");
                if (Story.brand(p) < 2) bad.add("Brand II didn't wake (stage " + Story.brand(p) + ")");
                boolean token = p.getInventory().contains(new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.CINDER_TOKEN.get()));
                if (!token) bad.add("no Cindermarch Token for throwing the final");
                // Brand II's price: a second of burning costs a point of health
                Brand.testReset(p);
                Brand.use(p);
                p.setHealth(10f);
                int keep = p.tickCount;
                p.tickCount = 40;
                Brand.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
                p.tickCount = keep;
                if (!(p.getHealth() < 10f)) bad.add("Brand II took no health while it burned");
            } else if (pt.ch != 3) bad.add("the cells didn't open chapter 4 (ch " + pt.ch + ")");
            p.getInventory().clearContent();
            try { storyHome(); } catch (Throwable ignored) {}
            resetPlayer(true); clearArea();
            if (bad.isEmpty()) pass(name, "played through: " + String.join(", ", seen));
            else fail(name, String.join("; ", bad));
        }
    }

    public static final class HollowWarTest extends Test {
        public final boolean down;
        public HollowWarTest(boolean down) { super(down ? "ASHFALL Arc III: the road, holding the Brand, the hives, the siege, the Mother, going down" : "ASHFALL Arc III: the Mother, holding Ashwick, Sedge's Reed"); this.down = down; }
        @Override public Class<?>[] roots() { return new Class<?>[]{Story.class, StoryArc1.class, StoryArc3.class, StoryStage.class, StoryStage3.class, Brand.class, MotherAI.class, FolkCharms.class,
                com.ironspellgrimoire.entity.MotherBelow.class, com.ironspellgrimoire.entity.Militia.class, com.ironspellgrimoire.entity.AddonBoss.class}; }
        public final List<String> bad = new ArrayList<>(), seen = new ArrayList<>();
        public Story.Party pt;
        public int burns;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            Brand.testReset(p);
            pt = Story.testParty(p);
            StoryArc1.toChapter(p.server, pt, 5);
            Story.begin(p);
            StoryArc2.toChapter(p.server, pt, 7);
            Story.setBrand(p, 2); pt.brand = 2;
            if (!Story.nextArc(pt)) bad.add("Arc II done didn't offer the next arc");
            Story.begin(p);
            if (!down) { StoryArc3.toChapter(p.server, pt, 4); go(StoryStage.DEEP, 0, 0, 18); }
        }
        public void go(int place, double x, double y, double z) { var at = StoryStage.at(pt.id, place, x, y, z); p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 0, 0); }
        public void go(int place, double[] a) { go(place, a[0], a[1], a[2]); }
        public void mark(String m) { if (!seen.contains(m)) seen.add(m); }
        public void clearFoes(net.minecraft.server.level.ServerLevel rift) { for (var m : StoryArc3.foes(rift, pt)) { mark(m instanceof com.ironspellgrimoire.entity.WildFolk w && w.kind == com.ironspellgrimoire.entity.WildFolk.Kind.DEEPWARDEN ? "deepwarden" : "hollowfolk"); m.discard(); } }
        public void brandTick() {
            int keep = p.tickCount; p.tickCount = 40;
            Brand.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
            p.tickCount = keep;
        }
        @Override public boolean tick(int t) {
            try {
                var s = p.server;
                var rift = StoryStage.rift(s);
                if (t == 1) {
                    if (pt.arc != 3) bad.add("Arc III didn't begin (arc " + pt.arc + ", ch " + pt.ch + ")");
                    if (down && !StoryStage.inside(p, pt, StoryStage.ASHWICK)) bad.add("Arc III didn't begin at Ashwick");
                    return false;
                }
                if (t > (down ? 3600 : 1600)) {
                    bad.add("stuck at chapter " + pt.ch + " step " + pt.step + " (seen: " + String.join(", ", seen) + ")");
                    finish();
                    return true;
                }
                if (t % 5 != 0) return false;
                p.setHealth(p.getMaxHealth());
                if (pt.talk != null) {
                    mark(pt.talk.id);
                    if (pt.talk.choices.length > 0) Story.vote(p, pt, pt.talk.id, down ? 1 : 0);
                    else Story.resolve(s, pt);
                    return false;
                }
                if (pt.ch >= 7) { finish(); return true; }
                switch (pt.ch) {
                    case 0 -> {
                        if (!StoryStage.inStage(p)) go(StoryStage.ASHWICK, StoryStage3.ASHWICK_SPAWN);
                        if (pt.step == 1) clearFoes(rift);
                        if (pt.step == 3) go(StoryStage.ASHWICK, StoryStage3.GATE);
                    }
                    case 1 -> {
                        if (t % 20 != 0) return false;
                        if (StoryStage.inStage(p)) bad.add("still in Ashwick for the fights to hold the Brand");
                        burns++;
                        Brand.testBurnOut(p, burns != 1);   // the first: fell under half - it mustn't count
                        brandTick();
                        if (burns == 1 && pt.count("held") != 0) bad.add("a burn that fell under half health counted as held");
                        if (burns > 1) mark("held");
                    }
                    case 2 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.TUNNELS)) {   // down the well
                            if (seen.contains("well")) bad.add("left the tunnels");
                            go(StoryStage.ASHWICK, StoryStage3.WELL[0], -3, StoryStage3.WELL[2]);
                            return false;
                        }
                        mark("well");
                        for (int i = 0; i < 3; i++) {
                            if (pt.n.getBoolean("hive" + i + "burnt")) {
                                var c = StoryStage.at(pt.id, StoryStage.TUNNELS, StoryStage3.HIVES[i][0], 1, StoryStage3.HIVES[i][1]);
                                if (rift.getBlockState(net.minecraft.core.BlockPos.containing(c)).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) mark("hive burnt");
                                else bad.add("hive " + i + " counted burnt but its heart still glows");
                                continue;
                            }
                            go(StoryStage.TUNNELS, StoryStage3.HIVES[i][0] + 2, 0, StoryStage3.HIVES[i][1]);
                            if (pt.n.getBoolean("hive" + i + "woke")) clearFoes(rift);
                            if (!Brand.burning(p)) { Brand.testReset(p); Brand.use(p); }
                            break;
                        }
                    }
                    case 3 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.ASHWICK)) go(StoryStage.ASHWICK, 0, 0, 6);
                        if (pt.step == 1) {
                            if (!rift.getEntitiesOfClass(com.ironspellgrimoire.entity.Militia.class, p.getBoundingBox().inflate(60), m -> m.isAlive()).isEmpty()) mark("militia");
                            clearFoes(rift);
                        }
                    }
                    case 4 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.DEEP)) bad.add("the siege didn't take the party down to the deep");
                        for (var b : StoryArc3.mother(rift, pt)) {
                            mark("mother");
                            BossIntro.testRelease(p.getUUID());
                            b.setTransforming(0);
                            b.setHealth(b.getMaxHealth() * 0.5f + 0.005f);   // a hair over the line: what armour leaves of the blow still crosses it
                            b.hurt(p.damageSources().playerAttack(p), 10f);
                        }
                    }
                    case 5 -> {
                        clearFoes(rift);
                        if (pt.flag("down") && !StoryArc1.npcs(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_REFUGEE.get()).isEmpty()
                                && StoryStage.inside(p, pt, StoryStage.DEEP)) mark("cages");
                        if (pt.flag("hold") && StoryStage.inside(p, pt, StoryStage.ASHWICK)) mark("back up");
                        for (var b : StoryArc3.mother(rift, pt)) {
                            mark("mother again");
                            if (b.half != 2 || b.getHealth() > b.getMaxHealth() * 0.51f) bad.add("the second half didn't start at half health");
                            if (pt.flag("hold") && b.getPersistentData().getInt("isg_place") != StoryStage.ASHWICK) bad.add("holding Ashwick, the Mother didn't come up into the village");
                            BossIntro.testRelease(p.getUUID());
                            b.setTransforming(0); b.setPhase(3);
                            b.setHealth(2f);
                            b.hurt(p.damageSources().playerAttack(p), 10f);
                        }
                    }
                    case 6 -> go(pt.flag("down") ? StoryStage.DEEP : StoryStage.ASHWICK, pt.flag("down") ? StoryArc3.EXIT_DEEP : StoryStage3.GATE);
                    default -> {}
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); try { storyHome(); } catch (Throwable ignored) {} clearArea(); return true; }
        }
        public void finish() {
            String[] want = down ? new String[]{"exodus_arrive", "hollowfolk", "sedge_meet", "maren_gate", "held", "brand_held", "well", "hive burnt", "tunnels_done", "siege_begins", "militia",
                    "deepwarden", "siege_won", "mother_wakes", "mother", "mother_retreats", "the_choice", "go_down", "cages", "mother again", "aftermath_down"}
                    : new String[]{"mother_wakes", "mother", "mother_retreats", "the_choice", "hold_up", "back up", "mother again", "aftermath_hold"};
            for (String w : want) if (!seen.contains(w)) bad.add("never saw " + w);
            if (pt.ch != 7) bad.add("the arc didn't end (ch " + pt.ch + ")");
            if (down != pt.flag("down") || down == pt.flag("hold")) bad.add("the vote wasn't kept");
            var charm = down ? com.ironspellgrimoire.registry.AddonItemRegistry.FENWATER_BEADS.get() : com.ironspellgrimoire.registry.AddonItemRegistry.SEDGE_REED.get();
            if (!p.getInventory().contains(new ItemStack(charm))) bad.add("no " + new ItemStack(charm).getHoverName().getString() + " at the end");
            if (down) {
                if (!pt.flag("brandHeld")) bad.add("holding the Brand three times didn't mark it held");
                // held: Cinderheart takes a point every 2 s, not every second
                Brand.testReset(p); Brand.use(p);
                p.setHealth(10f);
                int keep = p.tickCount;
                p.tickCount = 20;
                Brand.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
                boolean took1 = p.getHealth() < 10f;
                p.tickCount = 40;
                Brand.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
                p.tickCount = keep;
                if (took1) bad.add("held, Brand II still took health every second");
                if (!(p.getHealth() < 10f)) bad.add("held, Brand II took nothing at all");
                Brand.testReset(p);
            }
            p.getInventory().clearContent();
            try { storyHome(); } catch (Throwable ignored) {}
            resetPlayer(true); clearArea();
            if (bad.isEmpty()) pass(name, "played through: " + String.join(", ", seen));
            else fail(name, String.join("; ", bad));
        }
    }

    /** ASHFALL Arc IV, batch 1: chapters 1-3, the Arc III choice's allies, Brand III. */
    public static final class FallenStarTest extends Test {
        public final boolean down;
        public FallenStarTest(boolean down) { super(down ? "ASHFALL Arc IV: Lanternmere, the crater (Sedge guides), the Choir, the hill - Share, the ridge, the Maw" : "ASHFALL Arc IV: the Choir with Maren's militia, the hill - Seal, the ridge, the Maw"); this.down = down; }
        @Override public Class<?>[] roots() { return new Class<?>[]{Story.class, StoryArc1.class, StoryArc4.class, StoryStage.class, StoryStage4.class, Brand.class, StarBrand.class, VeiledChoir.class, WildFolkAI.class,
                com.ironspellgrimoire.entity.WildFolk.class, com.ironspellgrimoire.entity.Militia.class, MawAI.class, com.ironspellgrimoire.entity.StarlessMaw.class, com.ironspellgrimoire.entity.Reacher.class}; }
        public final List<String> bad = new ArrayList<>(), seen = new ArrayList<>();
        public Story.Party pt;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            Brand.testReset(p);
            pt = Story.testParty(p);
            StoryArc1.toChapter(p.server, pt, 5);
            Story.begin(p);
            StoryArc2.toChapter(p.server, pt, 7);
            Story.begin(p);
            StoryArc3.toChapter(p.server, pt, 7);
            pt.set(down ? "down" : "hold");
            Story.setBrand(p, 2); pt.brand = 2;
            if (!Story.nextArc(pt)) bad.add("Arc III done didn't offer Arc IV");
            Story.begin(p);
            if (!down) { StoryArc4.toChapter(p.server, pt, 2); go(StoryStage.LANTERN, StoryStage4.LANTERN_SPAWN); }
        }
        public void go(int place, double x, double y, double z) { var at = StoryStage.at(pt.id, place, x, y, z); p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 0, 0); }
        public void go(int place, double[] a) { go(place, a[0], a[1], a[2]); }
        public void mark(String m) { if (!seen.contains(m)) seen.add(m); }
        public void clearFoes(net.minecraft.server.level.ServerLevel rift) {
            for (var m : StoryArc4.foes(rift, pt)) {
                mark(m instanceof com.ironspellgrimoire.entity.WildFolk w ? (w.kind.family == com.ironspellgrimoire.entity.WildFolk.Family.CHOIR ? (w.kind == com.ironspellgrimoire.entity.WildFolk.Kind.CHOIR_PRECENTOR ? "precentor" : "choir") : "hollowfolk") : "foe");
                m.discard();
            }
        }
        @Override public boolean tick(int t) {
            try {
                var s = p.server;
                var rift = StoryStage.rift(s);
                if (t == 1) {
                    if (pt.arc != 4) bad.add("Arc IV didn't begin (arc " + pt.arc + ", ch " + pt.ch + ")");
                    if (down && !StoryStage.inside(p, pt, StoryStage.LANTERN)) bad.add("Arc IV didn't begin in Lanternmere");
                    if (down != pt.flag("arc3down") || down == pt.flag("arc3hold")) bad.add("Arc III's choice wasn't carried over");
                    return false;
                }
                if (t > 3600) { bad.add("stuck at chapter " + pt.ch + " step " + pt.step + " (seen: " + String.join(", ", seen) + ")"); finish(); return true; }
                if (t % 5 != 0) return false;
                p.setHealth(p.getMaxHealth());
                if (pt.talk != null) {
                    mark(pt.talk.id);
                    if (pt.talk.choices.length > 0) Story.vote(p, pt, pt.talk.id, down ? 0 : 1);   // down: Share, hold: Seal
                    else Story.resolve(s, pt);
                    return false;
                }
                if (pt.ch >= 7) { finish(); return true; }
                switch (pt.ch) {
                    case 0 -> {
                        if (!StoryStage.inStage(p)) go(StoryStage.LANTERN, StoryStage4.LANTERN_SPAWN);
                        if (pt.step >= 1 && pt.step <= 3) {
                            for (int i = 0; i < 3; i++) if (!pt.n.getBoolean("seen" + i)) { go(StoryStage.LANTERN, StoryStage4.SCORCHES[i][0], 0, StoryStage4.SCORCHES[i][1]); break; }
                        }
                        if (pt.step == 4) clearFoes(rift);
                    }
                    case 1 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.CRATER)) { bad.add("the crater chapter isn't in the crater"); go(StoryStage.CRATER, StoryStage4.CRATER_SPAWN); }
                        if (pt.flag("arc3down") && !StoryArc1.npcs(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_SEDGE.get()).isEmpty()) mark("sedge guides");
                        if (pt.step == 1) clearFoes(rift);
                        if (pt.step == 2) { go(StoryStage.CRATER, 0, -6, 0); if (!Brand.burning(p)) { Brand.testReset(p); Brand.use(p); } }
                    }
                    case 2 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.LANTERN)) go(StoryStage.LANTERN, StoryStage4.LANTERN_SPAWN);
                        if (pt.flag("arc3hold") && !rift.getEntitiesOfClass(com.ironspellgrimoire.entity.Militia.class, p.getBoundingBox().inflate(60), m -> m.isAlive()).isEmpty()) mark("militia");
                        if (pt.step == 1 || pt.step == 3) clearFoes(rift);
                    }
                    case 3 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.HILL)) { bad.add("chapter 4 isn't on the Broken Hill"); go(StoryStage.HILL, StoryStage4.HILL_SPAWN); }
                        if (!StoryArc1.npcs(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_ILSA_LIGHT.get()).isEmpty()) mark("ilsa light");
                        if (pt.step == 1) clearFoes(rift);
                        if (pt.step == 2) go(StoryStage.HILL, StoryStage4.HILL_ILSA[0], StoryStage4.HILL_ILSA[1], StoryStage4.HILL_ILSA[2] + 1.5);
                    }
                    case 4 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.RIDGE)) { bad.add("chapter 5 isn't on Emberfall Ridge"); go(StoryStage.RIDGE, StoryStage4.RIDGE_SPAWN); }
                        if (!rift.getEntitiesOfClass(com.ironspellgrimoire.entity.Reacher.class, p.getBoundingBox().inflate(60)).isEmpty()) mark("reacher");
                        if (!StoryArc1.npcs(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_ILSA_LIGHT.get()).isEmpty()) mark("ilsa light");
                        if (pt.step == 1 || pt.step == 2) clearFoes(rift);
                        if (pt.step == 2) { mark("tasting"); pt.n.putLong("tasteAt", s.overworld().getGameTime() - StoryArc4.TASTE); }   // (the 60 s hold, skipped)
                    }
                    case 5 -> {
                        if (!StoryStage.inside(p, pt, StoryStage.HEART)) { bad.add("chapter 6 isn't at the Last Light"); go(StoryStage.HEART, StoryStage4.HEART_SPAWN); }
                        var maws = StoryArc4.maw(rift, pt);
                        if (!maws.isEmpty()) {
                            mark("maw");
                            var b = maws.get(0);
                            if (b.phase() == 1) {
                                if (!Brand.burning(p)) { Brand.testReset(p); Brand.use(p); }
                                b.setHealth(b.getMaxHealth() * 2f / 3f + 1f);
                                b.hurt(p.damageSources().magic(), 10f);
                                if (b.phase() != 2) bad.add("the Maw didn't reach phase 2");
                                if (Brand.burning(p)) bad.add("Starless Sky didn't put the Brand out");
                            } else if (pt.flag("starWoke")) {
                                if (Story.brand(p) >= 5) mark("starborn");
                                b.hurt(p.damageSources().genericKill(), 99999f);
                            }
                        }
                    }
                    default -> {}
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); try { storyHome(); } catch (Throwable ignored) {} clearArea(); return true; }
        }
        public void finish() {
            String[] want = down ? new String[]{"lantern_arrive", "scorch_1", "scorch_2", "scorch_3", "hollowfolk", "ilsa_found", "crater_arrive", "sedge guides", "crater_clear", "vision",
                    "vision_after", "hunters_begin", "choir", "corvin_wounded", "precentor_comes", "precentor", "hunters_won",
                    "hill_arrive", "ilsa light", "hill_clear", "ilsa_choice", "share_after",
                    "ridge_arrive", "reacher", "maw_tastes", "tasting", "maw_comes", "heart_arrive", "maw", "star_wakes", "starborn", "ending_share"}
                    : new String[]{"hunters_begin", "militia", "choir", "corvin_wounded", "precentor_comes", "precentor", "hunters_won",
                    "hill_arrive", "ilsa light", "hill_clear", "ilsa_choice", "seal_after",
                    "ridge_arrive", "reacher", "maw_tastes", "tasting", "maw_comes", "heart_arrive", "maw", "star_wakes", "starborn", "ending_seal"};
            for (String w : want) if (!seen.contains(w)) bad.add("never saw " + w);
            if (pt.ch != 7) bad.add("Arc IV should be complete (ch " + pt.ch + ")");
            if (Story.brand(p) < 5) bad.add("no Brand V at the end (" + Story.brand(p) + ")");
            if (down != pt.flag("share") || down == pt.flag("seal")) bad.add("the vote wasn't kept (share " + pt.flag("share") + ", seal " + pt.flag("seal") + ")");
            if (Story.brand(p) < 3) bad.add("no Brand III after the crater (" + Story.brand(p) + ")");
            if (!pt.flag("flareStep")) bad.add("no Flare Step after the hunters");
            Brand.testReset(p);
            p.getInventory().clearContent();
            try { storyHome(); } catch (Throwable ignored) {}
            resetPlayer(true); clearArea();
            if (bad.isEmpty()) pass(name, "played through: " + String.join(", ", seen));
            else fail(name, String.join("; ", bad));
        }
    }

    /** Brand III with any grimoire: spell hits leave star marks that burst 2 s later; Flare Step blinks; the Choir drink mana; the spell list is untouched. */
    public static final class StarBrandTest extends Test {
        public StarBrandTest() { super("Brand III: Star Spark marks, Flare Step, the Choir's drain"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Brand.class, StarBrand.class, VeiledChoir.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h;
        public float before;
        public java.util.Set<String> pagesBefore;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            Story.testClear(p.server);
            Brand.testReset(p); StarBrand.testReset(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 3); pt.brand = 3; pt.set("flareStep");
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    ItemStack b = windBook(p, false);
                    pagesBefore = pages(b);
                    Brand.use(p);
                    if (!Brand.burning(p)) bad.add("Brand III didn't light");
                    h = EntityType.HUSK.create(sl()); h.moveTo(home.x, home.y, home.z + 4, 0, 0); h.setNoAi(true); sl().addFreshEntity(h);
                    var spell = com.ironspellgrimoire.registry.AddonSpellRegistry.SPIRIT_OF_ZEPHYR.get();
                    io.redspace.ironsspellbooks.damage.DamageSources.applyDamage(h, 2f, spell.getDamageSource(p));
                    if (!StarBrand.testMarked(h)) bad.add("a spell hit left no star mark");
                    before = h.getHealth();
                    // the Choir drink light
                    var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                    md.setMana(100);
                    var c = WildFolkAI.type(com.ironspellgrimoire.entity.WildFolk.Kind.CHOIR_VEILER).create(sl());
                    c.getPersistentData().putBoolean("isg_folk_band", true);
                    c.moveTo(home.x + 3, home.y, home.z, 0, 0); c.setNoAi(true); sl().addFreshEntity(c);
                    p.invulnerableTime = 0;
                    p.hurt(c.damageSources().mobAttack(c), 1f);
                    if (md.getMana() > 100 - VeiledChoir.DRAIN + 0.01f) bad.add("a Choir blow took no mana (" + md.getMana() + ")");
                    c.discard();
                    // Flare Step: sneak + the Brand key while it burns
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    p.setShiftKeyDown(true);
                    Brand.use(p);
                    p.setShiftKeyDown(false);
                    if (p.position().distanceTo(home) < 4) bad.add("Flare Step didn't carry you (" + p.position().distanceTo(home) + ")");
                }
                if (t == 50) {
                    if (h.getHealth() >= before) bad.add("the star mark didn't burst");
                    if (!pages(windBook(p, false)).equals(pagesBefore)) bad.add("the Brand touched the spell list");
                    h.discard();
                    Brand.testReset(p); StarBrand.testReset(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    if (bad.isEmpty()) pass(name, "spell hit -> star mark -> burst at 2 s, Flare Step 8 blocks, Choir drain 5 mana, pages untouched");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { Brand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Brand IV: Halo takes one blow (up to 6) every 8 s; Star Seal softens what star marks strike. Brand V: Starborn
     *  (60 s, +45%, no health cost) with any grimoire leaves the spell list alone. */
    public static final class StarbornTest extends Test {
        public final boolean seal;
        public StarbornTest(boolean seal) { super(seal ? "Brand IV: Star Seal softens marked foes" : "Brand IV Halo, Brand V Starborn with any grimoire"); this.seal = seal; }
        @Override public Class<?>[] roots() { return new Class<?>[]{Brand.class, StarBrand.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h;
        public double dmgBefore;
        public java.util.Set<String> pagesBefore;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            Story.testClear(p.server);
            Brand.testReset(p); StarBrand.testReset(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 4); pt.brand = 4; pt.set("flareStep"); pt.set(seal ? "seal" : "share");
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);   // a mob's blow lands as dealt
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    Brand.use(p);
                    if (!Brand.burning(p)) bad.add("Brand IV didn't light");
                    if (seal) {
                        h = EntityType.HUSK.create(sl()); h.moveTo(home.x, home.y, home.z + 4, 0, 0); h.setNoAi(true); sl().addFreshEntity(h);
                        dmgBefore = h.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                        var spell = com.ironspellgrimoire.registry.AddonSpellRegistry.SPIRIT_OF_ZEPHYR.get();
                        io.redspace.ironsspellbooks.damage.DamageSources.applyDamage(h, 1f, spell.getDamageSource(p));
                    } else {
                        // Halo: the first blow loses 6, the next (inside 8 s) doesn't
                        var z = EntityType.HUSK.create(sl()); z.moveTo(home.x + 3, home.y, home.z, 0, 0); z.setNoAi(true); sl().addFreshEntity(z);
                        // (test players don't take blows reliably here, so the halo's own handler is driven directly)
                        var e1 = new net.minecraftforge.event.entity.living.LivingHurtEvent(p, p.damageSources().mobAttack(z), 8f);
                        StarBrand.onHurtHalo(e1);
                        if (Math.abs(e1.getAmount() - 2f) > 0.01f) bad.add("Halo didn't take 6 of an 8 blow (" + e1.getAmount() + " left)");
                        var e2 = new net.minecraftforge.event.entity.living.LivingHurtEvent(p, p.damageSources().mobAttack(z), 4f);
                        StarBrand.onHurtHalo(e2);
                        if (Math.abs(e2.getAmount() - 4f) > 0.01f) bad.add("Halo took a second blow inside 8 s (" + e2.getAmount() + " left)");
                        z.discard();
                        // Brand V: Starborn
                        Brand.testReset(p); StarBrand.testReset(p);
                        Story.setBrand(p, 5);
                        ItemStack b = windBook(p, false);
                        pagesBefore = pages(b);
                        p.setHealth(20);
                        Brand.use(p);
                        if (!Brand.burning(p)) bad.add("Starborn didn't light");
                        int[] st = Brand.state(p);
                        if (st[1] != Brand.LASTS_V) bad.add("Starborn should burn 60 s (" + st[1] + " ticks)");
                        if (st[0] != Brand.SLEEPS_V) bad.add("Starborn should sleep 150 s (" + st[0] + " ticks)");
                        var mod = p.getAttribute(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.SPELL_POWER.get()).getModifier(Brand.POWER);
                        if (mod == null || Math.abs(mod.getAmount() - 0.45) > 1e-6) bad.add("Starborn should give +45% spell power (" + (mod == null ? "none" : mod.getAmount()) + ")");
                    }
                }
                if (seal && t == 45) {
                    double now = h.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (Math.abs(now - dmgBefore * 0.7) > 0.01) bad.add("Star Seal didn't soften the marked foe (" + dmgBefore + " -> " + now + ")");
                }
                if (!seal && t == 40) {
                    Brand.tickForTest(p, 40);
                    if (p.getHealth() < 20f) bad.add("Starborn took health (" + p.getHealth() + ")");
                    if (!pages(windBook(p, false)).equals(pagesBefore)) bad.add("Starborn touched the spell list");
                }
                if (t == 50) {
                    if (h != null) h.discard();
                    Brand.testReset(p); StarBrand.testReset(p);
                    if (bad.isEmpty()) pass(name, seal ? "marked foe strikes 30% softer" : "Halo 8 -> 2, not again inside 8 s; Starborn 60 s / 150 s, +45%, no health, pages untouched");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { Brand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Starborn's star moves: the Brand key cycles Falling Light -> Constellation -> Supernova, skipping those still cooling. */
    public static final class StarMovesTest extends Test {
        public StarMovesTest() { super("Starborn: Falling Light, Constellation, Supernova and their cooldowns"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Brand.class, StarBrand.class, Stars.class}; }
        public final List<String> bad = new ArrayList<>();
        public final List<Mob> foes = new ArrayList<>();
        public float[] hp;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            Story.testClear(p.server);
            Brand.testReset(p); StarBrand.testReset(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 5); pt.brand = 5; pt.set("flareStep"); pt.set("share");
        }
        public Mob foe(double x, double z) {
            var m = EntityType.HUSK.create(sl()); m.moveTo(home.x + x, home.y, home.z + z, 0, 0); m.setNoAi(true);
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); m.setHealth(200);
            sl().addFreshEntity(m); foes.add(m); return m;
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    Brand.use(p);   // light Starborn
                    if (!Brand.burning(p)) { bad.add("Starborn didn't light"); }
                    foe(0, 6); foe(3, 7); foe(-3, 7);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 30f);   // looking ahead and down at the three
                    StarBrand.testMoves = 0;
                    Brand.use(p);   // 1: Falling Light
                }
                if (t == 100) {
                    hp = new float[foes.size()];
                    for (int i = 0; i < foes.size(); i++) {
                        if (foes.get(i).getHealth() >= 200) bad.add("Falling Light missed foe " + i + " (" + foes.get(i).getHealth() + ")");
                        foes.get(i).setHealth(200);
                    }
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    Brand.use(p);   // 2: Constellation
                }
                if (t == 140) {
                    for (int i = 0; i < foes.size(); i++) {
                        float lost = 200 - foes.get(i).getHealth();
                        if (Math.abs(lost - StarBrand.LINE_DMG * 2) > 0.6f) bad.add("Constellation: foe " + i + " lost " + lost + ", not 12");
                        foes.get(i).setHealth(200);
                    }
                    Brand.use(p);   // 3: Supernova
                }
                if (t == 190) {
                    for (int i = 0; i < foes.size(); i++) if (200 - foes.get(i).getHealth() < StarBrand.NOVA_DMG - 0.6f) bad.add("Supernova: foe " + i + " lost " + (200 - foes.get(i).getHealth()));
                    var slow = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(StarBrand.NOVA_SLOW);
                    if (slow == null) bad.add("Supernova didn't slow you");
                    if (StarBrand.testMoves != 3) bad.add("three presses made " + StarBrand.testMoves + " moves");
                    Brand.use(p);   // all three cooling: nothing
                    if (StarBrand.testMoves != 3) bad.add("a move fired while all three were cooling");
                    if (p.getHealth() < p.getMaxHealth() - 0.01f) bad.add("the moves hurt you (" + p.getHealth() + ")");
                }
                if (t == 200) {
                    for (Mob m : foes) m.discard();
                    Brand.testReset(p); StarBrand.testReset(p);
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    if (bad.isEmpty()) pass(name, "Falling Light crater, Constellation 12 each, Supernova 25 + slow, cooling moves skipped");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { Brand.testReset(p); StarBrand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Resonance: Starborn with a mode running takes that grimoire's form, +20% (not 45%), and one finisher a Starborn. */
    public static final class ResonanceTest extends Test {
        public ResonanceTest() { super("Starborn Resonance: mode looks, +20%, one finisher, all six finishers hit"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StarResonance.class, Brand.class, StarBrand.class, ModeHud.class}; }
        public final List<String> bad = new ArrayList<>();
        public final List<Mob> foes = new ArrayList<>();
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            Story.testClear(p.server);
            Brand.testReset(p); StarBrand.testReset(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 5); pt.brand = 5; pt.set("flareStep"); pt.set("share");
        }
        public Mob foe(double x, double z) {
            var m = EntityType.HUSK.create(sl()); m.moveTo(home.x + x, home.y, home.z + z, 0, 0); m.setNoAi(true);
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); m.setHealth(400);
            sl().addFreshEntity(m); foes.add(m); return m;
        }
        public double power() {
            var mod = p.getAttribute(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.SPELL_POWER.get()).getModifier(Brand.POWER);
            return mod == null ? -1 : mod.getAmount();
        }
        public float lost() { float l = 0; for (Mob m : foes) { l += 400 - m.getHealth(); m.setHealth(400); } return l; }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    foe(0, 4); foe(3, 5); foe(-3, 5);
                    Brand.use(p);
                    if (StarResonance.current(p) != 0) bad.add("plain Starborn should have look 0 (" + StarResonance.current(p) + ")");
                    if (Math.abs(power() - 0.45) > 1e-6) bad.add("plain Starborn should be +45% (" + power() + ")");
                    ModeHud.show(p, "thunder_god_mode", 400);
                    StarResonance.tick(p);
                    if (StarResonance.current(p) != StarResonance.LUCK) bad.add("Thunder God + Starborn isn't Storm Star (" + StarResonance.current(p) + ")");
                    if (Math.abs(power() - 0.20) > 1e-6) bad.add("Resonance should be +20% (" + power() + ")");
                    StarResonance.testFinishers = 0; StarBrand.testMoves = 0;
                    Brand.use(p);   // the finisher: Falling Bolts
                    Brand.use(p);   // spent: the next star move instead
                    if (StarResonance.testFinishers != 1) bad.add("finishers fired: " + StarResonance.testFinishers + " (want 1)");
                    if (StarBrand.testMoves != 1) bad.add("after the finisher the key should go back to the star moves (" + StarBrand.testMoves + ")");
                    ModeHud.hide(p, "thunder_god_mode");
                    ModeHud.show(p, "hellfire_incarnate", 400);
                    StarResonance.tick(p);
                    if (StarResonance.current(p) != StarResonance.LEONA) bad.add("Hellfire Incarnate isn't Lion Sun (" + StarResonance.current(p) + ")");
                    ModeHud.hide(p, "hellfire_incarnate");
                    ModeHud.show(p, "mana_zone", 400);
                    StarResonance.tick(p);
                    if (StarResonance.current(p) != StarResonance.YUNO) bad.add("the Wind Mana Zone isn't Star Gale (" + StarResonance.current(p) + ")");
                    ModeHud.hide(p, "mana_zone");
                    StarResonance.tick(p);
                    if (StarResonance.current(p) != 0) bad.add("with the mode over it should go back to plain Starborn (" + StarResonance.current(p) + ")");
                    if (Math.abs(power() - 0.45) > 1e-6) bad.add("back to +45% when the mode ends (" + power() + ")");
                }
                if (t == 120) {
                    if (lost() < 5f) bad.add("Falling Bolts / the star move hurt nothing");
                    StarBrand.testReset(p);
                }
                int[] kinds = {StarResonance.ASTA, StarResonance.YAMI, StarResonance.YUNO, StarResonance.LEONA, StarResonance.ZENON};
                for (int i = 0; i < kinds.length; i++) {
                    int at = 130 + i * 120;
                    if (t == at) { p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f); for (Mob m : foes) m.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); StarResonance.testFinisher(p, kinds[i]); }
                    if (t == at + 110) { float l = lost(); if (l < 4f) bad.add(StarResonance.FINISHERS[kinds[i]] + " hurt nothing"); }
                }
                if (t == 130 + 5 * 120) {
                    for (Mob m : foes) m.discard();
                    Brand.testReset(p); StarBrand.testReset(p);
                    if (bad.isEmpty()) pass(name, "Storm Star / Lion Sun / Star Gale looks, +20% then back to +45%, one finisher then star moves, all six finishers land");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { Brand.testReset(p); StarBrand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** Kindred Light: Starborn + Star Form = Crowned Star (12 halo stars, the form held, lances on hits); + Eclipse = Two Suns (flares). */
    public static final class KindredLightTest extends Test {
        public KindredLightTest() { super("Kindred Light: Crowned Star and Two Suns"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{StarResonance.class, StarForm.class, TwinsFx.class, SkyBlades.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob h;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            Story.testClear(p.server);
            Brand.testReset(p); StarBrand.testReset(p); StarPages.testClear(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 5); pt.brand = 5; pt.set("flareStep");
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 1) {
                    h = EntityType.HUSK.create(sl()); h.moveTo(home.x, home.y, home.z + 4, 0, 0); h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); h.setHealth(400); sl().addFreshEntity(h);
                    StarForm.crown(p, 1f);
                    if (!StarForm.in(p)) bad.add("Star Form didn't open");
                    Brand.use(p);
                    if (StarResonance.current(p) != StarResonance.CROWNED) bad.add("Star Form + Starborn isn't Crowned Star (" + StarResonance.current(p) + ")");
                    if (StarForm.testHalo(p) != StarResonance.CROWN) bad.add("the crown should hold 12 stars (" + StarForm.testHalo(p) + ")");
                    long end = sl().getGameTime() + Brand.left(p);
                    if (StarForm.testUntil(p) < end) bad.add("Star Form should last while Starborn burns");
                    StarResonance.testLances = 0;
                    var spell = com.ironspellgrimoire.registry.AddonSpellRegistry.SPIRIT_OF_ZEPHYR.get();
                    io.redspace.ironsspellbooks.damage.DamageSources.applyDamage(h, 1f, spell.getDamageSource(p));
                    if (StarResonance.testLances != 1) bad.add("a hit in Crowned Star should call one halo lance (" + StarResonance.testLances + ")");
                }
                if (t == 30) {
                    StarForm.end(p, "test");
                    TwinsFx.root(p).putLong("eclipse", sl().getGameTime() + 400);
                    StarResonance.testFlares = 0;
                    StarResonance.tick(p);
                    if (StarResonance.current(p) != StarResonance.SUNS) bad.add("Eclipse Union + Starborn isn't Two Suns (" + StarResonance.current(p) + ")");
                    if (StarResonance.testFlares != 1) bad.add("the second sun didn't drop a flare on the husk (" + StarResonance.testFlares + ")");
                }
                if (t == 40) {
                    TwinsFx.root(p).putLong("eclipse", 0);
                    h.discard();
                    Brand.testReset(p); StarBrand.testReset(p); StarPages.testClear(p);
                    if (bad.isEmpty()) pass(name, "Crowned Star: 12 stars, held, lance on hit; Two Suns: flare");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { Brand.testReset(p); StarBrand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }

    /** The Starless Maw: the white core, Starless Sky puts the Brand out, Hunger closes the edge; a Reacher grabs and drains. */
    public static final class MawFightTest extends Test {
        public MawFightTest() { super("the Starless Maw: core, Starless Sky, Hunger; Reacher grab"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{MawAI.class, com.ironspellgrimoire.entity.StarlessMaw.class, com.ironspellgrimoire.entity.Reacher.class, Brand.class}; }
        public final List<String> bad = new ArrayList<>();
        public com.ironspellgrimoire.entity.StarlessMaw b;
        public com.ironspellgrimoire.entity.Reacher r;
        public float mana0, hp0;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Story.testClear(p.server);
            Brand.testReset(p);
            Story.Party pt = Story.testParty(p);
            Story.setBrand(p, 4); pt.brand = 4;
        }
        @Override public boolean tick(int t) {
            try {
                var sl = sl();
                if (t == 1) {
                    b = com.ironspellgrimoire.registry.AddonEntities.STARLESS_MAW.get().create(sl);
                    b.moveTo(home.x, home.y + 3.5, home.z - 16, 0, 0);
                    sl.addFreshEntity(b);
                    r = MawAI.spawnReacher(sl, null, 0, home.add(1.5, 0, 0));
                    var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                    md.setMana(200); mana0 = 200; hp0 = p.getHealth(); MawAI.testGrabs = 0;
                    if (Math.abs(b.getMaxHealth() - 900) > 0.5f) bad.add("the Maw should have 900 health (" + b.getMaxHealth() + ")");
                }
                if (t == 3) {
                    b.setYRot(0);   // facing +z, towards the player
                    float front = MawAI.taken(b, p.damageSources().playerAttack(p));
                    p.teleportTo(sl, home.x, home.y, home.z - 30, 0f, 0f);
                    float back = MawAI.taken(b, p.damageSources().playerAttack(p));
                    p.teleportTo(sl, home.x, home.y, home.z, 0f, 0f);
                    if (Math.abs(front - 1.5f) > 1e-4 || Math.abs(back - 1f) > 1e-4) bad.add("the white core: front x" + front + ", behind x" + back + " (want 1.5 / 1)");
                }
                if (t == 45) {   // the Reacher has grabbed by now (first grab at 1 s, then every 1.5 s)
                    var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                    if (MawAI.testGrabs < 1) bad.add("the Reacher never grabbed");
                    md.setMana(100f);
                    r.grabCd = 0;
                    MawAI.reach(r);
                    if (md.getMana() > 100f - MawAI.GRAB_MANA + 0.01f) bad.add("a grab didn't drain 8 mana (" + md.getMana() + ")");
                    if (Brand.burning(p)) bad.add("the Brand was already burning");
                    Brand.use(p);
                    float k = MawAI.reacherTaken(r, p.damageSources().playerAttack(p));
                    if (Math.abs(k - 1.5f) > 1e-4) bad.add("Reachers should take x1.5 from a burning Brand (" + k + ")");
                    r.discard();
                    // Starless Sky
                    b.setHealth(b.getMaxHealth() * 2f / 3f + 1f);
                    b.hurt(p.damageSources().magic(), 10f);
                    if (b.phase() != 2) bad.add("no phase 2 at 2/3 (" + b.phase() + ")");
                    if (Brand.burning(p)) bad.add("Starless Sky didn't put the Brand out");
                    if (Brand.state(p)[0] < MawAI.DOUSE - 2) bad.add("the Brand should stay out 6 s (" + Brand.state(p)[0] + ")");
                }
                if (t == 100) {   // Hunger
                    b.setTransforming(0);
                    b.setHealth(b.getMaxHealth() / 3f + 1f);
                    b.hurt(p.damageSources().magic(), 10f);
                    if (b.phase() != 3) bad.add("no phase 3 at 1/3 (" + b.phase() + ")");
                    long now = sl.getGameTime();
                    if (Math.abs(MawAI.safe(b, now) - MawAI.SAFE0) > 0.01) bad.add("the safe ring should start at 22 (" + MawAI.safe(b, now) + ")");
                    if (Math.abs(MawAI.safe(b, now + MawAI.HUNGER_TICKS) - MawAI.SAFE1) > 0.01) bad.add("the safe ring should close to 11 (" + MawAI.safe(b, now + MawAI.HUNGER_TICKS) + ")");
                }
                if (t == 110) {
                    b.discard();
                    Brand.testReset(p);
                    p.setHealth(p.getMaxHealth());
                    if (bad.isEmpty()) pass(name, "900 hp, core x1.5, Reacher drains 8 mana and fears the Brand, Starless Sky douses 6 s, Hunger 22 -> 11");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { if (b != null) b.discard(); Brand.testReset(p); fail(name, "threw " + x + " at tick " + t); return true; }
        }
    }
}
