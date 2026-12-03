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

/** Game tests (queued by GameTestCases.build): RiftBoss. */
final class RiftBossCases {
    private RiftBossCases() {}


    // ================================================================== the boss ladder (BossLadder, BossRules, BossRelics, PackMobs...)
    /** The ladder's rules: tiers, the Gate, Hardened posters, the streak, the posters a board offers, tiered cores. */
    public static final class LadderTest extends Test {
        public LadderTest() { super("boss ladder: tiers, the Gate, Hardened, streak, posters, cores"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BossLadder.class, Bounties.class, Boards.class, BossRules.class, StarForge.class}; }
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); BossLadder.testReset(p); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            try {
                if (BossLadder.tier(p) != 1) bad.add("a new mage isn't tier I");
                if (BossLadder.allowed(p, 0) || !BossLadder.allowed(p, 4) || !BossLadder.allowed(p, 5)) bad.add("tier I should allow only the Revenant and the Curse Witch");
                for (int i = 0; i < 20; i++) for (int b : Bounties.allowedBosses(p)) if (BossLadder.TIER[b] != 1) bad.add("a tier " + BossLadder.TIER[b] + " boss on a new mage's posters");
                BossLadder.testKill(p, 4, 1200, 2);
                if (BossLadder.tier(p) != 2) bad.add("a tier I kill didn't open tier II");
                if (BossLadder.gateOpen(p)) bad.add("the Gate is offered before any tier II kill");
                if (BossLadder.memory(p, 4) != 2) bad.add("the Revenant didn't remember being beaten with spells");
                BossLadder.testKill(p, 0, 2400, 1);
                if (!BossLadder.gateOpen(p) || BossLadder.tier(p) != 2) bad.add("a tier II kill should offer the Gate, still tier II");
                if (BossLadder.allowed(p, 3)) bad.add("Licht allowed before the Gate");
                BossLadder.testGate(p);
                if (BossLadder.tier(p) != 3 || !BossLadder.allowed(p, 3) || BossLadder.gateOpen(p)) bad.add("passing the Gate didn't open tier III");
                BossLadder.testKill(p, 4, 900, 2); BossLadder.testKill(p, 4, 0, 2);
                if (!BossLadder.hardenedNext(p, 4) || BossLadder.hardenedNext(p, 5)) bad.add("three kills should make only that boss's posters Hardened");
                if (BossLadder.data(p).getIntArray("b")[4] != 900) bad.add("the best time wasn't kept (" + BossLadder.data(p).getIntArray("b")[4] + ")");
                float m1 = BossLadder.streakUp(p), m2 = BossLadder.streakUp(p); BossLadder.streakUp(p);
                if (m1 != 1f || Math.abs(m2 - 1.1f) > 1e-4) bad.add("streak multipliers " + m1 + ", " + m2);
                BossLadder.streakLost(p);
                if (BossLadder.streak(p) != 0) bad.add("the streak wasn't reset");
                if (BossLadder.streakMult(20) > 1.5001f) bad.add("the streak goes past +50%");
                if (BossRules.coreTier(BossRules.core(3)) != 3 || BossRules.core(1).hasTag()) bad.add("Mana Core tiers are wrong");
                if (StarForge.MUT_TIER[StarForge.MUT_ECHO] != 3 || StarForge.MUT_TIER[StarForge.MUT_SIPHON] != 1) bad.add("mutation tiers are wrong");
                for (int i = 0; i < 7; i++) if (BossRules.signature(i, false).isEmpty() || !BossRules.signature(i, true).getTag().getBoolean("Hardened")) bad.add("no signature drop for boss " + i);
            } catch (Throwable x) { bad.add("threw " + x); }
            BossLadder.testReset(p);
            if (bad.isEmpty()) pass(name, "tier I to III through the Gate, Hardened after 3 kills, best times and memory kept, streak +10% a bounty up to +50%, cores and signature drops for every boss");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** A bounty boss's fight: threat scaling, stages, enrage, weak point and stagger, then the shared kill - log, core, signature. */
    public static final class BossFightTest extends Test {
        public BossFightTest() { super("boss fight: threat, stages, enrage, weak point, shared kill"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BossRules.class, BossLadder.class, WorldGrowth.class, com.ironspellgrimoire.entity.AddonBoss.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob m;
        public int growthWas;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); BossLadder.testReset(p);
            growthWas = WorldGrowth.testMask(sl().getServer());
            WorldGrowth.testSet(sl().getServer(), 0);
            p.getInventory().clearContent();
            m = AddonEntities.REVENANT.get().create(sl());
            m.moveTo(home.x, home.y, home.z + 6, 0f, 0f);
            sl().addFreshEntity(m);
            m.setNoAi(true);
            float base = m.getMaxHealth();
            m.getPersistentData().putUUID("isg_bounty_owner", p.getUUID());
            EliteMobs.testThreat(p, 3);
            BossRules.testSetup(m, p, 4, false);
            if (Math.abs(m.getMaxHealth() - base * 1.3f) > 1f) bad.add("threat 3 should give +30% health (" + base + " -> " + m.getMaxHealth() + ")");
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {
                    m.hurt(p.damageSources().playerAttack(p), 4f);   // the fight starts
                    // the weak point on its back: hit from behind (at full health, clear of its own phase lines)
                    m.setYBodyRot(0f); m.setYRot(0f); m.yBodyRotO = 0f;
                    BossRules.testWeak(m, 180f);
                    p.teleportTo(sl(), m.getX(), m.getY(), m.getZ() - 3, 0f, 0f);
                    m.invulnerableTime = 0;
                    boolean landed = m.hurt(p.damageSources().playerAttack(p), 3f);
                    if (!BossRules.testStaggered(m)) bad.add("a hit on the weak point from behind didn't stagger it (hit landed " + landed + ", body yaw " + m.yBodyRot + ")");
                    m.setHealth(m.getMaxHealth() * 0.45f);
                    BossRules.testTick(m);
                    if (BossRules.testStage(m) != 1) bad.add("tier I: below half health it should be in stage 2 (stage index " + BossRules.testStage(m) + ")");
                    BossRules.testStart(m, BossRules.ENRAGE_TICKS + 20);
                    BossRules.testTick(m);
                    if (!BossRules.testEnraged(m)) bad.add("not enraged after 3 minutes");
                }
                if (t == 4) {
                    m.kill();
                }
                if (t == 8) {
                    if (BossLadder.kills(p, 4) != 1) bad.add("the kill isn't in the log");
                    boolean sig = false, core = false;
                    for (ItemStack s : p.getInventory().items) { if (s.is(com.ironspellgrimoire.registry.AddonItemRegistry.GRAVE_KNOT.get())) sig = true; if (s.is(com.ironspellgrimoire.registry.AddonItemRegistry.MANA_CORE.get())) core = true; }
                    if (!sig) bad.add("the poster's owner didn't get the Grave Knot");
                    if (!core) bad.add("no Mana Core for the mage in the fight");
                    if (!WorldGrowth.fallen(sl().getServer(), 4)) bad.add("the world didn't grow when the Revenant fell");
                    end();
                    if (bad.isEmpty()) pass(name, "+30% health at threat 3, stage 2 at half, enraged at 3 min, staggered from behind, the kill logged with a core and the signature drop, the world grew");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
        public void end() {
            if (m != null && m.isAlive()) m.discard();
            EliteMobs.testForgetThreat(p);
            WorldGrowth.testSet(sl().getServer(), growthWas);
            BossLadder.testReset(p);
            p.getInventory().clearContent();
        }
    }

    /** A bounty's lair: it opens at the sighting, the boss rises inside, and bringing it down completes the bounty. */
    public static final class LairTest extends Test {
        public LairTest() { super("lairs: the bounty boss in its own rift"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, RiftBuilder.class, Bounties.class, BossRules.class}; }
        public final List<String> bad = new ArrayList<>();
        public int lair;
        public Mob boss;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); BossLadder.testReset(p);
            p.getPersistentData().remove("isg_bounty");
            p.getPersistentData().remove("isg_bounty_next");
            Bounties.give(p, p.position(), 5);   // a Curse Witch poster
            CompoundTag b = p.getPersistentData().getCompound("isg_bounty");
            lair = Rifts.openLair(p, home.add(4, 0, 0), b);
            b.putInt("Lair", lair); b.putInt("State", Bounties.STATE_FOUND);
            if (!Rifts.lairOpen(sl().getServer(), lair)) bad.add("the lair didn't open");
            for (Rifts.Rift r : Rifts.data(sl().getServer()).rifts) if (r.id == lair) Rifts.enter(p, r);
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 5) {   // walk into the lair room
                    Rifts.Rift r = Rifts.riftOf(p);
                    if (r == null || !r.lair) { bad.add("not inside the lair after stepping in"); return finish(); }
                    Vec3 c = r.centre(r.rooms.get(1));
                    p.teleportTo(p.serverLevel(), c.x, Rifts.Y, c.z - 4, 0f, 0f);
                }
                if (t > 5 && t < 200 && boss == null && t % 10 == 0) {
                    for (Mob x : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20), x -> x.isAlive() && x.getPersistentData().contains("isg_bounty_owner"))) boss = x;
                    if (boss != null) {
                        if (!BossRules.tracked(boss)) bad.add("the lair's boss isn't under the ladder's rules");
                        boss.hurt(p.damageSources().playerAttack(p), 2f);
                        boss.kill();
                    }
                }
                if (boss != null && t % 10 == 0 && !boss.isAlive()) {
                    if (Bounties.hunting(p)) { if (t > 190) bad.add("the bounty wasn't completed when its boss fell in the lair"); else return false; }
                    return finish();
                }
                if (t >= 200) { if (boss == null) bad.add("no boss rose in the lair"); return finish(); }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            Rifts.closeLair(sl().getServer(), lair);
            p.getPersistentData().remove("isg_bounty"); p.getPersistentData().remove("isg_bounty_next");
            BossLadder.testReset(p);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "the lair opened at the sighting, the Curse Witch rose inside under the ladder's rules, and its fall completed the bounty");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** A sealed room that everyone has left starts over: foes gone, doors open, not cleared. */
    public static final class RoomResetTest extends Test {
        public RoomResetTest() { super("rift: an emptied room resets"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, RiftBuilder.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r; public Rifts.Room room; public int idx = -1;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            r = Rifts.open(p, home.add(40, 0, 0), 1);
            Rifts.enter(p, r);
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 3) {
                    if (Rifts.riftOf(p) != r) { bad.add("not inside the rift"); return finish(); }
                    for (int i = 1; i < r.rooms.size() && idx < 0; i++) if (r.rooms.get(i).type == Rifts.COMBAT || r.rooms.get(i).type == Rifts.TRAP) idx = i;
                    if (idx < 0) return finish();   // (no combat or trap room in this layout)
                    room = r.rooms.get(idx);
                    Vec3 c = r.centre(room);
                    p.teleportTo(p.serverLevel(), c.x, Rifts.Y, c.z, 0f, 0f);
                }
                if (t == 20 && !room.active) { bad.add("the room didn't seal when stepped into"); return finish(); }
                if (t == 22) { Vec3 s0 = r.centre(r.rooms.get(0)); p.teleportTo(p.serverLevel(), s0.x, Rifts.Y, s0.z, 0f, 0f); }   // everyone gone (as if they fell)
                if (t == 90) {
                    if (room.active) bad.add("the room stayed sealed with nobody in it");
                    if (room.cleared) bad.add("the room counted as cleared (a free pass)");
                    if (Rifts.alive(p.serverLevel(), r, idx) > 0) bad.add("its foes stayed");
                    return finish();
                }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(sl().getServer(), r);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "nobody left inside: its foes went, its doors opened, and it waits to start again");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** Falling in a rift bars you from rifts for 30 seconds (no spam joining). */
    public static final class RiftLockTest extends Test {
        public RiftLockTest() { super("rift: 30s lock after falling"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.getPersistentData().remove(Rifts.LOCK);
            r = Rifts.open(p, home.add(40, 0, 0), 1);
            Rifts.enter(p, r);
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 3) {
                    if (Rifts.riftOf(p) != r) { bad.add("not inside the rift"); return finish(); }
                    Rifts.onDeath(new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().fellOutOfWorld()));   // falls
                }
                if (t == 6) {
                    if (p.level().dimension().equals(Rifts.RIFT)) { bad.add("falling didn't throw them out"); return finish(); }
                    Rifts.enter(p, r);
                    if (p.level().dimension().equals(Rifts.RIFT)) bad.add("went straight back in");
                    p.getPersistentData().putLong(Rifts.LOCK, p.server.overworld().getGameTime() - 1);   // 30 seconds on
                    Rifts.enter(p, r);
                    if (!p.level().dimension().equals(Rifts.RIFT)) bad.add("still barred after the lock ran out");
                    return finish();
                }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            p.getPersistentData().remove(Rifts.LOCK);
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(sl().getServer(), r);
            p.setHealth(p.getMaxHealth());
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "thrown out, barred, then let back in once 30 seconds passed");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The grand rooms (1.135.0): built a few at a time, all done soon after entering; balcony, stairs and bridges in place. */
    public static final class RiftGrandTest extends Test {
        public RiftGrandTest() { super("rift: grand rooms build over ticks"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, RiftBuilder.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.getPersistentData().remove(Rifts.LOCK);
            r = Rifts.open(p, home.add(40, 0, 0), 3);
            Rifts.enter(p, r);
        }
        @Override public boolean tick(int t) {
            try {
                ServerLevel rl = p.server.getLevel(Rifts.RIFT);
                if (t == 1) {
                    if (r.rooms.get(0).stage < RiftBuilder.STEPS) bad.add("the entrance wasn't finished on entering");
                    if (r.rooms.size() > 1 && r.rooms.get(r.rooms.size() - 1).stage >= RiftBuilder.STEPS) bad.add("the whole rift went up in one tick (no spreading)");
                }
                if (t == 2 && r.rooms.size() > 1) {   // walk straight into a far room: it's finished first
                    Rifts.Room far = r.rooms.get(r.rooms.size() - 1);
                    Vec3 c = r.centre(far);
                    p.teleportTo(rl, c.x + 2, Rifts.Y, c.z + 2, 0f, 0f);
                }
                if (t == 4 && r.rooms.size() > 1 && r.rooms.get(r.rooms.size() - 1).stage < RiftBuilder.STEPS) bad.add("the room someone stood in wasn't finished first");
                if (t == 400) {
                    if (!r.built) bad.add("still not built after 20 seconds");
                    Vec3 c = r.centre(r.rooms.get(0));
                    int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
                    if (rl.getBlockState(new BlockPos(cx, Rifts.Y - 1, cz)).isAir()) bad.add("no floor");
                    if (rl.getBlockState(new BlockPos(cx - 10, Rifts.Y + RiftBuilder.BAL, cz - (Rifts.HALF - 2))).isAir()) bad.add("no balcony along the north wall");
                    if (!(rl.getBlockState(new BlockPos(cx + 5, Rifts.Y, cz - (Rifts.HALF - 1))).getBlock() instanceof net.minecraft.world.level.block.StairBlock)) bad.add("no stairs up");
                    for (int d : r.rooms.get(0).doors) {
                        int ax = d == 0 ? 1 : d == 1 ? -1 : 0, az = d == 2 ? 1 : d == 3 ? -1 : 0;
                        int k = Rifts.HALF + 3;
                        if (rl.getBlockState(new BlockPos(cx + ax * k, Rifts.Y - 1, cz + az * k)).isAir()) bad.add("a bridge has no deck");
                        if (!rl.getBlockState(new BlockPos(cx + ax * k, Rifts.Y + 1, cz + az * k)).isAir()) bad.add("a bridge is blocked");
                    }
                    return finish();
                }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(sl().getServer(), r);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "entrance at once, the rest over ticks, a stood-in room first; floor, balcony, stairs, bridges all there");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** Rift fixes: nothing floats on the bridges, hanging lanterns hold, loose lanterns don't drop, fallen foes come back, the last foes are marked. */
    public static final class RiftFixesTest extends Test {
        public RiftFixesTest() { super("rift: supported bridges, held lanterns, no lantern drops, fallen foes rescued, last-foes marker"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, RiftBuilder.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            p.getPersistentData().remove(Rifts.LOCK);
            r = Rifts.open(p, home.add(40, 0, 0), 3);
            Rifts.enter(p, r);
        }
        @Override public boolean tick(int t) {
            try {
                ServerLevel rl = p.server.getLevel(Rifts.RIFT);
                if (t < 400 && !r.built) return false;
                Vec3 c = r.centre(r.rooms.get(0));
                int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
                // nothing hangs in the air over the bridges
                int floating = 0;
                for (int d : r.rooms.get(0).doors) {
                    int ax = d == 0 ? 1 : d == 1 ? -1 : 0, az = d == 2 ? 1 : d == 3 ? -1 : 0, sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
                    for (int k = Rifts.HALF + 1; k < Rifts.CELL - Rifts.HALF; k++) for (int w = -3; w <= 3; w++) for (int dy = -8; dy <= 8; dy++) {
                        BlockPos bp = new BlockPos(cx + ax * k + sx * w, Rifts.Y + dy, cz + az * k + sz * w);
                        if (rl.getBlockState(bp).isAir()) continue;
                        boolean held = false;
                        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) if (!rl.getBlockState(bp.relative(dir)).isAir()) { held = true; break; }
                        if (!held) floating++;
                    }
                }
                if (floating > 0) bad.add(floating + " blocks float on the bridges");
                // every hanging lantern hangs from something
                int lanterns = 0, loose = 0;
                for (int dx = -Rifts.HALF; dx <= Rifts.HALF; dx++) for (int dz = -Rifts.HALF; dz <= Rifts.HALF; dz++) for (int dy = 0; dy < Rifts.H; dy++) {
                    BlockPos bp = new BlockPos(cx + dx, Rifts.Y + dy, cz + dz);
                    var st = rl.getBlockState(bp);
                    if (!(st.getBlock() instanceof net.minecraft.world.level.block.LanternBlock) || !st.getValue(net.minecraft.world.level.block.LanternBlock.HANGING)) continue;
                    lanterns++;
                    if (!st.canSurvive(rl, bp)) loose++;
                }
                if (lanterns == 0) bad.add("no hanging lanterns found in the entrance");
                if (loose > 0) bad.add(loose + " hanging lanterns have nothing to hang from");
                // a lantern let go never lies about as an item
                var item = new net.minecraft.world.entity.item.ItemEntity(rl, c.x, Rifts.Y + 1, c.z, new ItemStack(net.minecraft.world.item.Items.SOUL_LANTERN));
                if (rl.addFreshEntity(item) && item.isAlive() && !item.isRemoved()) { bad.add("a loose soul lantern dropped as an item"); item.discard(); }
                // a foe that falls is put back in its room
                var h = EntityType.HUSK.create(rl);
                h.moveTo(c.x, Rifts.Y - 30, c.z, 0, 0); h.setNoAi(true); rl.addFreshEntity(h);
                r.mobs.computeIfAbsent(0, k -> new ArrayList<>()).add(h.getUUID());
                Rifts.rescueFallen(rl, r);
                if (h.getY() < Rifts.Y - 2) bad.add("a fallen foe wasn't put back (y " + (h.getY() - Rifts.Y) + ")");
                // two or fewer left: they're marked
                int before = Rifts.testMarks;
                Rifts.Room room = r.rooms.get(0);
                boolean was = room.active;
                room.active = true;
                p.teleportTo(rl, c.x + 2, Rifts.Y, c.z + 2, 0f, 0f);
                Rifts.markLast(rl, r, room, List.of(p));
                room.active = was;
                if (Rifts.testMarks <= before) bad.add("the last foe wasn't marked");
                r.mobs.get(0).remove(h.getUUID());
                h.discard();
                int exits = Rifts.testExits;
                Rifts.exitThrough(rl, p);
                if (Rifts.testExits != exits + 1 || p.level().dimension().equals(Rifts.RIFT)) bad.add("the way out didn't take you out");
                return finish();
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(sl().getServer(), r);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "bridges held, lanterns on chains, no lantern items, a fallen husk put back, the last foe marked");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The Exam's own bosses: their health, the Proctor's pillars and the Archivist's tomes guarding them, the Seventh Seal's laws; the way out. */
    public static final class ExamBossTest extends Test {
        public ExamBossTest() { super("exam bosses: health, guarded by marks, seven seals' laws; the rift's way out"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{ExamBossAI.class, com.ironspellgrimoire.entity.ExamBoss.class, com.ironspellgrimoire.entity.ExamMark.class, Rifts.class}; }
        public final List<String> bad = new ArrayList<>();
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); }
        @Override public boolean tick(int t) {
            List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
            try {
                for (int k = 0; k < 3; k++) {
                    var b = com.ironspellgrimoire.registry.AddonEntities.EXAM_BOSS.get().create(sl());
                    b.moveTo(home.x + (k - 1) * 6, home.y, home.z + 8, 180, 0);
                    b.setup(k, 1, 1);
                    b.home = new Vec3(home.x + (k - 1) * 6, home.y, home.z + 8);
                    b.setNoAi(true);
                    sl().addFreshEntity(b);
                    made.add(b);
                    if (Math.abs(b.getMaxHealth() - com.ironspellgrimoire.entity.ExamBoss.HEALTH[k]) > 0.5f) bad.add(com.ironspellgrimoire.entity.ExamBoss.NAMES[k] + " has " + b.getMaxHealth() + " health");
                    if (k < 2) {
                        b.setHealth(b.getMaxHealth() * 0.5f + 1);
                        b.hurt(p.damageSources().magic(), 5f);   // (magic: no armour between the blow and the line)
                        if (b.phase() != 2) bad.add(com.ironspellgrimoire.entity.ExamBoss.NAMES[k] + " didn't reach its half-health trial");
                        var marks = ExamBossAI.testMarks(b);
                        if (marks.size() != (k == 0 ? 4 : 3)) bad.add(com.ironspellgrimoire.entity.ExamBoss.NAMES[k] + " raised " + marks.size() + " marks");
                        float h0 = b.getHealth();
                        b.invulnerableTime = 0;
                        b.hurt(p.damageSources().playerAttack(p), 5f);
                        if (b.getHealth() < h0) bad.add(com.ironspellgrimoire.entity.ExamBoss.NAMES[k] + " was hurt while its marks stood");
                        for (var u : new ArrayList<>(marks)) { var m = sl().getEntity(u); if (m != null) { made.add(m); m.discard(); } }
                        ExamBossAI.marksTick(b, sl(), ExamBossAI.st(b));
                        if (b.guarded) bad.add(com.ironspellgrimoire.entity.ExamBoss.NAMES[k] + " stayed guarded after its marks broke");
                    } else {
                        for (int s = 1; s <= 6; s++) {
                            b.setHealth(b.getMaxHealth() * (7 - s) / 7f + 1);
                            b.invulnerableTime = 0;
                            b.hurt(p.damageSources().magic(), 4f);
                        }
                        if (ExamBossAI.testLaws(b) != 6 || b.extra() != 1) bad.add("the Seventh Seal broke " + ExamBossAI.testLaws(b) + " laws (seals left " + b.extra() + ")");
                    }
                }
            } catch (Throwable x) { bad.add("threw " + x); }
            for (var e : made) e.discard();
            if (bad.isEmpty()) pass(name, "320/380/460, pillars (4) and tomes (3) guard them, six laws as the seals break");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The Gate: two gatekeepers in turn; passing it opens tier III. */
    public static final class GateTest extends Test {
        public GateTest() { super("the Gate: two gatekeepers, then tier III"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, BossLadder.class}; }
        public final List<String> bad = new ArrayList<>();
        public int kills;
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); BossLadder.testReset(p); BossLadder.testKill(p, 4, 0, 0); BossLadder.testKill(p, 0, 0, 0); Rifts.startGate(p); }
        @Override public boolean tick(int t) {
            try {
                Rifts.Rift r = Rifts.riftOf(p);
                if (t == 3) {
                    if (r == null || !r.gate) { bad.add("not inside the Gate"); return finish(); }
                    Vec3 c = r.centre(r.rooms.get(1));
                    p.teleportTo(p.serverLevel(), c.x, Rifts.Y, c.z - 4, 0f, 0f);
                }
                if (t > 5 && t % 10 == 0 && r != null) {
                    for (Mob x : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20), x -> x.isAlive() && Rifts.isShade(x))) { x.kill(); kills++; }
                    if (BossLadder.gatePassed(p)) return finish();
                }
                if (t >= 300) { bad.add("the Gate wasn't passed (" + kills + " gatekeepers down)"); return finish(); }
                return false;
            } catch (Throwable x) { bad.add("threw " + x + " at tick " + t); return finish(); }
        }
        public boolean finish() {
            if (BossLadder.tier(p) != 3 && bad.isEmpty()) bad.add("tier III didn't open");
            if (kills < 2 && bad.isEmpty()) bad.add("only " + kills + " gatekeepers came");
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            BossLadder.testReset(p);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            if (bad.isEmpty()) pass(name, "two gatekeepers, one after the other, then tier III open");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The Ironbound Twins: one health, the chain taut (more taken, the third blow staggers) or close (less taken), Oswin gone with Haldric. */
    public static final class IronTwinsTest extends Test {
        public IronTwinsTest() { super("the Ironbound Twins: shared health, the chain"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{com.ironspellgrimoire.entity.IronboundTwin.class, IronboundAI.class, Bounties.class}; }
        public final List<String> bad = new ArrayList<>();
        public com.ironspellgrimoire.entity.IronboundTwin h, o;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            h = AddonEntities.TWIN_HALDRIC.get().create(sl()); o = AddonEntities.TWIN_OSWIN.get().create(sl());
            h.moveTo(home.x - 6, home.y, home.z + 8, 0, 0); o.moveTo(home.x + 6, home.y, home.z + 8, 0, 0);
            h.partner = o.getUUID(); o.partner = h.getUUID();
            h.setNoAi(true); o.setNoAi(true);
            sl().addFreshEntity(h); sl().addFreshEntity(o);
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {
                    if (!h.isMain() || o.isMain()) bad.add("Haldric should carry the health");
                    float hp = h.getHealth();
                    o.hurt(p.damageSources().magic(), 10f);   // a blow on Oswin, taut (12 apart)
                    float lost = hp - h.getHealth();
                    if (Math.abs(lost - 15f) > 0.5f) bad.add("a 10 blow on Oswin with the chain taut took " + lost + " from Haldric (should be 15)");
                    h.invulnerableTime = 0; h.hurt(p.damageSources().magic(), 10f);
                    h.invulnerableTime = 0; h.hurt(p.damageSources().magic(), 10f);
                    if (sl().getGameTime() >= h.staggerUntil) bad.add("the third blow with the chain taut didn't stagger them");
                    o.teleportTo(h.getX() + 2, h.getY(), h.getZ());
                    float hp2 = h.getHealth();
                    h.invulnerableTime = 0; h.hurt(p.damageSources().magic(), 10f);
                    if (Math.abs((hp2 - h.getHealth()) - 8f) > 0.5f) bad.add("close together a 10 blow took " + (hp2 - h.getHealth()) + " (should be 8)");
                    BossLadder.testReset(p); BossLadder.testKill(p, 4, 0, 0);
                    if (!Bounties.allowedBosses(p).contains(7)) bad.add("the Twins aren't on a tier II mage's posters");
                    BossLadder.testReset(p);
                    h.kill();
                }
                if (t == 6) {
                    if (o.isAlive() && !o.isRemoved()) bad.add("Oswin stayed when Haldric fell");
                    clearArea();
                    if (bad.isEmpty()) pass(name, "one health (a blow on Oswin lands on Haldric), taut x1.5 and the third blow staggers, close x0.8, on tier II posters, Oswin goes with Haldric");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearArea(); return true; }
        }
    }

    /** The Vector, Quiet Fuse and Foreseen grimoires: their trees (points, requirements, keystone pairs, unlearning), their
     *  G wheels (locked until learned, then on cooldown), and each passive at work - Vector turning an arrow back and a
     *  blow's force, the Quiet Fuse arming with a blow and blowing on Detonate and on its timer, the Foreseen holding a
     *  blow so that stepping away dodges it and staying lets it land. */
    public static final class TrioTest extends Test {
        public final int kind;
        public TrioTest(int kind) { super("trio: " + new String[]{"vector", "quiet fuse", "foreseen", "bound demon", "ill omen", "black grimoire", "dark grimoire", "wind grimoire", "meridian grimoire", "overdrive grimoire", "weather grimoire", "treasure grimoire", "slash grimoire"}[kind] + " tree, wheel and passive"); this.kind = kind; }
        @Override public Class<?>[] roots() { return new Class<?>[]{BookTree.class, VectorFx.class, FuseFx.class, ForeseenFx.class, BoundFx.class, OmenFx.class, EdgeTrees.class, SkyTrees.class, AstaFx.class, DashQueue.class, MeridianFx.class, DriveTrees.class, OverdriveFx.class, WeatherFx.class, BladeTrees.class, TreasureFx.class, SlashFx.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public ItemStack prev = ItemStack.EMPTY, bk;
        public BlockState[] before;
        public net.minecraft.world.entity.Mob husk;
        public net.minecraft.world.entity.projectile.Arrow arrow;
        public float hp0, huskHp;
        public net.minecraft.world.entity.Mob villager;
        public int hits0;

        public net.minecraft.world.entity.Mob put(double dx, double dz) {
            var m = net.minecraft.world.entity.EntityType.HUSK.create(sl());
            if (m == null) return null;
            m.moveTo(home.x + dx, home.y, home.z + dz, 180f, 0f);
            m.setNoAi(true); m.setPersistenceRequired();
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(120); m.setHealth(120);   // under 150: not a boss
            sl().addFreshEntity(m);
            return m;
        }
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            bk = new ItemStack(kind == BookTree.VECTOR ? com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get()
                    : kind == BookTree.FUSE ? com.ironspellgrimoire.registry.AddonItemRegistry.FUSE_GRIMOIRE.get()
                    : kind == BookTree.BOUND ? com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get()
                    : kind == BookTree.OMEN ? com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get()
                    : kind == BookTree.BLACK ? com.ironspellgrimoire.registry.AddonItemRegistry.BLACK_GRIMOIRE.get()
                    : kind == BookTree.DARK ? com.ironspellgrimoire.registry.AddonItemRegistry.DARK_GRIMOIRE.get()
                    : kind == BookTree.WIND ? com.ironspellgrimoire.registry.AddonItemRegistry.WIND_GRIMOIRE.get()
                    : kind == BookTree.MERIDIAN ? com.ironspellgrimoire.registry.AddonItemRegistry.MERIDIAN_GRIMOIRE.get()
                    : kind == BookTree.OVERDRIVE ? com.ironspellgrimoire.registry.AddonItemRegistry.OVERDRIVE_GRIMOIRE.get()
                    : kind == BookTree.WEATHER ? com.ironspellgrimoire.registry.AddonItemRegistry.WEATHER_GRIMOIRE.get()
                    : kind == BookTree.TREASURE ? com.ironspellgrimoire.registry.AddonItemRegistry.TREASURE_GRIMOIRE.get()
                    : kind == BookTree.SLASH ? com.ironspellgrimoire.registry.AddonItemRegistry.SLASH_GRIMOIRE.get() : com.ironspellgrimoire.registry.AddonItemRegistry.FORESEEN_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
            bk = BookTree.book(p);
            BookTree.testClearCd(p);
            VectorFx.testReset(p); FuseFx.testReset(p); ForeseenFx.testReset(p); BoundFx.testReset(p); OmenFx.testReset(p); EdgeTrees.testReset(p); SkyTrees.testReset(p); DriveTrees.testReset(p); BladeTrees.testReset(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            husk = put(0, 1.6);
            before = snapshot();
        }
        public void end() {
            if (husk != null) husk.discard();
            if (villager != null) villager.discard();
            if (arrow != null) arrow.discard();
            for (var d : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.ForeseenDouble.class, new AABB(home, home).inflate(40))) d.discard();
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            VectorFx.testReset(p); FuseFx.testReset(p); ForeseenFx.testReset(p); BoundFx.testReset(p); OmenFx.testReset(p); EdgeTrees.testReset(p); SkyTrees.testReset(p); DriveTrees.testReset(p); BladeTrees.testReset(p);
            BookTree.testClearCd(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setHealth(p.getMaxHealth());
        }
        public int rk(String id) { return BookTree.rank(BookTree.book(p), id); }

        /** The tree, the same way for all three: points, requirements, ranks, keystone pairs, unlearning. */
        public void tree() {
            ItemStack b = BookTree.book(p);
            if (BookTree.kind(b) != kind) { bad.add("the book worn isn't the " + BookTree.TREE[kind] + "'s"); return; }
            BookTree.testXp(b, 0);
            int pts0 = BookTree.points(b);
            if (pts0 < 2) bad.add("a fresh book at mastery " + GrimoireMastery.level(b) + " has only " + pts0 + " points");
            BookTree.testXp(b, 100000);
            if (BookTree.level(b) != BookTree.MAX_LEVEL) bad.add("100000 growth is level " + BookTree.level(b) + ", not " + BookTree.MAX_LEVEL);
            if (BookTree.points(b) != pts0 + BookTree.MAX_LEVEL * (kind == BookTree.BOUND || kind == BookTree.OMEN ? 2 : 1)) bad.add("points didn't grow by the level");
            java.util.List<BookTree.Node> nodes = BookTree.TREES.get(kind);
            BookTree.Node stat = nodes.stream().filter(n -> n.kind() == BookTree.STAT && n.ranks() >= 2).findFirst()
                    .orElse(nodes.stream().filter(n -> n.kind() != BookTree.ROOT && n.req().length > 0 && n.req()[0].equals("root")).findFirst().orElse(null));   // the Bond Tree has no multi-rank stats
            BookTree.Node deep = nodes.stream().filter(n -> n.kind() != BookTree.ROOT && n.kind() != BookTree.STAT && n.req().length > 0 && !n.req()[0].equals("root") && n.kind() != BookTree.KEY).findFirst().orElse(null);
            if (stat == null || deep == null) { bad.add("the tree has no multi-rank stat or no deep node"); return; }
            if (BookTree.blocked(b, deep) == null) bad.add(deep.name() + " could be learned without " + deep.req()[0]);
            for (int i = 0; i < stat.ranks(); i++) BookTree.learn(p, stat.id());
            if (rk(stat.id()) != stat.ranks()) bad.add(stat.name() + " is rank " + rk(stat.id()) + " after " + stat.ranks() + " learns");
            BookTree.learn(p, stat.id());
            if (rk(stat.id()) != stat.ranks()) bad.add(stat.name() + " went past its last rank");
            // a keystone pair: learn everything a keystone needs, take it, the other side must shut
            BookTree.Node key = nodes.stream().filter(n -> n.kind() == BookTree.KEY).findFirst().orElse(null);
            if (key == null) { bad.add("no keystones"); return; }
            BookTree.testSet(b, key.req()[0], 1);
            BookTree.learn(p, key.id());
            if (rk(key.id()) != 1) bad.add("couldn't take " + key.name() + ": " + BookTree.blocked(b, key));
            BookTree.Node other = BookTree.node(kind, key.excl());
            BookTree.learn(p, other.id());
            if (rk(other.id()) != 0) bad.add(key.name() + " and " + other.name() + " were both taken");
            if (BookTree.spent(b) > BookTree.points(b) + 200) bad.add("spent is wild: " + BookTree.spent(b));
            // unlearning: free once, then a wait
            BookTree.respec(p);
            if (rk(stat.id()) != 0 || rk(key.id()) != 0) bad.add("Unlearn All left nodes learned");
            BookTree.testSet(b, stat.id(), 1);
            BookTree.respec(p);
            if (rk(stat.id()) != 1) bad.add("Unlearn All worked twice in a row");
            BookTree.testClearCd(p);
            BookTree.respec(p);
            // the wheel: slot 1 locked until its node, then on cooldown
            String w1 = BookTree.WHEEL_IDS[kind][1];
            if (BookTree.wheelOpen(p, 1)) bad.add("wheel slot 1 open without " + w1);
            BookTree.testSet(b, w1, 1);
            if (!BookTree.wheelOpen(p, 1)) bad.add("wheel slot 1 shut with " + w1);
        }

        @Override public boolean tick(int t) {
            try {
                if (t == 2) {
                    if (husk == null) { fail(name, "couldn't place the husk"); end(); return true; }
                    tree();
                    hp0 = p.getHealth(); huskHp = husk.getHealth();
                    if (kind == BookTree.VECTOR) {
                        BookTree.testSet(bk, "k1", 1);   // Total Reflection: every arrow comes back
                        arrow = new net.minecraft.world.entity.projectile.Arrow(sl(), husk);
                        arrow.setPos(home.x, home.y + 1.2, home.z - 6);
                        arrow.shoot(0, 0.05, 1, 2.0f, 0f);
                        sl().addFreshEntity(arrow);
                    } else if (kind == BookTree.FUSE) {
                        husk.hurt(p.damageSources().playerAttack(p), 1f);   // a blow arms it
                        if (FuseFx.testArmed(p) != 1) bad.add("a blow armed " + FuseFx.testArmed(p) + ", not 1");
                        huskHp = husk.getHealth();
                        FuseFx.detonate(p, 0);
                    } else if (kind == BookTree.BOUND) {
                        // the demon fills, and takes over: no casting, the blade held, and it swings at the husk for you
                        BoundFx.testFeed(p, 100f);
                        if (!BoundFx.takenOver(p)) bad.add("100% Possession didn't take you over");
                        var ev = new io.redspace.ironsspellbooks.api.events.SpellPreCastEvent(p, "iron_spell_grimoire:cursed_edge", 1, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD.get(), io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK);
                        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
                        if (!ev.isCanceled()) bad.add("you could still cast while taken over");
                        if (!p.getMainHandItem().is(com.ironspellgrimoire.registry.AddonItemRegistry.DEMON_KATANA.get())) bad.add("the katana isn't in your hand in a takeover");
                    } else if (kind == BookTree.WIND || kind == BookTree.MERIDIAN) {
                        // a page's blow grows the tree; the damage node adds to it; the always-there wheel move works
                        float xp0 = BookTree.xp(bk);
                        String page = kind == BookTree.WIND ? "spirit_of_zephyr" : "hearth_star";
                        husk.invulnerableTime = 0;
                        float h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (BookTree.xp(BookTree.book(p)) <= xp0) bad.add("a page's blow didn't grow the tree");
                        float plain = h0 - husk.getHealth();
                        BookTree.testSet(bk, kind == BookTree.WIND ? "g1" : "d1", 3);
                        husk.invulnerableTime = 0;
                        h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (h0 - husk.getHealth() <= plain + 0.01f) bad.add("three ranks of the damage node added nothing (" + plain + " -> " + (h0 - husk.getHealth()) + ")");
                        BookTree.testSet(bk, kind == BookTree.WIND ? "g1" : "d1", 0);
                        BookTree.testClearCd(p);
                        if (kind == BookTree.WIND) {
                            double y0 = p.getDeltaMovement().length();
                            BookTree.useWheel(p, 0);   // Gust Step
                            if (p.getDeltaMovement().length() <= y0 + 0.5) bad.add("Gust Step didn't carry you");
                        } else {
                            int before = MeridianFx.pages(p);
                            BookTree.useWheel(p, 0);   // Turn the Page
                            if (MeridianFx.eclipsed(p) < 0 || MeridianFx.eclipsed(p) == before) bad.add("Turn the Page didn't turn the pages (" + before + " -> " + MeridianFx.eclipsed(p) + ")");
                        }
                    } else if (kind == BookTree.OVERDRIVE || kind == BookTree.WEATHER) {
                        // a page's blow grows the tree; the damage node adds to it; the always-there wheel move works
                        boolean od = kind == BookTree.OVERDRIVE;
                        float xp0 = BookTree.xp(bk);
                        String page = od ? "pulse_cut" : "sunbeam", node = od ? "d1" : "k1";
                        husk.invulnerableTime = 0;
                        float h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (BookTree.xp(BookTree.book(p)) <= xp0) bad.add("a page's blow didn't grow the tree");
                        float plain = h0 - husk.getHealth();
                        BookTree.testSet(bk, node, 3);
                        husk.invulnerableTime = 0;
                        h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (h0 - husk.getHealth() <= plain + 0.01f) bad.add("three ranks of the damage node added nothing (" + plain + " -> " + (h0 - husk.getHealth()) + ")");
                        BookTree.testSet(bk, node, 0);
                        BookTree.testClearCd(p);
                        if (od) {
                            BookTree.useWheel(p, 0);   // Quickdraw
                            if (!OverdriveFx.holding(p)) bad.add("Quickdraw didn't put the Heartline in your hand");
                            BookTree.testSet(bk, "w2", 1);
                            OverdriveFx.setBpm(p, 160);
                            BookTree.useWheel(p, 2);   // Breathe
                            if (OverdriveFx.bpm(p) > 131) bad.add("Breathe didn't slow the heart (" + OverdriveFx.bpm(p) + ")");
                        } else {
                            int f0 = WeatherFx.forecast(p);
                            BookTree.useWheel(p, 0);   // Change Forecast
                            if (WeatherFx.forecast(p) != (f0 + 1) % 6) bad.add("Change Forecast didn't turn the sky (" + f0 + " -> " + WeatherFx.forecast(p) + ")");
                        }
                        float hh = husk.getHealth();
                        BookTree.testSet(bk, "w1", 1);
                        BookTree.useWheel(p, 1);   // Sheathe / Tailwind Hop: a move, never a blow
                        if (husk.getHealth() < hh) bad.add("the wheel's move harmed the husk");
                    } else if (kind == BookTree.TREASURE || kind == BookTree.SLASH) {
                        // a page's blow grows the tree; the damage node adds to it; the always-there wheel move works and harms nothing
                        boolean tre = kind == BookTree.TREASURE;
                        float xp0 = BookTree.xp(bk);
                        String page = tre ? "gilded_spear" : "phantom_slash", node = tre ? "a1" : "e1";
                        husk.invulnerableTime = 0;
                        float h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (BookTree.xp(BookTree.book(p)) <= xp0) bad.add("a page's blow didn't grow the tree");
                        float plain = h0 - husk.getHealth();
                        BookTree.testSet(bk, node, 3);
                        husk.invulnerableTime = 0;
                        h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, page);
                        if (h0 - husk.getHealth() <= plain + 0.01f) bad.add("three ranks of the damage node added nothing (" + plain + " -> " + (h0 - husk.getHealth()) + ")");
                        BookTree.testSet(bk, node, 0);
                        BookTree.testClearCd(p);
                        float hh = husk.getHealth();
                        BookTree.useWheel(p, 0);   // Vault Step / Sheathe
                        if (BookTree.wheelCd(p, 0) <= 0) bad.add(BookTree.WHEEL_NAMES[kind][0] + " didn't go off");
                        for (int w = 1; w <= 3; w++) { BookTree.testSet(bk, "w" + w, 1); BookTree.useWheel(p, w); }
                        if (husk.getHealth() < hh) bad.add("a wheel move harmed the husk");
                        if (tre) {   // the relics: slots open with the Relics branch, a relic sets and comes back out, the panel shows it
                            ItemStack bb = BookTree.book(p);
                            if (VaultRelics.slots(p) != 0) bad.add("relic slots open with no Relics node");
                            BookTree.testSet(bb, "r1", 1);
                            BookTree.testSet(bb, "r3", 1);
                            if (VaultRelics.slots(p) != 2) bad.add("two setting nodes didn't open two relic slots (" + VaultRelics.slots(p) + ")");
                            ItemStack rel = new ItemStack(VaultRelics.item(VaultRelics.MIRROR_PLATE));
                            if (!VaultRelics.setIn(p, rel, VaultRelics.MIRROR_PLATE) || !VaultRelics.has(p, VaultRelics.MIRROR_PLATE) || !rel.isEmpty()) bad.add("a relic wouldn't set");
                            if (VaultRelics.setIn(p, new ItemStack(VaultRelics.item(VaultRelics.MIRROR_PLATE)), VaultRelics.MIRROR_PLATE)) bad.add("the same relic set twice");
                            int[] ex = BladeTrees.extra(p, BookTree.TREASURE);
                            if (ex.length < 6 || ex[2] != 2 || ex[3] != java.util.Arrays.asList(VaultRelics.ALL).indexOf(VaultRelics.MIRROR_PLATE)) bad.add("the relic panel is wrong: " + java.util.Arrays.toString(ex));
                            int before = p.getInventory().countItem(VaultRelics.item(VaultRelics.MIRROR_PLATE));
                            BookTree.act(p, 4, 0, "");
                            if (VaultRelics.has(p, VaultRelics.MIRROR_PLATE) || p.getInventory().countItem(VaultRelics.item(VaultRelics.MIRROR_PLATE)) != before + 1) bad.add("taking the relic out didn't give it back");
                            // Hoarder's Curse adds to a page's blow for each relic set
                            VaultRelics.testPut(bb, VaultRelics.TWIN_HEAD, VaultRelics.DRAG_HOOK);
                            float m0 = BladeTrees.mult(p, husk, "gilded_spear");
                            BookTree.testSet(bb, "K5", 1);
                            if (BladeTrees.mult(p, husk, "gilded_spear") <= m0 + 0.05f) bad.add("Hoarder's Curse added nothing");
                            BookTree.testSet(bb, "K5", 0);
                            VaultRelics.testPut(bb);
                            BookTree.testSet(bb, "r1", 0);
                            BookTree.testSet(bb, "r3", 0);
                        }
                    } else if (kind == BookTree.BLACK || kind == BookTree.DARK) {
                        // a page's blow: the tree grows and the target is flaked (Black) or shrouded (Dark); Heavier Edge / Keener Dark add to it
                        float xp0 = BookTree.xp(bk);
                        husk.invulnerableTime = 0;
                        float h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, kind == BookTree.BLACK ? "zetten" : "black_blade");
                        if (BookTree.xp(BookTree.book(p)) <= xp0) bad.add("a page's blow didn't grow the tree");
                        if (!EdgeTrees.testMarked(husk)) bad.add("the blow didn't mark the husk");
                        float plain = h0 - husk.getHealth();
                        BookTree.testSet(bk, kind == BookTree.BLACK ? "b1" : "c1", 3);
                        husk.invulnerableTime = 0;
                        h0 = husk.getHealth();
                        AstaFx.damage(p, husk, 5f, kind == BookTree.BLACK ? "zetten" : "black_blade");
                        if (h0 - husk.getHealth() <= plain + 0.01f) bad.add("three ranks of the damage node added nothing (" + plain + " -> " + (h0 - husk.getHealth()) + ")");
                        BookTree.testSet(bk, kind == BookTree.BLACK ? "b1" : "c1", 0);
                        BookTree.testClearCd(p);
                        BookTree.useWheel(p, 0);   // Sword Call / Dark Cloak
                        if (kind == BookTree.DARK && EdgeTrees.extra(p, BookTree.DARK)[0] <= 0) bad.add("Dark Cloak didn't take");
                    } else if (kind == BookTree.OMEN) {
                        // the Ledger of Ill Luck: a calamity grows the tree, Ill Star makes it land harder, Read the Signs marks
                        BookTree.testSet(bk, "c1", 3);
                        float xp0 = BookTree.xp(bk);
                        OmenFx.testSet(husk, 60f, 0f);
                        OmenFx.calamity(p, husk, false);
                        if (BookTree.xp(BookTree.book(p)) <= xp0) bad.add("a calamity didn't grow the tree");
                        BookTree.testClearCd(p);
                        husk.setTarget(p);
                        float m0 = OmenFx.testMisfortune(husk);
                        BookTree.useWheel(p, 0);
                        if (OmenFx.testMisfortune(husk) < m0 + 14f) bad.add("Read the Signs didn't add Misfortune (" + m0 + " -> " + OmenFx.testMisfortune(husk) + ")");
                    } else {
                        husk.setTarget(p);
                        p.invulnerableTime = 0;
                        int seen0 = ForeseenFx.testSeen;
                        hits0 = GameTests.playerHits;
                        boolean took = p.hurt(p.damageSources().mobAttack(husk), 4f);
                        if (ForeseenFx.testHeld(p) != 1) bad.add("the husk's blow wasn't held (" + ForeseenFx.testHeld(p) + " held; reached Foresight " + (ForeseenFx.testSeen - seen0)
                                + "; hurt returned " + took + "; mode " + p.gameMode.getGameModeForPlayer() + ", invulnerable " + p.isInvulnerable() + ", hp " + p.getHealth() + ")");
                        if (GameTests.playerHits > hits0) bad.add("a foreseen blow landed at once");
                        p.teleportTo(sl(), home.x, home.y, home.z - 5, 0f, 0f);   // step out of reach
                    }
                }
                if (t == 30) {
                    if (kind == BookTree.VECTOR) {
                        if (arrow == null || arrow.getOwner() != p) bad.add("the arrow wasn't turned back (owner " + (arrow == null ? "none" : arrow.getOwner()) + ")");
                        // a blow: mastery 5's first blow comes back whole
                        p.invulnerableTime = 0;
                        int h = GameTests.playerHits;
                        huskHp = husk.getHealth();
                        p.hurt(p.damageSources().mobAttack(husk), 4f);
                        if (GameTests.playerHits > h) bad.add("the first blow of the fight wasn't returned whole");
                        BookTree.useWheel(p, 0);
                        if (VectorFx.testStance(p) != 1) bad.add("Stance Shift didn't move to Return");
                    } else if (kind == BookTree.FUSE) {
                        if (husk.getHealth() >= huskHp) bad.add("Detonate did no damage to the armed husk");
                        if (FuseFx.testArmed(p) != 0) bad.add("still " + FuseFx.testArmed(p) + " armed after Detonate");
                        BookTree.testSet(bk, "w1", 1);
                        BookTree.useWheel(p, 1);
                        if (FuseFx.testMode(p) != FuseFx.TIMER) bad.add("Fuse Mode didn't switch to the timer");
                        huskHp = husk.getHealth();
                        husk.invulnerableTime = 0;
                        husk.hurt(p.damageSources().playerAttack(p), 1f);
                        huskHp = husk.getHealth();
                    } else if (kind == BookTree.BOUND) {
                        if (husk.getHealth() >= huskHp) bad.add("the demon never struck the husk in 1.5 s of takeover");
                        // a villager about to die near you: the seraph wakes and it doesn't die
                        villager = net.minecraft.world.entity.EntityType.VILLAGER.create(sl());
                        if (villager != null) {
                            villager.moveTo(home.x - 2, home.y, home.z - 2, 0f, 0f); villager.setNoAi(true); sl().addFreshEntity(villager);
                            villager.setHealth(2f);
                            villager.invulnerableTime = 0;
                            villager.hurt(villager.damageSources().mobAttack(husk), 10f);
                            if (!villager.isAlive()) bad.add("Never Again: the villager died beside you");
                            if (!BoundFx.testAwake(p)) bad.add("Never Again: the seraph didn't wake for a dying ally");
                            else if (!p.getAbilities().mayfly) bad.add("awake, but no flight");
                        }
                    } else if (kind == BookTree.BLACK) {
                        if (!p.getMainHandItem().is(com.ironspellgrimoire.registry.AddonItemRegistry.DEMON_SLAYER_SWORD.get())) bad.add("Sword Call didn't put the greatsword in your hand (" + p.getMainHandItem() + ")");
                    } else if (kind == BookTree.DARK) {
                        BookTree.testSet(bk, "w1", 1);
                        double z0 = p.getZ();
                        BookTree.useWheel(p, 1);   // Shadow Step, ahead
                        if (Math.abs(p.getZ() - z0) + Math.abs(p.getX() - home.x) < 2) bad.add("Shadow Step didn't move you");
                    } else if (kind == BookTree.OMEN) {
                        if (husk.getHealth() >= huskHp) bad.add("the calamity did no damage to the husk");
                        BookTree.testSet(bk, "w2", 1);
                        int toks = OmenFx.testTokens(p);
                        BookTree.useWheel(p, 2);
                        if (OmenFx.testTokens(p) != toks + 1) bad.add("Bad Penny didn't leave a token");
                    } else if (kind == BookTree.WIND || kind == BookTree.MERIDIAN || kind == BookTree.OVERDRIVE || kind == BookTree.WEATHER || kind == BookTree.TREASURE || kind == BookTree.SLASH) {
                        // tree, wheel and passive were checked at the start
                    } else {
                        if (ForeseenFx.testHeld(p) != 0) bad.add("the held blow never resolved");
                        if (GameTests.playerHits > hits0) bad.add("the blow landed though you stepped out of reach");
                        if (ForeseenFx.testLastDodge(p) < 0) bad.add("stepping away wasn't a dodge");
                        // now stay: it lands
                        p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                        p.invulnerableTime = 0;
                        hits0 = GameTests.playerHits;
                        p.hurt(p.damageSources().mobAttack(husk), 4f);
                    }
                }
                if (t == 34 && kind == BookTree.VECTOR) {
                    if (husk.getHealth() >= huskHp) bad.add("the returned blow did no damage to the husk");
                }
                if (t == 100) {
                    if (kind == BookTree.FUSE && husk.getHealth() >= huskHp) bad.add("the 3 s timer never set the armed husk off");
                    if (kind == BookTree.FORESEEN && GameTests.playerHits <= hits0) bad.add("a blow you stayed for never landed");
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, "points, ranks, requirements, a keystone pair, Unlearn All, the wheel lock, and the passive all work");
                    else fail(name, String.join("; ", bad));
                    end();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
    }

    static final class BossTest extends Test {
        public final Supplier<? extends EntityType<?>> type;
        public Mob boss; public BlockState[] before; public int fx0, hits0, maxPhase = -1; public double moved; public Vec3 last; public float maxHp, lowHp; public boolean oneShotOk = true; public String err;
        public BossTest(String n, Supplier<? extends EntityType<?>> type) { super("boss " + n); this.type = type; }
        @Override public Class<?>[] roots() {
            Entity e = type.get().create(sl());
            if (e == null) return null;
            Class<?> c = e.getClass();
            e.discard();
            return new Class<?>[]{c};
        }
        @Override public void start() {
            cancelCast(); clearArea(); if (dummy != null) { dummy.discard(); dummy = null; }
            resetPlayer(true);
            var hp = p.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null && hp.getModifier(HP) == null) hp.addTransientModifier(new AttributeModifier(HP, "Game test", 2000, AttributeModifier.Operation.ADDITION));
            p.setHealth(p.getMaxHealth());
            before = snapshot();
            Entity e = type.get().create(sl());
            if (!(e instanceof Mob m)) { err = "could not be created"; return; }
            boss = m;
            boss.moveTo(home.x, home.y, home.z + 12, 180f, 0f);
            if (boss instanceof com.ironspellgrimoire.entity.MemoryGuardian g) g.setup(0, p.getUUID());
            if (boss instanceof com.ironspellgrimoire.entity.RiftLord g) g.setup(2, 3, 1);   // the Sovereign: every move it has
            sl().addFreshEntity(boss);
            boss.setTarget(p);
            maxHp = boss.getMaxHealth(); lowHp = boss.getHealth();
            fx0 = AddonNetwork.fxSent; hits0 = playerHits; last = boss.position();
        }
        @Override public boolean tick(int t) {
            p.setHealth(p.getMaxHealth());
            p.teleportTo(home.x, home.y, home.z);   // the player stands their ground
            if (err != null) { fail(name, err); return true; }
            if (boss.isAlive()) {
                moved += boss.position().distanceTo(last); last = boss.position();
                maxPhase = Math.max(maxPhase, phaseOf(boss));
                if (boss.getTarget() == null) boss.setTarget(p);
                if (t == 40) {   // a one-shot: it must not die to it, nor lose much more than a sixth of its health
                    float h = boss.getHealth();
                    boss.hurt(p.damageSources().playerAttack(p), 1.0e7f);
                    if (!boss.isAlive() || boss.getHealth() <= 0 || h - boss.getHealth() > maxHp * 0.16f) oneShotOk = false;
                } else if (t > 40 && t % 25 == 0) boss.hurt(p.damageSources().playerAttack(p), maxHp * 0.12f);
                lowHp = Math.min(lowHp, boss.getHealth());
            }
            // done once it has shown enough: hurt the player, reached its second phase (or left the field) - at least 15 s,
            // at most 40 s
            boolean shown = playerHits - hits0 > 0 && (maxPhase >= 2 || maxPhase < 0 || !boss.isAlive()) && lowHp < maxHp - 0.01f;
            if (t < 800 && !(t >= 300 && shown)) return false;
            int fx = AddonNetwork.fxSent - fx0, attacks = playerHits - hits0, secs = Math.max(1, t / 20);
            boolean ok = true;
            if (!oneShotOk) { fail(name, "a one-shot killed it or took more than 16% of its health"); ok = false; }
            if (lowHp >= maxHp - 0.01f) { fail(name, "never took damage in " + secs + " s"); ok = false; }
            String ch = changes(before);
            if (!ch.isEmpty()) { fail(name, "changed the world: " + ch); ok = false; }
            if (attacks == 0) warn(name, "never hurt the player in " + secs + " s");
            if (moved < 1) warn(name, "never moved in " + secs + " s");
            if (maxPhase >= 0 && maxPhase < 2) warn(name, "didn't reach its second phase (health down to " + Math.round(100 * lowHp / maxHp) + "%)");
            if (fx > secs * 120) warn(name, "heavy: " + fx / secs + " effect packets a second");
            if (ok) pass(name, String.format("%d hits on the player, moved %.0f blocks, phase %d, health down to %d%%, %d fx/s", attacks, moved, maxPhase, Math.round(100 * lowHp / maxHp), fx / secs));
            if (boss.isAlive()) boss.discard();
            clearArea();
            var hp = p.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.removeModifier(HP);
            p.setHealth(p.getMaxHealth());
            return true;
        }
    }
    /** Rift parties: the opener's party walks in after them (and back after a fall); others can invade, but a sealing room
     *  puts them out and they're no member; the crack stays open while the rift lasts. */
    public static final class RiftPartyTest extends Test {
        public RiftPartyTest() { super("rift party: members follow in, invaders aren't members, the crack stays open"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class, GrimoireParty.class}; }
        public final List<String> bad = new ArrayList<>();
        public Rifts.Rift r;
        static final UUID FRIEND = UUID.fromString("15a0e5e5-0000-4000-8000-0000000000ab");
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            p.getPersistentData().remove(Rifts.LOCK);
            Story.testClear(p.server);
            r = Rifts.open(p, home.add(40, 0, 0), 1);
            r.owner = FRIEND.toString();   // a friend went in first
        }
        @Override public boolean tick(int t) {
            var gd = GrimoireParty.data(p.server);
            try {
                long now = p.server.overworld().getGameTime();
                if (!Rifts.crackOpen(r, now)) bad.add("the crack closed once someone was in");
                gd.partyOf.remove(p.getUUID()); gd.partyOf.remove(FRIEND);
                if (Rifts.member(r, p)) bad.add("a player outside the opener's party counted as a member");
                gd.partyOf.put(FRIEND, 9001); gd.partyOf.put(p.getUUID(), 9001);
                if (!Rifts.member(r, p)) bad.add("a party member wasn't a member");
                Rifts.enter(p, r);
                if (Rifts.riftOf(p) != r) bad.add("the second party member couldn't follow in");
                if (!Rifts.crackOpen(r, now)) bad.add("the crack closed behind the second member");
                gd.partyOf.remove(p.getUUID());   // now an invader: in, but not a member
                if (Rifts.member(r, p)) bad.add("an invader counted as a member");
                Rifts.testExpelled = 0;
                p.teleportTo(p.serverLevel(), p.getX() + 5, p.getY(), p.getZ(), 0, 0);
                Rifts.expel(p.serverLevel(), r, p);
                var c = r.centre(r.rooms.get(0));
                if (Rifts.testExpelled != 1 || Math.hypot(p.getX() - c.x, p.getZ() - c.z) > 1) bad.add("a sealing room didn't put the invader back at the entrance");
                Rifts.Rift trial = Rifts.open(p, home.add(60, 0, 0), 1);
                trial.ascension = true;
                if (Rifts.crackOpen(trial, now)) bad.add("the Ascension trial shouldn't have a crack");
                Rifts.close(p.server, trial);
            } catch (Throwable x) { bad.add("threw " + x); }
            gd.partyOf.remove(p.getUUID()); gd.partyOf.remove(FRIEND);
            if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
            if (r != null) Rifts.close(p.server, r);
            if (bad.isEmpty()) pass(name, "crack open while the rift lasts; party follows in; invader not a member, put out of a sealing room; trials solo");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** Group scaling (+2 foes and +30% health in combat rooms, +1 trap beam, +50% boss health per extra member) and personal loot. */
    public static final class RiftScalingTest extends Test {
        public RiftScalingTest() { super("rift groups: more foes with 2 players, personal loot"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class}; }
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            try {
                if (Rifts.waveSize(2, 2) != Rifts.waveSize(2, 1) + 2) bad.add("2 players should bring 2 more foes a wave");
                if (Math.abs(Rifts.foeHealth(2, 2) / Rifts.foeHealth(2, 1) - 1.3) > 1e-6) bad.add("2 players should give foes +30% health");
                if (Rifts.beams(1) != 2 || Rifts.beams(2) != 3 || Rifts.beams(5) != 4) bad.add("trap beams: " + Rifts.beams(1) + "/" + Rifts.beams(2) + "/" + Rifts.beams(5) + " (want 2/3/4)");
                var h = EntityType.HUSK.create(sl());
                float base = h.getMaxHealth();
                Rifts.scaleBoss(h, 2);
                if (Math.abs(h.getMaxHealth() - base * 1.5f) > 0.01f) bad.add("a boss with 2 players should have +50% health (" + base + " -> " + h.getMaxHealth() + ")");
                // personal loot: each gets their own roll
                var friend = net.minecraftforge.common.util.FakePlayerFactory.get(sl(), new com.mojang.authlib.GameProfile(UUID.fromString("15a0e5e5-0000-4000-8000-0000000000ac"), "ISGTestLoot"));
                p.getInventory().clearContent(); friend.getInventory().clearContent();
                Rifts.Rift r = Rifts.open(p, home.add(40, 0, 0), 2);
                Rifts.testShares = 0;
                Rifts.give(sl(), p, Rifts.roll(r, true));
                Rifts.give(sl(), friend, Rifts.roll(r, true));
                Rifts.close(p.server, r);
                int a = p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD), b = friend.getInventory().countItem(net.minecraft.world.item.Items.EMERALD);
                if (Rifts.testShares != 2 || a < 10 || b < 10) bad.add("each player should get their own share (" + a + " / " + b + " emeralds)");
                p.getInventory().clearContent();
            } catch (Throwable x) { bad.add("threw " + x); }
            if (bad.isEmpty()) pass(name, "+2 foes / +30% health / +1 beam / bosses +50% per extra member; each player their own relic roll");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

}
