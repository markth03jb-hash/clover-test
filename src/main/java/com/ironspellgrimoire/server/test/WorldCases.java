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

/** Game tests (queued by GameTestCases.build): World. */
final class WorldCases {
    private WorldCases() {}


    /** Two players: a second (fake) player stands in front of the test player. With grimoire PvP on, magic may reach
     *  them; with it off, it must not - for blasts and lines (FxUtil.enemies), Ill Omen's pursuit, the Bound Demon's
     *  takeover. Either way they're family: Bond Guard binds them and a Hidden Tenant hides in them. And a player's blow
     *  is foreseen like a mob's. */
    public static final class MultiplayerTest extends Test {
        public MultiplayerTest() { super("multiplayer: a second player, PvP on and off"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{FxUtil.class, OmenFx.class, ForeseenFx.class, BoundFx.class, FuseFx.class, com.ironspellgrimoire.AddonConfig.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public net.minecraftforge.common.util.FakePlayer other;
        public ItemStack prev = ItemStack.EMPTY;
        public boolean pvpWas;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            pvpWas = com.ironspellgrimoire.AddonConfig.pvp();
            other = net.minecraftforge.common.util.FakePlayerFactory.get(sl(), new com.mojang.authlib.GameProfile(UUID.fromString("15a0e5e5-0000-4000-8000-0000000000aa"), "ISGTestFriend"));
            other.moveTo(home.x, home.y, home.z + 3, 180f, 0f);
            other.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            if (!sl().players().contains(other)) sl().addNewPlayer(other);
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);   // facing south, at the other player
        }
        public void end() {
            try { com.ironspellgrimoire.AddonConfig.PVP.set(pvpWas); } catch (Throwable ignored) {}
            if (other != null) sl().removePlayerImmediately(other, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            BoundFx.testReset(p); FuseFx.testReset(p); ForeseenFx.testReset(p); OmenFx.testReset(p);
        }
        public boolean nearEnemy() { return FxUtil.enemies(sl(), p, p.getBoundingBox().inflate(6)).contains(other); }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {
                    com.ironspellgrimoire.AddonConfig.PVP.set(true);
                    if (!com.ironspellgrimoire.AddonConfig.mayHurt(p, other)) bad.add("PvP on, but the rule says no (server pvp " + sl().getServer().isPvpAllowed() + ")");
                    else {
                        if (!nearEnemy()) bad.add("PvP on: blasts and lines don't see the other player");
                        // a player's blow is foreseen like a mob's
                        wear(com.ironspellgrimoire.registry.AddonItemRegistry.FORESEEN_GRIMOIRE.get());
                        ForeseenFx.testReset(p);
                        var ev = new net.minecraftforge.event.entity.living.LivingAttackEvent(p, other.damageSources().playerAttack(other), 3f);
                        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
                        if (!ev.isCanceled() || ForeseenFx.testHeld(p) != 1) bad.add("PvP on: another player's blow wasn't foreseen");
                        // Ill Omen: a player closing in is a pursuer
                        wear(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get());
                        other.xo = other.getX(); other.yo = other.getY(); other.zo = other.getZ() + 0.3;   // it was further away a tick ago
                        if (!OmenFx.pursues(other, p)) bad.add("PvP on: a player closing in isn't an Ill Omen pursuer");
                        // the demon may go for them
                        wear(com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get());
                        BoundFx.testReset(p);
                        if (BoundFx.testPick(p) != other) bad.add("PvP on: the demon wouldn't go for the other player (the only creature near)");
                    }
                }
                if (t == 4) {
                    com.ironspellgrimoire.AddonConfig.PVP.set(false);
                    if (com.ironspellgrimoire.AddonConfig.mayHurt(p, other)) bad.add("PvP off, but the rule still says yes");
                    if (nearEnemy()) bad.add("PvP off: blasts and lines still reach the other player");
                    wear(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get());
                    other.xo = other.getX(); other.yo = other.getY(); other.zo = other.getZ() + 0.3;
                    if (OmenFx.pursues(other, p)) bad.add("PvP off: the other player still counts as an Ill Omen pursuer");
                    wear(com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get());
                    BoundFx.testReset(p);
                    if (BoundFx.testPick(p) == other) bad.add("PvP off: the demon would still go for the other player");
                    // family either way: Bond Guard binds them
                    if (!BoundFx.ally(p, other)) bad.add("the other player isn't family to the Bound Demon");
                    BoundFx.bondGuard(p, 0);
                    if (BoundFx.testLinks(p) != 1) bad.add("Bond Guard didn't bind the other player");
                    // and a Hidden Tenant hides in them
                    wear(com.ironspellgrimoire.registry.AddonItemRegistry.FUSE_GRIMOIRE.get());
                    FuseFx.testReset(p);
                    FuseFx.hiddenTenant(p, 0);
                    if (!FuseFx.testHost(p, other)) bad.add("Hidden Tenant didn't hide in the other player you looked at");
                }
                if (t == 6) {
                    if (bad.isEmpty()) pass(name, "PvP on: reachable, foreseen, a pursuer, a takeover target; PvP off: none of those; family to Bond Guard and Hidden Tenant either way");
                    else fail(name, String.join("; ", bad));
                    end();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
    }

    /** PvP damage: a player's spell on another player lands at the config's multiplier (0.35); on a mob, and plain melee, unchanged. */
    public static final class PvpDamageTest extends Test {
        public PvpDamageTest() { super("pvp: spell damage scaled, melee and mobs not"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{PvpDamage.class, GrimoireParty.class, com.ironspellgrimoire.AddonConfig.class}; }
        public final List<String> bad = new ArrayList<>();
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); }
        public float hit(net.minecraft.world.entity.LivingEntity t, net.minecraft.world.damagesource.DamageSource src, float amount) {
            var ev = new net.minecraftforge.event.entity.living.LivingHurtEvent(t, src, amount);
            PvpDamage.onHurt(ev);
            return ev.getAmount();
        }
        @Override public boolean tick(int t) {
            try {
                net.minecraftforge.common.util.FakePlayer o = net.minecraftforge.common.util.FakePlayerFactory.get(sl(), new com.mojang.authlib.GameProfile(UUID.fromString("0c0ffee0-0000-4000-8000-0000000b0b0b"), "isg_pvp_test"));
                net.minecraft.world.entity.monster.Zombie z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                float k = com.ironspellgrimoire.AddonConfig.pvpDamage();
                var spell = p.damageSources().indirectMagic(p, p);
                float onPlayer = hit(o, spell, 20f), onMob = hit(z, spell, 20f);
                if (Math.abs(onMob - 20f) > 1e-3) bad.add("a mob took " + onMob + " (should be 20)");
                if (Math.abs(onPlayer - 20f * k) > 1e-3) bad.add("a player took " + onPlayer + " from a spell (should be " + 20f * k + ")");
                if (Math.abs(onPlayer / onMob - 0.35f) > 0.02f && Math.abs(k - 0.35f) < 1e-3) bad.add("not ~35% of the mob's");
                PvpDamage.testSwing(p, false);
                float cast = hit(o, p.damageSources().playerAttack(p), 20f);   // the mod's spells that strike as the caster
                if (Math.abs(cast - 20f * k) > 1e-3) bad.add("a grimoire spell striking as the caster wasn't scaled (" + cast + ")");
                PvpDamage.testSwing(p, true);
                float sword = hit(o, p.damageSources().playerAttack(p), 20f);
                PvpDamage.testSwing(p, false);
                if (Math.abs(sword - 20f) > 1e-3) bad.add("plain melee was scaled (" + sword + ")");
                float self = hit(p, p.damageSources().indirectMagic(p, p), 20f);
                if (Math.abs(self - 20f) > 1e-3) bad.add("your own spell on yourself was scaled");
                if (z != null) z.discard();
            } catch (Throwable x) { bad.add("threw " + x); }
            if (bad.isEmpty()) pass(name, "spell on a player x" + com.ironspellgrimoire.AddonConfig.pvpDamage() + ", on a mob x1, melee x1");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The mobs' side: danger by distance, packs, the late traits, elites that learn your magic, deeper rifts. */
    public static final class MobProgressTest extends Test {
        public MobProgressTest() { super("mob progression: danger, packs, late traits, learning elites, deep rifts"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{EliteMobs.class, EliteTraits.class, PackMobs.class, SchoolUse.class, WorldGrowth.class, Rifts.class}; }
        public final List<String> bad = new ArrayList<>();
        public Mob leader, unyield, over, ward, blink;
        public Vec3 blinkAt;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            var sp = sl().getSharedSpawnPos();
            if (EliteMobs.dangerAt(sl(), new Vec3(sp.getX() + 100, 64, sp.getZ())) != 0) bad.add("danger near spawn isn't 0");
            if (EliteMobs.dangerAt(sl(), new Vec3(sp.getX() + 1500, 64, sp.getZ())) != 1) bad.add("danger at 1500 blocks isn't 1");
            if (EliteMobs.dangerAt(sl(), new Vec3(sp.getX() + 6000, 64, sp.getZ())) != 4) bad.add("danger at 6000 blocks isn't 4");
            leader = zombie(0, 4);
            PackMobs.testLead(leader, 1);
            unyield = zombie(4, 6); EliteMobs.testMake(unyield, 4, 1 << EliteMobs.UNYIELDING);
            over = zombie(-4, 6); EliteMobs.testMake(over, 4, 1 << EliteMobs.OVERSEER);
            ward = zombie(-5, 7);
            blink = zombie(2, 8); EliteMobs.testMake(blink, 4, 1 << EliteMobs.BLINKER);
            SchoolUse.testReset(p); SchoolUse.testCount(p, "fire", 10);
        }
        public Mob zombie(double dx, double dz) {
            Mob z = EntityType.ZOMBIE.create(sl());
            z.moveTo(home.x + dx, home.y, home.z + dz, 0f, 0f);
            z.setNoAi(true);
            z.getPersistentData().put(EliteMobs.TAG, new CompoundTag());   // no roll of its own
            sl().addFreshEntity(z);
            return z;
        }
        @Override public boolean tick(int t) {
            try {
                if (t == 2) {
                    int n = PackMobs.testPack(leader).size();
                    if (n < 3) bad.add("the pack leader came with " + n + " followers");
                    float hp = unyield.getHealth();
                    unyield.hurt(p.damageSources().playerAttack(p), 100f);
                    if (hp - unyield.getHealth() > unyield.getMaxHealth() * 0.2f + 0.01f) bad.add("Unyielding took more than a fifth of its health in one hit");
                    float w0 = ward.getHealth();
                    ward.hurt(p.damageSources().magic(), 10f);
                    if (Math.abs((w0 - ward.getHealth()) - 7f) > 0.2f) bad.add("a mob beside an Overseer took " + (w0 - ward.getHealth()) + " of 10 (should be 7)");
                    blinkAt = blink.position();
                    for (int i = 0; i < 3; i++) { blink.invulnerableTime = 0; blink.hurt(p.damageSources().playerAttack(p), 1f); }
                    if (blink.position().distanceTo(blinkAt) < 1) bad.add("the Blinker didn't step behind after three hits");
                    Mob learner = zombie(0, 10);
                    EliteMobs.testMake(learner, 4, 1 << EliteMobs.SPRINTER);
                    EliteMobs.adapt(learner, p);
                    if (!"fire".equals(EliteMobs.resists(learner))) bad.add("a rank 4 elite didn't learn fire from a fire mage (" + EliteMobs.resists(learner) + ")");
                    leader.kill();
                }
                if (t == 4) {
                    int scattering = 0;
                    for (Mob k : sl().getEntitiesOfClass(Mob.class, new AABB(home, home).inflate(20), k -> k.getPersistentData().hasUUID(PackMobs.MEMBER))) if (PackMobs.testScattering(k)) scattering++;
                    if (scattering < 3) bad.add("only " + scattering + " of the pack scattered when the leader fell");
                    // deeper rifts for a higher tier
                    BossLadder.testReset(p); BossLadder.testKill(p, 4, 0, 0); BossLadder.testKill(p, 0, 0, 0); BossLadder.testGate(p);
                    Rifts.Rift r = new Rifts.Rift(); r.rank = 2; r.depth = 2 * (BossLadder.tier(p) - 1);
                    Rifts.layout(r, java.util.concurrent.ThreadLocalRandom.current());
                    int elites = 0; for (Rifts.Room room : r.rooms) if (room.type == Rifts.ELITE) elites++;
                    if (r.rooms.size() < 9) bad.add("a tier III rift has only " + r.rooms.size() + " rooms");
                    if (elites < 2) bad.add("a deep rift has " + elites + " mini-boss rooms");
                    BossLadder.testReset(p);
                    SchoolUse.testReset(p);
                    clearArea();
                    if (bad.isEmpty()) pass(name, "danger 0/1/4 at 100/1500/6000 blocks, a pack of 3+ that scatters, Unyielding capped at a fifth, Overseer -30%, Blinker steps behind, a rank 4 elite learned fire, a tier III rift runs deeper with mini-bosses");
                    else fail(name, String.join("; ", bad));
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearArea(); return true; }
        }
    }

    /** The signature drops at work: Grave Knot, Hexbound Ink, Lich's Page, Turncoat Sigil. */
    public static final class RelicTest extends Test {
        public RelicTest() { super("signature drops: Grave Knot, Hexbound Ink, Lich's Page, Turncoat Sigil"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BossRelics.class, com.ironspellgrimoire.item.SignatureItem.class, BookTree.class}; }
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); BossRelics.testForget(p); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            ItemStack prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            try {
                // the Grave Knot: a killing blow leaves you at 1
                ItemStack knot = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.GRAVE_KNOT.get());
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, knot));
                var death = new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().magic());
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(death);
                if (!death.isCanceled() || p.getHealth() > 1.01f) bad.add("the Grave Knot didn't hold");
                var again = new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().magic());
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(again);
                if (again.isCanceled()) bad.add("the Grave Knot held twice in a row");
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, ItemStack.EMPTY));
                p.setHealth(p.getMaxHealth());
                // the Hexbound Ink: the third cast in a row is free
                wear(com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get());
                ItemStack book = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (!BossRelics.inscribe(p, new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.HEXBOUND_INK.get()), (com.ironspellgrimoire.item.SignatureItem) com.ironspellgrimoire.registry.AddonItemRegistry.HEXBOUND_INK.get())) bad.add("the Hexbound Ink wouldn't write");
                int[] costs = new int[3];
                for (int i = 0; i < 3; i++) {
                    var ev = new io.redspace.ironsspellbooks.api.events.SpellOnCastEvent(p, "iron_spell_grimoire:redirect", 1, 30, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION.get(), io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK);
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
                    costs[i] = ev.getManaCost();
                }
                if (costs[0] != 30 || costs[1] != 30 || costs[2] != 0) bad.add("Hexbound costs " + costs[0] + ", " + costs[1] + ", " + costs[2]);
                // Lich's Page: +3 tree points
                int pts = BookTree.points(book);
                BossRelics.inscribe(p, new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.LICHS_PAGE.get()), (com.ironspellgrimoire.item.SignatureItem) com.ironspellgrimoire.registry.AddonItemRegistry.LICHS_PAGE.get());
                if (BookTree.points(book) != pts + 3) bad.add("Lich's Page gave " + (BookTree.points(book) - pts) + " points");
                // the Turncoat Sigil's shadow
                Mob z = EntityType.ZOMBIE.create(sl());
                z.moveTo(home.x, home.y, home.z + 4, 0, 0);
                sl().addFreshEntity(z);
                int before = BossRelics.testTurned;
                BossRelics.testTurn(p, z);
                if (BossRelics.testTurned != before + 1) bad.add("the Turncoat Sigil raised nothing");
                z.discard();
            } catch (Throwable x) { bad.add("threw " + x); }
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            BossRelics.testForget(p);
            clearArea();
            if (bad.isEmpty()) pass(name, "the Grave Knot held once, the Hexbound third cast was free, Lich's Page gave +3 points, the Turncoat Sigil raised a shadow");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** The wild families: every kind comes to life, a caster's strike lands, a leader brings its band and rallies, the night hunter steps behind you and resists your magic, the drops. */
    public static final class FolkTest extends Test {
        public FolkTest() { super("wild families: casters, leaders and bands, the night hunter"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{com.ironspellgrimoire.entity.WildFolk.class, WildFolkAI.class}; }
        public final List<String> bad = new ArrayList<>();
        public com.ironspellgrimoire.entity.WildFolk hexer, matron, hunter;
        public int hits0, casts0, rallies0, blinks0;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            sl().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            for (var k : com.ironspellgrimoire.entity.WildFolk.Kind.values()) {
                var w = WildFolkAI.type(k).create(sl());
                if (w == null) { bad.add("no " + k.id); continue; }
                w.getPersistentData().putBoolean("isg_folk_band", true);
                w.moveTo(home.x + (k.ordinal() - 5) * 2, home.y, home.z + 30, 0, 0);
                w.setNoAi(true);
                sl().addFreshEntity(w);
                if (Math.abs(w.getMaxHealth() - k.hp) > 0.5) bad.add(k.id + " has " + w.getMaxHealth() + " health");
            }
            hits0 = playerHits; casts0 = WildFolkAI.testCasts; rallies0 = WildFolkAI.testRallies; blinks0 = WildFolkAI.testBlinks;
            hexer = WildFolkAI.type(com.ironspellgrimoire.entity.WildFolk.Kind.MIRE_HEXER).create(sl());
            hexer.getPersistentData().putBoolean("isg_folk_band", true);
            hexer.moveTo(home.x, home.y, home.z + 8, 180, 0); hexer.setNoAi(true); sl().addFreshEntity(hexer);
            WildFolkAI.cast(hexer, p);
            matron = WildFolkAI.type(com.ironspellgrimoire.entity.WildFolk.Kind.FEN_MATRON).create(sl());
            matron.moveTo(home.x - 6, home.y, home.z + 6, 180, 0); sl().addFreshEntity(matron);   // wild: she brings her band
            hunter = WildFolkAI.type(com.ironspellgrimoire.entity.WildFolk.Kind.GLOAMSTALKER).create(sl());
            hunter.moveTo(home.x + 6, home.y, home.z + 6, 180, 0); hunter.setNoAi(true); sl().addFreshEntity(hunter);
        }
        @Override public boolean tick(int t) {
            try {
                if (t < 24) p.invulnerableTime = 0;   // a blow from the band mustn't shield the player from the Hexer's strike
                if (t == 26) {
                    if (WildFolkAI.testCasts != casts0 + 1) bad.add("the Mire Hexer didn't cast");
                    if (playerHits == hits0) bad.add("the Mire Hexer's strike didn't land where it marked");
                    int band = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.WildFolk.class, matron.getBoundingBox().inflate(8), w -> w != matron && w.kind.family == com.ironspellgrimoire.entity.WildFolk.Family.MIRE && w != hexer).size();
                    if (band < 3) bad.add("the Fen Matron came with " + band + " of her band");
                    matron.setTarget(p); matron.cryCd = 0; WildFolkAI.tick(matron);
                    if (WildFolkAI.testRallies != rallies0 + 1) bad.add("the Fen Matron didn't rally");
                    hunter.setTarget(p); hunter.blinkCd = 0;
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    WildFolkAI.tick(hunter);
                    if (WildFolkAI.testBlinks != blinks0 + 1 || hunter.position().z > p.getZ()) bad.add("the Gloamstalker didn't step behind (" + hunter.position() + ")");
                    SchoolUse.testReset(p); SchoolUse.testCount(p, "fire", 10);
                    var fire = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell("irons_spellbooks:firebolt");
                    if (fire != null && WildFolkAI.taken(hunter, fire.getDamageSource(p), 10f) > 6.01f) bad.add("the Gloamstalker didn't resist a fire mage's fire");
                    SchoolUse.testReset(p);
                    if (bad.isEmpty()) pass(name, "all 10 kinds spawn with their health, the Hexer's marked strike landed, the Matron brought her band and rallied, the Gloamstalker stepped behind and resisted fire");
                    else fail(name, String.join("; ", bad));
                    clearArea();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearArea(); return true; }
        }
    }

    /** The Blood Moon, the Sovereign's second form, mastery quests, the leaders' charms. */
    public static final class WorldEventsTest extends Test {
        public WorldEventsTest() { super("blood moon, the Ashen Crown, mastery quests, leader charms"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BloodMoon.class, CinderSovereignAI.class, BookQuests.class, FolkCharms.class, WorldGrowth.class}; }
        @Override public void start() { cancelCast(); clearArea(); resetPlayer(true); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            ItemStack prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            boolean sov = WorldGrowth.sovereignFallen(sl().getServer());
            try {
                BloodMoon.testSet(sl().getServer(), true);
                if (!BloodMoon.on(sl().getServer())) bad.add("the Blood Moon didn't start");
                BloodMoon.testSet(sl().getServer(), false);
                if (BloodMoon.on(sl().getServer())) bad.add("the Blood Moon didn't end");
                var b = AddonEntities.CINDER_SOVEREIGN.get().create(sl());
                b.setAshen(true);
                if (b.maxPhase() != 4) bad.add("the second form has " + b.maxPhase() + " stages");
                WorldGrowth.testSovereign(sl().getServer(), false);
                WorldGrowth.sovereignFell(sl().getServer());
                if (!WorldGrowth.sovereignFallen(sl().getServer())) bad.add("the Sovereign's fall wasn't kept");
                b.discard();
                // mastery quests
                wear(com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get());
                ItemStack book = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                int pts = BookTree.points(book), xp = GrimoireMastery.xp(book);
                BookQuests.add(p, 1, 25);
                book = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if ((BookQuests.done(book) & 2) == 0) bad.add("25 elites didn't finish the quest");
                if (BookTree.points(book) != pts + 1) bad.add("the quest didn't give a tree point (" + pts + " -> " + BookTree.points(book) + ")");
                if (GrimoireMastery.xp(book) <= xp && xp < GrimoireMastery.THRESHOLDS[GrimoireMastery.cap(book)]) bad.add("the quest gave no mastery (below its cap)");
                // the Slate Ring
                ItemStack ring = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SLATE_RING.get());
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, ring));
                double armor = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                p.tickCount = 20 * 1000;
                FolkCharms.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
                if (p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) < armor + 1.9) bad.add("the Slate Ring gave no armour");
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, ItemStack.EMPTY));
                for (var f : com.ironspellgrimoire.entity.WildFolk.Family.values())
                    if (f != com.ironspellgrimoire.entity.WildFolk.Family.NIGHT && FolkCharms.charm(f).isEmpty()) bad.add("no charm for the " + f);
            } catch (Throwable x) { bad.add("threw " + x); }
            WorldGrowth.testSovereign(sl().getServer(), sov);
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            clearArea();
            if (bad.isEmpty()) pass(name, "the Blood Moon came and went, the second form has 4 stages and is remembered, a quest gave mastery and a tree point, the Slate Ring's armour, a charm for every family");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }

    /** Under load: 40 husks hunting the player and five grimoires' heaviest moves going at once (The Law Itself, a
     *  Loop of Ruin over armed husks, Vector Absolute, a Demon Flurry and the Last Seraph, the Afterimage). The server's
     *  tick time is measured before and during; it fails if the moves push a tick past 50 ms (under 20 ticks a second). */
    public static final class StressTest extends Test {
        public StressTest() { super("stress: 40 hunters and five grimoires at once"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{OmenFx.class, FuseFx.class, VectorFx.class, BoundFx.class, BookTree.class}; }
        public final java.util.List<net.minecraft.world.entity.Mob> mobs = new java.util.ArrayList<>();
        public ItemStack prev = ItemStack.EMPTY;
        public double base, under, worst;
        public int baseN, underN;
        public BlockState[] before;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true);
            prev = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
            prev = prev == null ? ItemStack.EMPTY : prev.copy();
            p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
            for (int i = 0; i < 40; i++) {
                var m = net.minecraft.world.entity.EntityType.HUSK.create(sl());
                if (m == null) continue;
                double a = i * Math.PI * 2 / 40, r = 6 + (i % 4) * 2;
                m.moveTo(home.x + Math.cos(a) * r, home.y, home.z + Math.sin(a) * r, 0f, 0f);
                m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140); m.setHealth(140);
                m.setPersistenceRequired();
                sl().addFreshEntity(m);
                m.setTarget(p);
                mobs.add(m);
            }
            before = snapshot();
        }
        public void end() {
            for (var m : mobs) m.discard();
            for (var a : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.OmenAfterimage.class, new AABB(home, home).inflate(48))) a.discard();
            ItemStack back = prev;
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, back));
            BoundFx.testReset(p); FuseFx.testReset(p); VectorFx.testReset(p); OmenFx.testReset(p);
        }
        public double tickMs() { return sl().getServer().getAverageTickTime(); }
        @Override public boolean tick(int t) {
            try {
                p.setHealth(p.getMaxHealth());
                MagicData.getPlayerMagicData(p).setMana(5000);
                if (t > 20 && t <= 60) { base += tickMs(); baseN++; }   // hunters only
                if (t == 61) {
                    wear(com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE.get()); OmenFx.theLawItself(p, 0); OmenFx.afterimage(p, 0);
                }
                if (t == 63) {
                    wear(com.ironspellgrimoire.registry.AddonItemRegistry.FUSE_GRIMOIRE.get());
                    for (var m : mobs) FuseFx.arm(p, m, true);
                    FuseFx.loopOfRuin(p, 0);
                }
                if (t == 66) { wear(com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE.get()); VectorFx.vectorAbsolute(p, 0); VectorFx.windVector(p, 0); }
                if (t == 69) { wear(com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE.get()); BoundFx.lastSeraph(p, 0); BoundFx.demonFlurry(p, 0); BoundFx.sinnersMark(p, 0); }
                if (t > 70 && t <= 170) { double ms = tickMs(); under += ms; underN++; worst = Math.max(worst, ms); }
                if (t == 171) {
                    double b = base / Math.max(1, baseN), u = under / Math.max(1, underN);
                    String ch = changes(before);
                    String msg = String.format("server tick: %.1f ms with 40 hunters, %.1f ms (worst average %.1f) with the five grimoires going", b, u, worst);
                    if (!ch.isEmpty()) fail(name, "changed the world: " + ch);
                    else if (worst > 50) fail(name, msg + " - over 50 ms: the server falls under 20 ticks a second");
                    else pass(name, msg);
                    end();
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); end(); return true; }
        }
    }

    /** The rivals: calling, the ring, records, yielding and rewards, rematch ranks, the twins' grief, the Legion, Mira's deals, the token. */
    static final class RivalTest extends Test {
        public RivalTest() { super("rivals: ring, yield, rewards, twins, legion, deals, token"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{Rivals.class, SerenAI.class, BrannochAI.class, TwinsAI.class, MiraAI.class, RivalKeepsakes.class,
                com.ironspellgrimoire.entity.Rival.class, com.ironspellgrimoire.entity.TorLegionnaire.class, Boards.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public com.ironspellgrimoire.entity.Rival seren, alder, wren, bran, mira;
        public int stars0;

        public void yieldIt(com.ironspellgrimoire.entity.Rival r) {
            r.setPhase(3);
            r.setHealth(r.getMaxHealth() * 0.05f);
            r.invulnerableTime = 0;
            r.hurt(p.damageSources().playerAttack(p), r.getMaxHealth() * 0.1f);
        }
        public void clearRivals() {
            for (var r : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.Rival.class, new AABB(home, home).inflate(60))) r.discard();
            for (var l : sl().getEntitiesOfClass(com.ironspellgrimoire.entity.TorLegionnaire.class, new AABB(home, home).inflate(60))) l.discard();
        }

        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); clearRivals();
            p.getPersistentData().remove(Rivals.KEY);
            Bounties.addStars(p, 10 - Bounties.stars(p));
            stars0 = Bounties.stars(p);
            p.teleportTo(sl(), home.x, home.y, home.z, 0, 0);
        }

        @Override public boolean tick(int t) {
            try {
                if (t != 3 && t < 200) { p.teleportTo(home.x, home.y, home.z); p.setHealth(p.getMaxHealth()); }
                if (t == 1) {
                    seren = Rivals.call(p, Rivals.SEREN, 0);
                    if (seren == null) { fail(name, "Seren Vale couldn't be called"); return true; }
                    if (seren.arena == null || !p.getUUID().equals(seren.challenger)) bad.add("a called rival has no ring or no challenger");
                }
                if (t == 3) {   // from outside the ring, blows don't land
                    Vec3 out = seren.arena.add(seren.arena.subtract(home).normalize().scale(Rivals.RING + 6));
                    p.teleportTo(out.x, home.y, out.z);
                    float h = seren.getHealth();
                    seren.invulnerableTime = 0;
                    seren.hurt(p.damageSources().playerAttack(p), 10);
                    if (seren.getHealth() < h) bad.add("a blow from outside the ring landed");
                }
                if (t == 6) {
                    if (Rivals.met(p, Rivals.SEREN) != 1) bad.add("meeting Seren wasn't recorded (" + Rivals.met(p, Rivals.SEREN) + ")");
                    ((com.ironspellgrimoire.entity.SerenVale) seren).dodgeAt = Long.MAX_VALUE; ((com.ironspellgrimoire.entity.SerenVale) seren).parryUntil = 0;   // no sidestep or parry for the test's blow
                    yieldIt(seren);
                    if (!seren.yielded || !seren.over || !seren.isAlive()) bad.add("Seren didn't yield at her last line (yielded " + seren.yielded + ", alive " + seren.isAlive() + ")");
                    if (Rivals.wins(p, Rivals.SEREN) != 1) bad.add("the win wasn't recorded");
                    if (Bounties.stars(p) != stars0 + 2) bad.add("a rank-0 win paid " + (Bounties.stars(p) - stars0) + " stars, not 2");
                    if (!p.getInventory().contains(new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.PRISM_RIBBON.get()))) bad.add("the first win gave no Prism Ribbon");
                }
                if (t == 110) {
                    if (seren.isAlive() && !seren.isRemoved()) bad.add("a yielded rival never left");
                    if (Rivals.rankFor(p, Rivals.SEREN) != 1) bad.add("the rematch isn't rank 1");
                    var again = Rivals.call(p, Rivals.SEREN);
                    if (again == null || Math.abs(again.getMaxHealth() - 300 * 1.3f) > 1) bad.add("a rank-1 rematch has " + (again == null ? "nothing" : again.getMaxHealth()) + " health, not 390");
                    if (again != null) again.discard();
                }
                if (t == 112) {   // the twins
                    clearRivals();
                    Rivals.call(p, Rivals.TWINS);
                    var as = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.AlderBellmar.class, new AABB(home, home).inflate(40));
                    var ws = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.WrenBellmar.class, new AABB(home, home).inflate(40));
                    if (as.size() != 1 || ws.size() != 1) { bad.add("the twins came " + as.size() + " + " + ws.size()); }
                    else {
                        alder = as.get(0); wren = ws.get(0);
                        if (!wren.getUUID().equals(alder.partner) || !alder.getUUID().equals(wren.partner)) bad.add("the twins aren't linked");
                    }
                }
                if (t == 116 && alder != null) {
                    yieldIt(alder);
                    if (!alder.yielded || alder.over) bad.add("one twin down ended the fight");
                    if (((com.ironspellgrimoire.entity.WrenBellmar) wren).griefUntil <= sl().getGameTime()) bad.add("Wren didn't grieve");
                    alder.yieldT = 598;
                }
                if (t == 120 && alder != null) {
                    if (alder.yielded) bad.add("Alder didn't get back up after 30 s of Wren standing");
                    else if (alder.getHealth() > alder.getMaxHealth() * 0.31f) bad.add("Alder got up with " + alder.getHealth() + " health");
                    yieldIt(alder);
                    yieldIt(wren);
                    if (!alder.over || !wren.over) bad.add("both twins down didn't end the fight");
                    if (Rivals.wins(p, Rivals.TWINS) != 1) bad.add("the twins' win wasn't recorded");
                }
                if (t == 124) {   // Brannoch and his Legion
                    clearRivals();
                    bran = Rivals.call(p, Rivals.BRANNOCH);
                    if (bran instanceof com.ironspellgrimoire.entity.BrannochTor b) BrannochAI.shieldWall(b, p, 3);
                }
                if (t == 140 && bran instanceof com.ironspellgrimoire.entity.BrannochTor b) {
                    var legion = BrannochAI.legion(b);
                    if (legion.size() < 3) bad.add("Shield Wall raised " + legion.size() + " soldiers, not 3");
                    if (legion.size() >= 2) {
                        var front = legion.get(0); var back = legion.get(1);
                        front.setNoAi(true); back.setNoAi(true);
                        front.moveTo(home.x + 3, home.y, home.z, 0, 0); back.moveTo(home.x - 3, home.y, home.z, 0, 0);
                        Vec3 tf = home.subtract(front.position()), tb = home.subtract(back.position());
                        front.setYRot((float) Math.toDegrees(Math.atan2(-tf.x, tf.z))); front.yHeadRot = front.getYRot(); front.yBodyRot = front.getYRot();
                        back.setYRot((float) Math.toDegrees(Math.atan2(tb.x, -tb.z))); back.yHeadRot = back.getYRot(); back.yBodyRot = back.getYRot();
                        float a = BrannochAI.shield(front, p.damageSources().playerAttack(p), 10), c = BrannochAI.shield(back, p.damageSources().playerAttack(p), 10);
                        if (a > 3.5f || c < 9.9f) bad.add("the shield took " + a + " of 10 from the front and " + c + " from behind");
                    }
                    BrannochAI.standard(b, p);
                    if (!BrannochAI.bearerUp(b) || Math.abs(BrannochAI.guard(b, p.damageSources().playerAttack(p)) - 0.5f) > 0.01f) bad.add("the standard didn't halve his wounds");
                    Rivals.leave(b, false);
                    if (!BrannochAI.legion(b).isEmpty()) bad.add("the Legion stayed after he left");
                }
                if (t == 142) {   // Mira
                    clearRivals();
                    mira = Rivals.call(p, Rivals.MIRA);
                    if (mira instanceof com.ironspellgrimoire.entity.MiraHollowell m) {
                        MiraAI.testOffer(m, p);
                        if (!MiraAI.offering(p)) bad.add("Mira's deal wasn't offered");
                        MiraAI.answer(p, true);
                        if (MiraAI.offering(p) || (MiraAI.deal(p) == null && !MiraAI.LOAN_DUE.containsKey(p.getUUID()))) bad.add("accepting a deal did nothing");
                        var md = io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p);
                        float max = (float) p.getAttributeValue(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get());
                        md.setMana(max);
                        MiraAI.testCollateralize(m, p);
                        if (!MiraAI.testCollateral(p) || md.getMana() > max * 0.75f) bad.add("Collateral took no mana");
                        for (int k = 0; k < 3; k++) MiraAI.struck(m, p);
                        if (MiraAI.testCollateral(p) || md.getMana() < max * 0.99f) bad.add("three hits didn't get the collateral back (" + md.getMana() + "/" + max + ")");
                        Rivals.leave(m, false);
                    } else bad.add("Mira couldn't be called");
                }
                if (t == 146) {   // the Rival's Token, from the Poster Board
                    clearRivals();
                    int before = Bounties.stars(p);
                    Boards.pick(p, Boards.BOUNTY, -3);
                    if (Bounties.stars(p) != before - Boards.TOKEN_COST) bad.add("the token cost " + (before - Bounties.stars(p)) + " stars");
                    boolean has = false;
                    for (ItemStack st : p.getInventory().items) if (st.is(com.ironspellgrimoire.registry.AddonItemRegistry.RIVAL_TOKEN.get())) has = true;
                    if (!has) bad.add("no token was given");
                    if (!Rivals.useToken(p, Rivals.MIRA) || sl().getEntitiesOfClass(com.ironspellgrimoire.entity.MiraHollowell.class, new AABB(home, home).inflate(40)).isEmpty()) bad.add("the token didn't call Mira");
                    if (Rivals.useToken(p, Rivals.SEREN)) bad.add("a second rival came while one was here");
                    clearRivals();
                    // the Prism Ribbon: a blow strikes a reflection
                    ItemStack rib = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.PRISM_RIBBON.get());
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, rib));
                    RivalKeepsakes.RIBBON.remove(p.getUUID());
                    // no grimoire on: a book from an earlier test (the Foreseen holds blows, Vector turns them) would take the blow first
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, ItemStack.EMPTY));
                    var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl());
                    z.moveTo(home.x + 2, home.y, home.z); sl().addFreshEntity(z);
                    int hits = playerHits;
                    p.invulnerableTime = 0;
                    BossIntro.testRelease(p.getUUID());   // a rival's intro card still holding the player would take the blow first
                    p.hurt(z.damageSources().mobAttack(z), 4);
                    if (playerHits != hits || !RivalKeepsakes.RIBBON.containsKey(p.getUUID())) bad.add("the Prism Ribbon let the blow through");
                    z.discard();
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("charm", 0, ItemStack.EMPTY));
                    if (bad.isEmpty()) pass(name, "ring, records, yield, keepsake, rank 1 rematch, twins' grief and rising, shields, standard, deals, collateral, token, Prism Ribbon");
                    else fail(name, String.join("; ", bad));
                    clearRivals(); clearArea();
                    p.getPersistentData().remove(Rivals.KEY);
                    return true;
                }
                return false;
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearRivals(); clearArea(); return true; }
        }
    }

    static final class EliteTest extends Test {
        public EliteTest() { super("elites: threat and every trait"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{EliteMobs.class, EliteTraits.class, com.ironspellgrimoire.entity.CursedChest.class, com.ironspellgrimoire.entity.EliteRift.class}; }
        public final java.util.List<String> bad = new java.util.ArrayList<>();
        public BlockState[] before;
        public net.minecraft.world.entity.Mob over, echo, seeker, dagger, hunter, sprinter, anchored, reflector, pillager, twin0, ghostFrom;
        public Vec3 anchorAt, riftOpen, riftShut, chestBite, chestWait, twinAt, echoAt;
        public java.util.UUID shadowId;
        public net.minecraft.world.entity.projectile.Arrow reflected;
        public boolean dashed;

        public net.minecraft.world.entity.Mob spawn(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, double dx, double dz, int rank, int mask) {
            var m = type.create(sl());
            m.moveTo(home.x + dx, home.y, home.z + dz, 180, 0);
            m.setYBodyRot(180); m.setYHeadRot(180);
            m.setNoAi(true);
            sl().addFreshEntity(m);
            EliteMobs.testMake(m, rank, mask);
            return m;
        }
        public static int bit(int t) { return 1 << t; }
        public void hitPlayer(net.minecraft.world.entity.Mob m, float amount) { p.invulnerableTime = 0; p.hurt(m.damageSources().mobAttack(m), amount); }
        public void hitMob(net.minecraft.world.entity.Mob m, float amount) { m.invulnerableTime = 0; m.hurt(p.damageSources().playerAttack(p), amount); }
        public java.util.List<net.minecraft.world.entity.Mob> marked(Vec3 c, double r) {
            return sl().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(c, c).inflate(r), x -> x.isAlive() && EliteMobs.marked(x) && x.position().distanceTo(c) <= r);
        }

        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            EliteTraits.testEchoHits = 0; EliteTraits.testBurstHits = 0; EliteTraits.testOrbs = 0; EliteTraits.testDaggers = 0;
            EliteTraits.clearShots();
            before = snapshot();
        }

        @Override public boolean tick(int t) {
            try {
                var V = net.minecraft.world.entity.EntityType.VINDICATOR;
                if (t == 2) {   // threat, who may be one, what rolls, what a rank does
                    ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ARCHITECT_GRIMOIRE.get());
                    CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
                    book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
                    EliteMobs.testForgetThreat(p);
                    int th = EliteMobs.threat(p);
                    if (th != 4) bad.add("a mastered grimoire gave threat " + th + ", not 4");
                    top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, ItemStack.EMPTY));
                    EliteMobs.testForgetThreat(p);
                    if (EliteMobs.threat(p) != 0) bad.add("no grimoire still gave threat " + EliteMobs.threat(p));
                    var plain = V.create(sl()); plain.moveTo(home.x + 20, home.y, home.z + 20);
                    sl().addFreshEntity(plain);
                    if (!EliteMobs.eligible(plain)) bad.add("a wild vindicator can't be an elite");
                    plain.getPersistentData().putUUID("isg_bounty_owner", p.getUUID());
                    if (EliteMobs.eligible(plain)) bad.add("a bounty target could be an elite");
                    if (EliteMobs.eligible(dummy)) bad.add("a mob with no AI could be an elite");
                    var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(sl()); golem.moveTo(home.x + 20, home.y, home.z - 20);
                    sl().addFreshEntity(golem);
                    if (EliteMobs.eligible(golem)) bad.add("an iron golem could be an elite");
                    golem.discard(); plain.discard();
                    int champs = 0, models = 0, tooMany = 0;
                    for (int k = 0; k < 300; k++) {
                        int m = EliteMobs.pick(plain, 2, 3);
                        if ((m & EliteMobs.CHAMPION) != 0) champs++;
                        if ((m & EliteMobs.MODEL_TRAITS) != 0 && !EliteMobs.modelsApproved) models++;
                        if (Integer.bitCount(m) > 3) tooMany++;
                        int m5 = EliteMobs.pick(plain, 5, 3);
                        if (Integer.bitCount(m5 & EliteMobs.CHAMPION) > 1) tooMany++;
                    }
                    if (champs > 0) bad.add("champion traits rolled at threat 2");
                    if (models > 0) bad.add("traits whose models aren't approved yet rolled");
                    if (tooMany > 0) bad.add("too many traits (or two champion traits) rolled");
                    var r3 = spawn(V, 20, -10, 3, 0);
                    double hp = r3.getAttribute(Attributes.MAX_HEALTH).getValue() / r3.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
                    double dm = r3.getAttribute(Attributes.ATTACK_DAMAGE).getValue() / r3.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();
                    if (Math.abs(hp - 1.6) > 0.01 || Math.abs(dm - 1.3) > 0.01) bad.add("rank 3 gave " + hp + "x health and " + dm + "x damage, not 1.6 and 1.3");
                    if (r3.getHealth() < r3.getMaxHealth() - 0.01) bad.add("a ranked mob didn't start at full health");
                    if (EliteMobs.testPacket(r3) == null) bad.add("no sync packet");
                    r3.discard();
                }
                if (t == 4) {   // Bulwark, Ironhide, Second Wind
                    var b = spawn(V, 5, 3, 0, bit(EliteMobs.BULWARK));   // faces -z: toward the player at home
                    p.teleportTo(sl(), home.x + 5, home.y, home.z, 0, 0);
                    float h0 = b.getHealth(); hitMob(b, 10);
                    float front = h0 - b.getHealth();
                    p.teleportTo(sl(), home.x + 5, home.y, home.z + 6, 180, 0);
                    h0 = b.getHealth(); hitMob(b, 10);
                    float back = h0 - b.getHealth();
                    p.teleportTo(sl(), home.x, home.y, home.z, 0, 0);
                    if (back <= 0 || Math.abs(front / back - 0.3f) > 0.03f) bad.add("Bulwark took " + front + " from the front and " + back + " from behind (want 30% from the front)");
                    b.discard();
                    var ih = spawn(V, -5, 3, 0, bit(EliteMobs.IRONHIDE));
                    for (int k = 0; k < 3; k++) hitMob(ih, 5);
                    if (ih.getHealth() < ih.getMaxHealth()) bad.add("Ironhide's plates didn't soak the first 3 hits");
                    if (EliteMobs.data(ih).getInt("ih") != 3) bad.add("Ironhide counted " + EliteMobs.data(ih).getInt("ih") + " plates broken, not 3");
                    hitMob(ih, 5);
                    if (ih.getHealth() >= ih.getMaxHealth()) bad.add("the 4th hit on Ironhide didn't land");
                    ih.discard();
                    var sw = spawn(V, 8, 0, 0, bit(EliteMobs.SECOND_WIND));
                    hitMob(sw, 1000);
                    if (!sw.isAlive() || Math.abs(sw.getHealth() - sw.getMaxHealth() * 0.5f) > 0.1f) bad.add("Second Wind didn't bring it back at half health");
                    hitMob(sw, 1000);
                    if (sw.isAlive()) bad.add("Second Wind worked twice");
                }
                if (t == 6) {   // everything that takes a while
                    over = spawn(V, -8, 0, 0, bit(EliteMobs.OVERCHARGED));
                    for (int k = 0; k < 3; k++) hitPlayer(over, 2);
                    if (EliteTraits.testWindup(over) != 20) bad.add("three blows didn't start Overcharged's wind-up (" + EliteTraits.testWindup(over) + ")");
                    echo = spawn(V, 2, -2, 0, bit(EliteMobs.ECHO));
                    echoAt = p.position();
                    hitPlayer(echo, 4);
                    var leech = spawn(V, -2, -2, 0, bit(EliteMobs.LEECH));
                    MagicData.getPlayerMagicData(p).setMana(100);
                    hitPlayer(leech, 2);
                    float mana = MagicData.getPlayerMagicData(p).getMana();
                    if (Math.abs(mana - 90f) > 0.5f) bad.add("Mana Leech left " + mana + " mana of 100, not 90");
                    leech.discard();
                    var dis = spawn(V, -2, 2, 0, bit(EliteMobs.DISRUPTOR));
                    hitPlayer(dis, 1);   // (not casting: nothing to cut off, and nothing breaks)
                    dis.discard();
                    var teth = spawn(V, 0, -14, 0, bit(EliteMobs.TETHER));
                    p.setDeltaMovement(Vec3.ZERO);
                    EliteTraits.testTether(teth, p);
                    if (p.getDeltaMovement().z >= 0) bad.add("Tether didn't drag the player toward it");
                    if (EliteTraits.testRun(teth) == null || EliteTraits.testRun(teth).chainTo != p.getId()) bad.add("Tether's chain isn't shown");
                    teth.discard();
                    p.setDeltaMovement(Vec3.ZERO);
                    seeker = spawn(V, -4, -12, 0, bit(EliteMobs.SEEKER)); seeker.setTarget(p);
                    dagger = spawn(V, 0, -7, 0, bit(EliteMobs.VOLLEY)); dagger.setTarget(p);
                    hunter = spawn(V, 15, -12, 0, bit(EliteMobs.HUNTER)); hunter.setTarget(p);
                    sprinter = spawn(V, -8, -4, 0, bit(EliteMobs.SPRINTER)); sprinter.setTarget(p);
                    anchored = spawn(V, 6, -6, 0, bit(EliteMobs.ANCHORED));
                    anchorAt = anchored.position();
                    anchored.setDeltaMovement(2, 0.6, 0); anchored.hurtMarked = true;
                    pillager = spawn(net.minecraft.world.entity.EntityType.PILLAGER, 8, 12, 0, bit(EliteMobs.VOLLEY));
                    sl().addFreshEntity(new net.minecraft.world.entity.projectile.Arrow(sl(), pillager));
                    reflector = spawn(V, -6, 3, 0, bit(EliteMobs.REFLECTOR));
                    long g = sl().getGameTime();
                    EliteMobs.data(reflector).putInt("phase", (int) ((EliteTraits.SHELL_CYCLE - g % EliteTraits.SHELL_CYCLE) % EliteTraits.SHELL_CYCLE));
                    reflected = new net.minecraft.world.entity.projectile.Arrow(sl(), p);
                    reflected.moveTo(reflector.getX(), reflector.getY() + 1, reflector.getZ() - 2.5, 0, 0);
                    reflected.setDeltaMovement(0, 0, 1.2);
                    sl().addFreshEntity(reflected);
                    var split = spawn(V, 10, 0, 0, bit(EliteMobs.SPLITTER));
                    hitMob(split, 1000);
                    var children = marked(new Vec3(home.x + 10, home.y, home.z), 2.5);
                    children.removeIf(x -> !EliteMobs.child(x));
                    if (children.size() != 2) bad.add("Splitter left " + children.size() + " copies, not 2");
                    else {
                        var c = children.get(0);
                        if (Math.abs(c.getMaxHealth() - 12f) > 0.1f) bad.add("a Splitter copy has " + c.getMaxHealth() + " max health, not 12");
                        if (Math.abs(c.getBbHeight() - V.getHeight() * 0.6f) > 0.05f) bad.add("a Splitter copy is " + c.getBbHeight() + " tall, not 60%");
                        if (EliteMobs.traits(c) != 0) bad.add("a Splitter copy has traits of its own");
                    }
                    var vol = spawn(V, 12, 4, 0, bit(EliteMobs.VOLATILE));
                    var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(sl());
                    golem.moveTo(home.x + 12, home.y, home.z + 5.5); golem.setNoAi(true); sl().addFreshEntity(golem);
                    hitMob(vol, 1000);
                    var c1 = spawn(V, 10, 8, 0, bit(EliteMobs.CURSED_LOOT)); chestBite = c1.position(); hitMob(c1, 1000);
                    var c2 = spawn(V, -10, 8, 0, bit(EliteMobs.CURSED_LOOT)); chestWait = c2.position(); hitMob(c2, 1000);
                    ghostFrom = spawn(V, 3, -3, 0, bit(EliteMobs.VENGEFUL)); hitMob(ghostFrom, 1000);
                    var r1 = spawn(V, -12, -8, 4, bit(EliteMobs.RIFT_BORN)); riftShut = r1.position(); hitMob(r1, 1000);
                    var r2 = spawn(V, 12, -8, 4, bit(EliteMobs.RIFT_BORN)); riftOpen = r2.position(); hitMob(r2, 1000);
                    twin0 = spawn(V, -3, -10, 4, bit(EliteMobs.MIRROR_TWIN));
                    if (!EliteMobs.data(twin0).hasUUID("tw")) bad.add("Mirror Twin made no shadow");
                    else {
                        shadowId = EliteMobs.data(twin0).getUUID("tw");
                        var sh = sl().getEntity(shadowId);
                        if (!(sh instanceof net.minecraft.world.entity.Mob sm) || !EliteMobs.shadow(sm)) bad.add("Mirror Twin's copy isn't a shadow");
                    }
                }
                if (sprinter != null && EliteTraits.testRun(sprinter) != null && EliteTraits.testRun(sprinter).dashTicks > 0) dashed = true;
                if (t == 7) {
                    var ghosts = sl().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(home, home).inflate(12), x -> EliteMobs.ghost(x));
                    if (ghosts.isEmpty()) bad.add("Vengeful left no ghost");
                }
                if (t == 9) {
                    if (anchored.position().subtract(anchorAt).horizontalDistance() > 0.5) bad.add("Anchored was pushed " + anchored.position().subtract(anchorAt).horizontalDistance() + " blocks");
                    long arrows = sl().getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, new AABB(home, home).inflate(30), a -> a.getOwner() == pillager).size();
                    if (arrows != 3) bad.add("Volley's archer loosed " + arrows + " arrows, not 3");
                    var chests = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.CursedChest.class, new AABB(chestBite, chestBite).inflate(2));
                    if (chests.isEmpty()) bad.add("Cursed Loot left no chest");
                    else { EliteTraits.openChest(chests.get(0), p); if (!chests.get(0).bit()) bad.add("a cursed chest opened at once didn't bite"); }
                    var rifts = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.EliteRift.class, new AABB(riftShut, riftShut).inflate(2));
                    if (rifts.isEmpty()) bad.add("Rift-Born left no rift");
                    else for (int k = 0; k < 4; k++) rifts.get(0).hurt(p.damageSources().playerAttack(p), 1);
                    if (!rifts.isEmpty() && rifts.get(0).isAlive()) bad.add("four hits didn't close the rift");
                    var tw = sl().getEntity(twin0.getUUID());
                    if (tw instanceof net.minecraft.world.entity.Mob m) { twinAt = m.position(); hitMob(m, 1000); }
                }
                if (t == 23) {   // blows and the chest's bite have knocked the player about: back onto the echo's spot
                    p.teleportTo(sl(), echoAt.x, echoAt.y, echoAt.z, 0, 0);
                    p.setDeltaMovement(Vec3.ZERO);
                }
                if (t == 12) {
                    if (reflected.getOwner() != reflector) bad.add("Reflector's shards didn't send the arrow back");
                }
                if (t == 40) {
                    if (EliteTraits.testEchoHits == 0) bad.add("Echo Strike's second blow never landed");
                    if (EliteTraits.testWindup(over) != 0 || EliteTraits.testRun(over).hits != 0) bad.add("Overcharged never slammed");
                    if (EliteTraits.testBurstHits == 0) bad.add("Volatile's ring never burst");
                    var mod = hunter.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(UUID.fromString("e1173000-0000-4000-8000-000000000011"));
                    if (mod == null || Math.abs(mod.getAmount() - 0.6) > 0.01) bad.add("Hunter 19 blocks off isn't 60% faster (" + (mod == null ? "none" : mod.getAmount()) + ")");
                    var ghosts = sl().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(home, home).inflate(20), x -> EliteMobs.ghost(x));
                    if (!ghosts.isEmpty()) bad.add("the Vengeful ghost was still about after 34 ticks");
                }
                if (t == 70) {
                    if (EliteTraits.testOrbs == 0) bad.add("Seeker sent no orb");
                    if (EliteTraits.testDaggers == 0) bad.add("Volley's melee elite threw no dagger");
                    var chests = sl().getEntitiesOfClass(com.ironspellgrimoire.entity.CursedChest.class, new AABB(chestWait, chestWait).inflate(2));
                    if (chests.isEmpty()) bad.add("the second cursed chest is gone");
                    else { EliteTraits.openChest(chests.get(0), p); if (!chests.get(0).opened() || chests.get(0).bit()) bad.add("a cursed chest left 3 s still bit"); }
                }
                if (t == 112) {
                    var back = marked(twinAt, 3);
                    back.removeIf(x -> !EliteMobs.has(x, EliteMobs.MIRROR_TWIN));
                    if (back.isEmpty()) bad.add("the fallen Mirror Twin didn't rise while its shadow stood");
                    var news = marked(riftOpen, 4);
                    news.removeIf(x -> !EliteMobs.elite(x));
                    if (news.size() != 3) bad.add("an unclosed rift let out " + news.size() + " elites, not 3");
                    for (var x : news) if (EliteMobs.champion(x)) bad.add("a rift let out a champion");
                    if (marked(riftShut, 4).stream().anyMatch(EliteMobs::elite)) bad.add("a closed rift still let elites out");
                    if (!dashed) bad.add("Sprinter never dashed");
                    // both twins together: neither rises
                    for (var x : back) hitMob(x, 1000);
                    var sh = sl().getEntity(shadowId);
                    if (sh instanceof net.minecraft.world.entity.Mob m) hitMob(m, 1000);
                }
                if (t == 220) {
                    if (marked(twinAt, 6).stream().anyMatch(x -> EliteMobs.data(x).hasUUID("tw"))) bad.add("a twin rose though both fell together");
                    clearArea();
                    ensureDummy();
                    String ch = changes(before);
                    if (!ch.isEmpty()) bad.add("changed the world: " + ch);
                    if (bad.isEmpty()) pass(name, "threat, eligibility, rolls, ranks, all 20 traits");
                    else fail(name, String.join("; ", bad));
                    EliteTraits.clearShots();
                    return true;
                }
            } catch (Throwable x) { fail(name, "threw " + x + " at tick " + t); clearArea(); return true; }
            return false;
        }
    }

    static final class PathTest extends Test {
        public PathTest() { super("blood: evolution paths"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{BloodFx.class, BloodPaths.class}; }
        public final String[] spells = {"crimson_edge", "hemorrhage", "sanguine_volley", "transfusion", "blood_pact", "red_tide", "thorned_veins", "crimson_bulwark", "exsanguinate"};
        public BlockState[] before; public final java.util.List<String> bad = new java.util.ArrayList<>();
        public float dealt;
        @Override public void start() {
            cancelCast(); clearArea(); resetPlayer(true); ensureDummy();
            ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.BLOOD_GRIMOIRE.get());
            CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
            book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            Moves.ends(p, BloodFx.MODE);
            BloodFx.setGauge(p, 0);
            before = snapshot();
        }
        public float last = -1;
        @Override public boolean tick(int t) {
            p.setHealth(p.getMaxHealth());
            if (t % 22 == 1) {
                int i = t / 22;
                if (i < spells.length * 2) {
                    String sp = spells[i % spells.length];
                    BloodPaths.choose(p, sp, i < spells.length ? 1 : 2);
                    if (BloodPaths.path(p, sp) != (i < spells.length ? 1 : 2)) bad.add(sp + ": the path didn't take");
                    if (dummy != null && last > 0) dealt += last - dummy.getHealth();   // what the last cast did, all of it
                    ensureDummy();
                    p.teleportTo(sl(), home.x, home.y, home.z, 0f, 0f);
                    last = dummy.getHealth();
                    try {
                        switch (sp) {
                            case "crimson_edge" -> BloodFx.crimsonEdge(p, 10f);
                            case "hemorrhage" -> BloodFx.hemorrhage(p, 10f);
                            case "sanguine_volley" -> BloodFx.sanguineVolley(p, 10f);
                            case "transfusion" -> BloodFx.transfusion(p, 10f);
                            case "blood_pact" -> BloodFx.bloodPact(p, 10f);
                            case "red_tide" -> BloodFx.redTide(p, 10f);
                            case "thorned_veins" -> BloodFx.thornedVeins(p, 10f);
                            case "crimson_bulwark" -> BloodFx.crimsonBulwark(p, 10f);
                            default -> BloodFx.exsanguinate(p, 10f);
                        }
                    } catch (Throwable x) { bad.add(sp + " (path " + (i < spells.length ? 1 : 2) + ") threw " + x); }
                }
            }
            if (t < spells.length * 2 * 22 + 30) return false;
            if (dummy != null && last > 0) dealt += last - dummy.getHealth();
            if (dealt <= 0) bad.add("no path did any damage");
            String ch = changes(before);
            if (!ch.isEmpty()) bad.add("changed the world: " + ch);
            if (BloodFx.gauge(p) <= 0) bad.add("the Blood Gauge never filled");
            if (bad.isEmpty()) pass(name, String.format("18 casts, %.0f damage, gauge %.0f", dealt, BloodFx.gauge(p)));
            else fail(name, String.join("; ", bad));
            BloodFx.setGauge(p, 0);
            return true;
        }
    }

    /** Ordinary mobs give 3/4 mastery; bosses and mages don't count as ordinary. */
    public static final class CommonMobXpTest extends Test {
        public CommonMobXpTest() { super("mastery: ordinary mobs give 3/4"); }
        @Override public Class<?>[] roots() { return new Class<?>[]{GrimoireMastery.class}; }
        @Override public void start() { cancelCast(); clearArea(); }
        @Override public boolean tick(int t) {
            List<String> bad = new ArrayList<>();
            var husk = EntityType.HUSK.create(sl());
            var maw = com.ironspellgrimoire.registry.AddonEntities.STARLESS_MAW.get().create(sl());
            if (!GrimoireMastery.common(husk)) bad.add("a husk isn't ordinary");
            if (GrimoireMastery.common(maw)) bad.add("a boss counted as ordinary");
            if (Math.abs(GrimoireMastery.COMMON_MOB_XP - 0.75f) > 1e-6) bad.add("ordinary mobs should give 0.75 (" + GrimoireMastery.COMMON_MOB_XP + ")");
            if (bad.isEmpty()) pass(name, "husk x0.75, bosses and mages full");
            else fail(name, String.join("; ", bad));
            return true;
        }
    }
}
