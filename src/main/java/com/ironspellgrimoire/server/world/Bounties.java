package com.ironspellgrimoire.server.world;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Wanted Posters: bounties on the bosses, run like a quest.
 * <ul>
 *   <li><b>Getting one:</b> right-click a Poster Board. If you have no bounty and your last one ended over a day ago, the bell
 *       hands you a Wanted Poster: a boss, where it was sighted (400-900 blocks away), one or two modifiers, and three
 *       days to find it.</li>
 *   <li><b>Finding it:</b> the quest tracker and the compass bar at the top of the screen lead you there
 *       (client/BountyHud); within a few hundred blocks a pillar of red light marks the spot. When you get close, the
 *       boss is there.</li>
 *   <li><b>Modifiers:</b> Enraged (faster, hits harder), Armoured (heavy armour), Escorted (Hooded Mages with him),
 *       Wounded (starts at 70% health, but the reward is smaller).</li>
 *   <li><b>Reward:</b> merit stars, emeralds, mastery XP for your grimoire, sometimes a Runed Spine or Warding Glyph, and the poster
 *       comes back stamped SUBJUGATED with your name on it. Miss the deadline and the poster burns up - nothing else.</li>
 * </ul>
 * One bounty at a time, kept on the player (persistent data), so it survives logging out.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class Bounties {
    private Bounties() {}

    public static final String[] BOSSES = {"zenon", "beast_of_despair", "rhya", "licht", "revenant", "curse_witch", "unbound", "ironbound_twins"};
    public static final String[] NAMES = {"The Ossuarch", "The Beast of Despair", "Rhya the Disloyal", "Licht", "The Revenant", "The Curse Witch", "???", "The Ironbound Twins"};
    /** Merit gates: two modifiers on a poster from 20 stars; the secret "???" poster can turn up from 50. */
    public static final int TWO_MODS_AT = 20, SECRET_AT = 50, SECRET = 6;
    public static final int ENRAGED = 1, ARMOURED = 2, ESCORTED = 4, WOUNDED = 8;
    public static final String[] MOD_NAMES = {"Enraged", "Armoured", "Escorted", "Wounded"};
    public static final int STATE_HUNT = 0, STATE_FOUND = 1, STATE_DONE = 2, STATE_EXPIRED = 3;
    private static final String TAG = "isg_bounty", NEXT = "isg_bounty_next", STARS = "isg_merit_stars";
    private static final long DAY = 24000, LIMIT = 3 * DAY;
    private static final UUID ENRAGE = UUID.fromString("b0a7e000-0000-4000-8000-0000000000c1");
    private static final UUID ARMOR = UUID.fromString("b0a7e000-0000-4000-8000-0000000000c2");

    // ================================================================== the bounty itself
    private static CompoundTag bounty(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompound(TAG);
        return t.isEmpty() ? null : t;
    }

    public static int stars(ServerPlayer p) { return p.getPersistentData().getInt(STARS); }
    /** Whether this player is still hunting this bounty. */
    public static boolean active(ServerPlayer p, int id) { CompoundTag b = bounty(p); return b != null && b.getInt("Id") == id && b.getInt("State") < STATE_DONE; }

    public static void addStars(ServerPlayer p, int n) { p.getPersistentData().putInt(STARS, stars(p) + n); sync(p); }

    /** A new bounty for {@code p}, sighted somewhere 400-900 blocks from {@code from}. */
    public static CompoundTag create(ServerPlayer p, Vec3 from, int boss) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(400, 900);
        int mods = 1 << r.nextInt(4);
        if (stars(p) >= TWO_MODS_AT && r.nextInt(3) == 0) mods |= 1 << r.nextInt(4);   // two modifiers: only for hunters with 20 stars
        if (boss == SECRET) mods = ENRAGED | ARMOURED;
        if ((mods & WOUNDED) != 0 && (mods & ~WOUNDED) != 0 && r.nextBoolean()) mods &= ~WOUNDED;
        CompoundTag t = new CompoundTag();
        t.putInt("Id", r.nextInt(1, Integer.MAX_VALUE));
        t.putInt("Boss", boss);
        t.putInt("Mods", mods);
        t.putInt("X", (int) (from.x + Math.cos(a) * d));
        t.putInt("Z", (int) (from.z + Math.sin(a) * d));
        t.putString("Dim", p.level().dimension().location().toString());
        t.putLong("Deadline", p.level().getGameTime() + LIMIT);
        t.putInt("State", STATE_HUNT);
        if (boss < BossLadder.BOSSES && BossLadder.hardenedNext(p, boss)) t.putBoolean("Hardened", true);
        p.getPersistentData().put(TAG, t);
        return t;
    }

    public static MutableComponent modsText(int mods) {
        MutableComponent c = Component.empty();
        boolean first = true;
        for (int i = 0; i < MOD_NAMES.length; i++) {
            if ((mods & (1 << i)) == 0) continue;
            if (!first) c.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            c.append(Component.literal(MOD_NAMES[i]).withStyle(i == 3 ? ChatFormatting.GREEN : ChatFormatting.RED));
            first = false;
        }
        return c;
    }

    public static String direction(double dx, double dz) {
        String[] dirs = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        double ang = Math.toDegrees(Math.atan2(-dx, dz));   // Minecraft yaw: 0 = south
        int i = (int) Math.floorMod(Math.round(ang / 45.0), 8);
        return dirs[i];
    }

    /** The poster for a bounty: everything about it is written on the item. */
    public static ItemStack poster(CompoundTag b) {
        ItemStack s = new ItemStack(AddonItemRegistry.WANTED_POSTER.get());
        s.getOrCreateTag().put("Bounty", b.copy());
        return s;
    }

    // ================================================================== client sync (FxPacket shape 67 -> client/BountyHud)
    public static void sync(ServerPlayer p) {
        CompoundTag b = bounty(p);
        FxPacket k = new FxPacket();
        k.shape = 67;
        if (b != null) {
            k.id = b.getInt("Id");
            k.sweep = b.getInt("Boss") + 1;
            k.h = b.getInt("Mods");
            k.a0 = b.getInt("State");
            k.c = new Vec3(b.getInt("X"), 0, b.getInt("Z"));
            k.life = (int) Math.max(0, b.getLong("Deadline") - p.level().getGameTime());
            k.a1 = stars(p);
        } else k.a1 = stars(p);
        if (p.connection != null) AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
    }

    // ================================================================== ringing a bell
    /** Right-clicking a Poster Board: a new poster, if you have no bounty and the board has one for you. */
    public static void fromBoard(ServerPlayer p, net.minecraft.core.BlockPos pos) {
        long now = p.level().getGameTime();
        CompoundTag b = bounty(p);
        if (b != null) {
            p.displayClientMessage(Component.literal("You're already hunting " + NAMES[Math.min(NAMES.length - 1, b.getInt("Boss"))] + ". (Sneak and right-click your poster twice to tear it up.)").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        long next = p.getPersistentData().getLong(NEXT);
        if (now < next) {
            long h = (next - now) / 1000;
            p.displayClientMessage(Component.literal("No new posters yet - come back in about " + Math.max(1, h) + " h.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean secret = stars(p) >= SECRET_AT && BossLadder.tier(p) >= 3 && r.nextInt(5) == 0;   // 50 stars and tier III: now and then, a poster with no name on it
        java.util.List<Integer> open = allowedBosses(p);
        give(p, Vec3.atCenterOf(pos), secret ? SECRET : open.get(r.nextInt(open.size())));
    }

    /** Tearing up your poster: the bounty is dropped, with no penalty, and the board has a new one sooner. */
    public static void cancel(ServerPlayer p) {
        CompoundTag b = bounty(p);
        if (b == null) return;
        ServerLevel sl = p.serverLevel();
        if (b.hasUUID("BossUUID")) {
            Entity m = sl.getEntity(b.getUUID("BossUUID"));
            if (m != null) { FxSend.ring(sl, 18, m.position().add(0, 1, 0), 2f, 0.3f, 0.1f, 12); m.discard(); }
        }
        if (b.contains("Lair")) Rifts.closeLair(p.server, b.getInt("Lair"));
        BossLadder.streakLost(p);
        Boards.log(p, Boards.BOUNTY, Boards.GAVE_UP, b.getInt("Boss") == SECRET ? "Licht, the Unbound" : NAMES[Math.min(NAMES.length - 1, b.getInt("Boss"))], 0);
        removePoster(p, b.getInt("Id"));
        p.getPersistentData().remove(TAG);
        p.getPersistentData().putLong(NEXT, sl.getGameTime() + DAY / 4);
        sl.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.6f);
        p.displayClientMessage(Component.literal("You tore up the poster for " + NAMES[Math.min(NAMES.length - 1, b.getInt("Boss"))] + ".").withStyle(ChatFormatting.GRAY), true);
        FxPacket k = new FxPacket();
        k.shape = 67; k.a1 = stars(p);
        AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
    }

    public static void give(ServerPlayer p, Vec3 from, int boss) { deliver(p, create(p, from, boss)); }

    /** A poster chosen from the board (server/Boards): exactly the bounty it showed. */
    public static void takeOffer(ServerPlayer p, CompoundTag o) {
        int boss = o.getInt("Boss");
        CompoundTag b = create(p, Vec3.ZERO, boss);
        b.putInt("Mods", o.getInt("Mods")); b.putInt("X", o.getInt("X")); b.putInt("Z", o.getInt("Z"));
        p.getPersistentData().put(TAG, b);
        deliver(p, b);
    }

    /** The named bosses this player's tier allows on a poster (BossLadder). */
    public static java.util.List<Integer> allowedBosses(ServerPlayer p) {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        for (int i = 0; i < BOSSES.length; i++) if (i != SECRET && BossLadder.allowed(p, i)) l.add(i);
        return l;
    }

    public static boolean hunting(ServerPlayer p) { return bounty(p) != null; }
    public static String huntingName(ServerPlayer p) { CompoundTag b = bounty(p); return b == null ? "" : NAMES[Math.min(NAMES.length - 1, b.getInt("Boss"))]; }
    public static long nextAt(ServerPlayer p) { return p.getPersistentData().getLong(NEXT); }
    /** Merit stars a bounty with these modifiers pays. */
    public static int starsFor(int boss, int mods) { int hard = Integer.bitCount(mods & ~WOUNDED); return 3 + hard * 2 - ((mods & WOUNDED) != 0 ? 1 : 0) + (boss == SECRET ? 15 : 0); }
    /** Modifiers for a new poster (as {@link #create} rolls them). */
    public static int rollMods(ServerPlayer p, int boss) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int mods = 1 << r.nextInt(4);
        if (stars(p) >= TWO_MODS_AT && r.nextInt(3) == 0) mods |= 1 << r.nextInt(4);
        if (boss == SECRET) mods = ENRAGED | ARMOURED;
        if ((mods & WOUNDED) != 0 && (mods & ~WOUNDED) != 0 && r.nextBoolean()) mods &= ~WOUNDED;
        return mods;
    }

    private static void deliver(ServerPlayer p, CompoundTag b) {
        int boss = b.getInt("Boss");
        ItemStack poster = poster(b);
        if (!p.getInventory().add(poster)) p.drop(poster, false);
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
        sl.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1f, 1f);
        double dx = b.getInt("X") - p.getX(), dz = b.getInt("Z") - p.getZ();
        p.sendSystemMessage(Component.literal("WANTED: ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(NAMES[boss]).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("  (").withStyle(ChatFormatting.GRAY)).append(modsText(b.getInt("Mods"))).append(Component.literal(")").withStyle(ChatFormatting.GRAY)));
        p.sendSystemMessage(Component.literal("Last sighted about " + (int) Math.hypot(dx, dz) + " blocks " + direction(dx, dz)
                + ". Three days to bring them down - the tracker at the top right shows the way.").withStyle(ChatFormatting.GRAY));
        sync(p);
    }

    // ================================================================== the hunt
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        CompoundTag b = bounty(p);
        if (b == null) return;
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        int state = b.getInt("State");
        if (state == STATE_DONE || state == STATE_EXPIRED) return;
        if (now > b.getLong("Deadline")) { expire(p, b); return; }
        if (state == STATE_HUNT && sl.dimension().location().toString().equals(b.getString("Dim"))) {
            double dx = b.getInt("X") + 0.5 - p.getX(), dz = b.getInt("Z") + 0.5 - p.getZ();
            if (dx * dx + dz * dz < 40 * 40) lair(p, sl, b);
        }
        if (state == STATE_FOUND && b.contains("Lair") && !Rifts.lairOpen(p.server, b.getInt("Lair"))) {   // the lair is gone, the boss still out there: it opens again
            b.remove("Lair");
            b.putInt("State", STATE_HUNT);
        }
        if (p.tickCount % 200 == 0) sync(p);
    }

    /** The sighting reached: the boss's lair opens there - a rift of its own, the fight inside it (Rifts, room LAIR). */
    private static void lair(ServerPlayer p, ServerLevel sl, CompoundTag b) {
        int x = b.getInt("X"), z = b.getInt("Z");
        int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int boss = b.getInt("Boss");
        int id = Rifts.openLair(p, new Vec3(x + 0.5, y, z + 0.5), b);
        b.putInt("State", STATE_FOUND);
        b.putInt("Lair", id);
        sl.playSound(null, BlockPos.containing(x, y, z), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 0.8f);
        p.displayClientMessage(Component.literal("You found " + (boss == SECRET ? "Licht, the Unbound" : NAMES[boss]) + "'s lair - step into the rift.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        sync(p);
    }

    /** The boss itself, at {@code at} (in its lair): owner may be offline - the bounty's own tag says who it belongs to. */
    public static Mob spawnBoss(ServerLevel sl, Vec3 at, CompoundTag b, java.util.UUID ownerId) {
        int boss = b.getInt("Boss"), mods = b.getInt("Mods");
        boolean hard = b.getBoolean("Hardened");
        EntityType<? extends Mob> type = switch (boss) {
            case 0 -> AddonEntities.ZENON.get();
            case 1 -> AddonEntities.BEAST_OF_DESPAIR.get();
            case 2 -> AddonEntities.RHYA.get();
            case 3 -> AddonEntities.LICHT.get();
            case 4 -> AddonEntities.REVENANT.get();
            case 5 -> AddonEntities.CURSE_WITCH.get();
            case 7 -> AddonEntities.TWIN_HALDRIC.get();
            default -> AddonEntities.LICHT.get();   // ??? - Licht, unbound
        };
        Mob m = type.create(sl);
        if (m == null) return null;
        m.moveTo(at.x, at.y, at.z, 180f, 0);
        m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null, null);
        m.getPersistentData().putUUID("isg_bounty_owner", ownerId);
        m.getPersistentData().putInt("isg_bounty_mods", mods);
        m.getPersistentData().putInt("isg_bounty_id", b.getInt("Id"));
        if ((mods & ENRAGED) != 0) {
            AttributeInstance sp = m.getAttribute(Attributes.MOVEMENT_SPEED);
            if (sp != null && sp.getModifier(ENRAGE) == null) sp.addPermanentModifier(new AttributeModifier(ENRAGE, "Bounty: enraged", 0.3, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if ((mods & ARMOURED) != 0) {
            AttributeInstance ar = m.getAttribute(Attributes.ARMOR);
            if (ar != null && ar.getModifier(ARMOR) == null) ar.addPermanentModifier(new AttributeModifier(ARMOR, "Bounty: armoured", 10, AttributeModifier.Operation.ADDITION));
        }
        if (boss == SECRET) unbind(m);
        // its modifiers written on its boss bar, so they can be seen in the fight
        Component bar = Component.literal((hard ? "Hardened " : "") + (boss == SECRET ? "Licht, the Unbound" : NAMES[boss])).append(Component.literal("  [").withStyle(ChatFormatting.GRAY))
                .append(modsText(mods)).append(Component.literal("]").withStyle(ChatFormatting.GRAY));
        if (m instanceof com.ironspellgrimoire.entity.AddonBoss ab) ab.setBarName(bar);
        else if (m instanceof com.ironspellgrimoire.entity.Zenon zn) zn.setBarName(bar);
        else if (m instanceof com.ironspellgrimoire.entity.BeastOfDespair bd) bd.setBarName(bar);
        else if (m instanceof com.ironspellgrimoire.entity.Rhya rh) rh.setBarName(bar);
        sl.addFreshEntity(m);
        ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(ownerId);
        BossRules.setup(m, owner, boss, hard);
        if ((mods & WOUNDED) != 0) m.setHealth(m.getMaxHealth() * 0.7f);
        java.util.List<Mob> escort = new java.util.ArrayList<>();
        if ((mods & ESCORTED) != 0) {
            for (int i = 0; i < 3; i++) {
                Mob g = AddonEntities.MAGE.get().create(sl);
                if (g == null) continue;
                double a = i * Math.PI * 2 / 3;
                g.moveTo(at.x + Math.cos(a) * 4, at.y, at.z + Math.sin(a) * 4, 0, 0);
                g.finalizeSpawn(sl, sl.getCurrentDifficultyAt(g.blockPosition()), MobSpawnType.EVENT, null, null);
                g.setPersistenceRequired();
                sl.addFreshEntity(g);
                escort.add(g);
            }
        }
        if (owner != null) {
            CompoundTag live = bounty(owner);
            if (live != null && live.getInt("Id") == b.getInt("Id")) live.putUUID("BossUUID", m.getUUID());
        }
        FxSend.ring(sl, 18, at.add(0, 0.1, 0), 0.5f, 8f, 0.2f, 16);
        FxSend.shake(sl, at, 0.6f, 12, 40);
        sl.playSound(null, m.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 1f);
        if (m instanceof com.ironspellgrimoire.entity.IronboundTwin h) {   // the Twins: Oswin, chained to his brother
            com.ironspellgrimoire.entity.IronboundTwin o = AddonEntities.TWIN_OSWIN.get().create(sl);
            if (o != null) {
                o.moveTo(at.x + 3, at.y, at.z, 180f, 0);
                o.partner = h.getUUID(); h.partner = o.getUUID();
                o.setPersistenceRequired();
                o.setBarName(bar);
                sl.addFreshEntity(o);
                escort.add(o);
            }
        }
        lastEscort = escort;
        return m;
    }
    public static java.util.List<Mob> lastEscort = java.util.List.of();

    private static final UUID UNBOUND_HP = UUID.fromString("b0a7e000-0000-4000-8000-0000000000c3");

    /** The secret poster's target: Licht with nothing held back - more health, harder hits, faster moves. */
    private static void unbind(Mob m) {
        m.getPersistentData().putBoolean("isg_unbound", true);
        AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(UNBOUND_HP) == null) hp.addPermanentModifier(new AttributeModifier(UNBOUND_HP, "Unbound", 0.6, AttributeModifier.Operation.MULTIPLY_TOTAL));
        m.setHealth(m.getMaxHealth());
        if (m instanceof com.ironspellgrimoire.entity.AddonBoss ab) ab.setBarName(Component.literal("Licht, the Unbound").withStyle(ChatFormatting.GOLD));
    }

    public static boolean unbound(Entity e) { return e.getPersistentData().getBoolean("isg_unbound"); }

    /** Bosses on a poster hit harder when Enraged, and the unbound one harder still. */
    public static float damageMult(Entity boss) {
        float k = (boss.getPersistentData().getInt("isg_bounty_mods") & ENRAGED) != 0 ? 1.3f : 1f;
        if (boss.getPersistentData().getBoolean("isg_raid_leader")) return k * 1.7f;   // Licht leading an Elf Raid
        return unbound(boss) ? k * 1.4f : k;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity m = e.getEntity();
        if (m.level().isClientSide || !m.getPersistentData().hasUUID("isg_bounty_owner")) return;
        var server = m.level().getServer();
        if (server == null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(m.getPersistentData().getUUID("isg_bounty_owner"));
        if (p == null) return;
        CompoundTag b = bounty(p);
        if (b == null || b.getInt("Id") != m.getPersistentData().getInt("isg_bounty_id")) return;
        complete(p, b);
    }

    private static void complete(ServerPlayer p, CompoundTag b) {
        Adv.grant(p, "subjugated");
        int mods = b.getInt("Mods"), boss = b.getInt("Boss");
        int hard = Integer.bitCount(mods & ~WOUNDED);
        boolean wounded = (mods & WOUNDED) != 0;
        boolean hardened = b.getBoolean("Hardened");
        float mult = BossLadder.streakUp(p) * (hardened ? 2f : 1f) * (BloodMoon.on(p.server) ? 2f : 1f);
        int stars = Math.round((3 + hard * 2 - (wounded ? 1 : 0) + (boss == SECRET ? 15 : 0)) * mult) + GrimoireUpgrades.bonusStars(p);
        p.getPersistentData().putInt(STARS, stars(p) + stars);
        ItemStack trophy = poster(b);
        CompoundTag pt = trophy.getOrCreateTag().getCompound("Bounty");
        pt.putInt("State", STATE_DONE);
        pt.putString("Hunter", p.getGameProfile().getName());
        trophy.getOrCreateTag().put("Bounty", pt);
        removePoster(p, b.getInt("Id"));
        giveItem(p, trophy);
        giveItem(p, new ItemStack(Items.EMERALD, (8 + hard * 6 - (wounded ? 3 : 0)) * (hardened ? 2 : 1)));
        if (ThreadLocalRandom.current().nextInt(3) == 0 || hard >= 2)
            giveItem(p, new ItemStack((ThreadLocalRandom.current().nextBoolean() ? AddonItemRegistry.RUNED_SPINE : AddonItemRegistry.WARDING_GLYPH).get()));   // (Devil Shards come only from Zenon)
        if (boss == SECRET) {   // the secret poster: a relic as well
            var relics = AddonItemRegistry.RELICS;
            giveItem(p, new ItemStack(relics.get(ThreadLocalRandom.current().nextInt(relics.size())).get()));
        }
        GrimoireMastery.bountyXp(p, (600 + hard * 300) * (hardened ? 2 : 1));
        Boards.log(p, Boards.BOUNTY, Boards.DONE, boss == SECRET ? "Licht, the Unbound" : NAMES[boss], stars);
        p.getPersistentData().remove(TAG);
        p.getPersistentData().putLong(NEXT, p.level().getGameTime() + DAY);
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.literal("SUBJUGATED: ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                .append(Component.literal(boss == SECRET ? "Licht, the Unbound" : NAMES[boss]).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("  +" + stars + " merit stars (" + stars(p) + " total)").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(BossLadder.streak(p) > 1 ? "  streak " + BossLadder.streak(p) : "").withStyle(ChatFormatting.GOLD)));
        FxPacket k = new FxPacket();   // the tracker shows "Subjugated" for a moment, then clears
        k.shape = 67; k.id = b.getInt("Id"); k.sweep = boss + 1; k.h = mods; k.a0 = STATE_DONE; k.a1 = stars(p); k.life = 0;
        k.c = new Vec3(b.getInt("X"), 0, b.getInt("Z"));
        AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
    }

    private static void expire(ServerPlayer p, CompoundTag b) {
        ServerLevel sl = p.serverLevel();
        Boards.log(p, Boards.BOUNTY, Boards.EXPIRED, b.getInt("Boss") == SECRET ? "Licht, the Unbound" : NAMES[Math.min(NAMES.length - 1, b.getInt("Boss"))], 0);
        if (b.hasUUID("BossUUID")) {   // he moves on
            Entity m = sl.getEntity(b.getUUID("BossUUID"));
            if (m != null) {
                FxSend.ring(sl, 18, m.position().add(0, 1, 0), 2f, 0.3f, 0.1f, 12);
                m.discard();
            }
        }
        if (b.contains("Lair")) Rifts.closeLair(p.server, b.getInt("Lair"));
        BossLadder.streakLost(p);
        removePoster(p, b.getInt("Id"));
        p.getPersistentData().remove(TAG);
        p.getPersistentData().putLong(NEXT, sl.getGameTime() + DAY / 2);
        p.sendSystemMessage(Component.literal("The poster for " + NAMES[b.getInt("Boss")] + " crumbles to ash - the trail has gone cold.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        sl.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1f);
        FxPacket k = new FxPacket();
        k.shape = 67; k.id = b.getInt("Id"); k.sweep = b.getInt("Boss") + 1; k.a0 = STATE_EXPIRED; k.a1 = stars(p);
        AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
    }

    /** The active poster burns up (or is replaced by its stamped trophy). */
    private static void removePoster(ServerPlayer p, int id) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(AddonItemRegistry.WANTED_POSTER.get()) && s.hasTag() && s.getTag().getCompound("Bounty").getInt("Id") == id
                    && s.getTag().getCompound("Bounty").getInt("State") < STATE_DONE) inv.setItem(i, ItemStack.EMPTY);
        }
    }

    private static void giveItem(ServerPlayer p, ItemStack s) { if (!p.getInventory().add(s)) p.drop(s, false); }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }

    @SubscribeEvent
    public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }

    // ================================================================== /bounty (testing and admin)
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("bounty").requires(s -> s.hasPermission(2))
                .then(Commands.literal("new").then(Commands.argument("boss", IntegerArgumentType.integer(0, 6)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getPersistentData().remove(TAG);
                    give(p, p.position(), IntegerArgumentType.getInteger(c, "boss"));
                    return 1;
                })))
                .then(Commands.literal("near").executes(c -> {   // move the sighting next to you (testing)
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    CompoundTag b = bounty(p);
                    if (b == null) return 0;
                    b.putInt("X", (int) p.getX() + 60);
                    b.putInt("Z", (int) p.getZ());
                    sync(p);
                    return 1;
                }))
                .then(Commands.literal("clear").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getPersistentData().remove(TAG);
                    p.getPersistentData().remove(NEXT);
                    FxPacket k = new FxPacket();
                    k.shape = 67; k.a1 = stars(p);
                    AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
                    return 1;
                })));
    }
}
