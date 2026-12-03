package com.ironspellgrimoire.server.rift;

import com.ironspellgrimoire.server.fx.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import static com.ironspellgrimoire.server.rift.Rifts.*;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Split out of Rifts (same code, own file): building it (in the Rift dimension only), the shape of a room. */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class RiftBuilder {
    private RiftBuilder() {}

    // ================================================================== building it (in the Rift dimension only)
    public static void set(ServerLevel sl, int x, int y, int z, BlockState s) { sl.setBlock(new BlockPos(x, y, z), s, 2); }

    /** A hanging soul lantern that can't lose its hold: chain from it straight up to the first solid block (or 16 up). */
    public static void hang(ServerLevel sl, int x, int y, int z) {
        for (int dy = 1; dy <= 16; dy++) {
            BlockPos at = new BlockPos(x, y + dy, z);
            BlockState here = sl.getBlockState(at);
            if (!here.isAir() && !here.is(Blocks.CHAIN)) break;
            set(sl, x, y + dy, z, st(Blocks.CHAIN));
        }
        set(sl, x, y, z, st(Blocks.SOUL_LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
    }

    /**
     * Building a rift is spread over ticks (1.135.0: the rooms are far bigger): the entrance goes up at once, the rest a
     * slice at a time within a small budget each tick. Whichever room someone stands in is finished first
     * (Rifts.run), so nobody ever walks into a half-built room.
     */
    public static final int SLICES = 7, STEPS = SLICES + 4;
    private static final List<Object[]> QUEUE = new ArrayList<>();   // {ServerLevel, Rift}
    private static final long BUDGET_NS = 18_000_000L;

    public static void build(ServerLevel sl, Rift r) {
        if (r.built) return;
        for (Object[] j : QUEUE) if (j[1] == r) return;
        finish(sl, r, r.rooms.get(0));
        QUEUE.add(new Object[]{sl, r});
    }

    /** Every step of one room that isn't done yet, now. */
    public static void finish(ServerLevel sl, Rift r, Room room) {
        while (room.stage < STEPS) step(sl, r, room);
    }

    /** One step of a room: a slice of its shell, then its fittings, its kind's dressing, its walls' tears and law, its bridges. */
    public static void step(ServerLevel sl, Rift r, Room room) {
        Vec3 c = r.centre(room);
        int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int s = room.stage++;
        if (s < SLICES) {
            int from = -HALF + s * 7, to = Math.min(HALF, from + 6);
            for (int dx = from; dx <= to; dx++) for (int dz = -HALF; dz <= HALF; dz++) column(sl, cx, cz, dx, dz, rnd);
            return;
        }
        int keep = r.rules;
        if (r.exam) r.rules = FLOOR_LAWS[Math.min(r.rooms.indexOf(room), FLOOR_LAWS.length - 1)];   // each exam floor shows its own law
        switch (s - SLICES) {
            case 0 -> fittings(sl, cx, cz, rnd);
            case 1 -> features(sl, r, room, cx, cz, rnd);
            case 2 -> decorate(sl, r, room, cx, cz, rnd);
            default -> bridges(sl, room, cx, cz, rnd);
        }
        r.rules = keep;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || QUEUE.isEmpty()) return;
        long until = System.nanoTime() + BUDGET_NS;
        while (!QUEUE.isEmpty() && System.nanoTime() < until) {
            Object[] j = QUEUE.get(0);
            ServerLevel sl = (ServerLevel) j[0];
            Rift r = (Rift) j[1];
            if (r.closed || r.built) { QUEUE.remove(0); continue; }
            Room next = null;
            for (Room room : r.rooms) if (room.stage < STEPS) { next = room; break; }
            if (next != null) { step(sl, r, next); continue; }
            islands(sl, r, ThreadLocalRandom.current());
            r.built = true;
            data(sl.getServer()).setDirty();
            QUEUE.remove(0);
        }
    }

    // ------------------------------------------------------------------ the shape of a room
    public static BlockState st(net.minecraft.world.level.block.Block b) { return b.defaultBlockState(); }

    /** The room's scale against the first, smaller rifts (HALF was 8): every distance in a room is drawn times this. */
    public static final double K = HALF / 8.0;
    public static int k(double v) { return (int) Math.round(v * K); }
    /** The diagonal walls cut the corners off: |dx| + |dz| at or past this is wall. */
    public static final int DIAG = k(13);
    /** The balcony's floor (blocks above the room's floor - 1); it runs three wide round every wall. */
    public static final int BAL = 7;

    /** How far (in from the wall) a spot in the room is: 1 = against the wall. Diagonals count |dx|+|dz|. */
    public static int wallDist(int ax, int az) { return Math.min(Math.min(HALF - ax, HALF - az), DIAG - (ax + az)); }

    /**
     * One column of a room. A room is an octagon: its corners walled off on the diagonal, the ceiling stepping up into
     * a vault ribbed with basalt along its spokes. A balcony runs three wide round every wall seven blocks up, railed,
     * held on basalt buttresses with arches between them; the floor is laid in rings and spokes, and past the fighting
     * ring it rises a half step onto a terrace (open on the four aisles to the doors). Under it hangs a jagged spur of
     * rock trailing roots and chains, so each room is a broken island floating in the rift.
     */
    public static void column(ServerLevel sl, int cx, int cz, int dx, int dz, ThreadLocalRandom rnd) {
        BlockState wall = st(Blocks.POLISHED_BLACKSTONE_BRICKS), crack = st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), air = st(Blocks.AIR);
        BlockState light = st(Blocks.SHROOMLIGHT), basalt = st(Blocks.POLISHED_BASALT);
        int ax = Math.abs(dx), az = Math.abs(dz);
        double rr = Math.sqrt(dx * dx + dz * dz) / K;   // in the old room's units
        boolean outer = ax == HALF || az == HALF, corner = ax + az >= DIAG;
        int wd = wallDist(ax, az);
        boolean straight = Math.min(HALF - ax, HALF - az) < DIAG - (ax + az);   // nearest wall is a straight one (not a diagonal)
        int along = HALF - ax <= HALF - az ? dz : dx, m = Math.floorMod(along, 8);
        boolean terrace = Math.min(ax, az) > 3 && rr > 7.0;
        int ceil = rr > 7 ? H - 6 : rr > 5.5 ? H - 3 : rr > 3.5 ? H - 1 : H;   // the stepped vault
        for (int dy = -1; dy <= H; dy++) {
            BlockState s;
            if (dy == -1) {   // the floor: a centre stone, rings and spokes
                if (corner) s = wall;
                else if (rr <= 1.5) s = st(Blocks.CHISELED_DEEPSLATE);
                else if (rr > 6.2 && rr <= 6.8) s = st(Blocks.POLISHED_BLACKSTONE);
                else if (rr > 2.5 && rr <= 2.9) s = st(Blocks.DEEPSLATE_BRICKS);
                else if (rr > 7.0) s = (ax + az) % 7 == 0 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : st(Blocks.POLISHED_BLACKSTONE_BRICKS);
                else if (dx == 0 || dz == 0 || ax == az) s = st(Blocks.POLISHED_DEEPSLATE);
                else s = (ax + az) % 5 == 0 ? st(Blocks.CRACKED_DEEPSLATE_TILES) : st(Blocks.DEEPSLATE_TILES);
            } else if (outer || corner) {
                s = outer && Math.abs(along) % 4 == 0 && Math.abs(along) != HALF ? basalt : rnd.nextInt(6) == 0 ? crack : wall;
            } else if (dy > ceil) s = wall;
            else if (dy == ceil) s = (dx % 4 == 0 && dz % 4 == 0) ? light : rr <= 1.5 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE)
                    : (dx == 0 || dz == 0 || ax == az) ? basalt : wall;   // the vault's ribs along its spokes
            else if (dy == BAL && wd <= 3) s = wd == 3 ? st(Blocks.POLISHED_BLACKSTONE) : rnd.nextInt(8) == 0 ? crack : wall;   // the balcony
            else if (dy == BAL + 1 && wd == 3) s = st(Blocks.POLISHED_BLACKSTONE_BRICK_WALL);   // its railing
            else if (straight && wd == 1 && m == 4 && (dy < BAL || dy > BAL + 3)) s = basalt;   // buttresses up the walls
            else if (straight && wd <= 3 && m == 4 && dy == BAL - 1) s = basalt;   // beams under the balcony
            else if (straight && wd == 3 && m == 4 && dy == BAL - 2) s = st(Blocks.POLISHED_BLACKSTONE);   // their brackets
            else if (straight && wd == 1 && dy == BAL - 1 && (m == 2 || m == 3 || m == 5 || m == 6)) s = wall;   // arches between the buttresses
            else if (straight && wd == 1 && dy == BAL - 2 && (m == 3 || m == 5)) s = wall;
            else if (dy == 0 && terrace) s = st(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);   // the terrace, a half step up
            else s = air;
            set(sl, cx + dx, Y + dy, cz + dz, s);
        }
        // the rock spur hanging under the room, roots and chains trailing from it
        double spur = (HALF + 0.5) - rr * K * 0.9;
        int depth = (int) Math.min(22, Math.max(0, spur + rnd.nextInt(3)));
        if (!corner || rnd.nextBoolean()) {
            for (int d = 2; d <= 1 + depth; d++)
                set(sl, cx + dx, Y - d, cz + dz, d > depth - 1 && rnd.nextInt(3) == 0 ? st(Blocks.BASALT)
                        : rnd.nextInt(4) == 0 ? st(Blocks.BASALT) : d % 3 == 0 ? st(Blocks.DEEPSLATE) : st(Blocks.BLACKSTONE));
            int tip = Y - 2 - depth;
            if (rnd.nextInt(18) == 0) set(sl, cx + dx, tip, cz + dz, st(Blocks.HANGING_ROOTS));
            else if (rnd.nextInt(45) == 0) for (int d = 0, n = 2 + rnd.nextInt(5); d < n; d++) set(sl, cx + dx, tip - d, cz + dz, st(Blocks.CHAIN));
        }
    }

    /**
     * What every room has besides its shell: four pillars up into the vault, soul lanterns on chains, a broken ring of
     * stone hung by chains under the vault's crown, and two flights of stairs up to the balcony.
     */
    public static void fittings(ServerLevel sl, int cx, int cz, ThreadLocalRandom rnd) {
        BlockState light = st(Blocks.SHROOMLIGHT), air = st(Blocks.AIR), chain = st(Blocks.CHAIN);
        int pc = HALF - 8;
        for (int[] p : new int[][]{{-pc, -pc}, {pc, -pc}, {-pc, pc}, {pc, pc}}) {   // pillars up into the vault
            for (int dy = 0; dy < H - 6; dy++)
                set(sl, cx + p[0], Y + dy, cz + p[1], dy == 3 ? light : dy == BAL || dy == H - 7 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE) : st(Blocks.POLISHED_BLACKSTONE));
        }
        int lc = k(3);
        for (int[] p : new int[][]{{-lc, -lc}, {lc, -lc}, {-lc, lc}, {lc, lc}}) {   // soul lanterns on chains from the vault
            for (int dy = H - 2; dy >= H - 5; dy--) set(sl, cx + p[0], Y + dy, cz + p[1], chain);
            hang(sl, cx + p[0], Y + H - 6, cz + p[1]);
        }
        // the crown: a broken ring of stone under the vault, hung on four chains, a lantern at its heart
        int ry = H - 8, gap1 = rnd.nextInt(360), gap2 = (gap1 + 140 + rnd.nextInt(80)) % 360;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(d - 4.6) > 0.55) continue;
            int ang = (int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dz, dx))), 360);
            if (Math.abs(((ang - gap1 + 540) % 360) - 180) < 22 || Math.abs(((ang - gap2 + 540) % 360) - 180) < 15) continue;   // broken in two places
            set(sl, cx + dx, Y + ry, cz + dz, rnd.nextInt(9) == 0 ? st(Blocks.CRYING_OBSIDIAN) : (dx + dz) % 2 == 0 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE) : st(Blocks.POLISHED_BLACKSTONE_BRICKS));
        }
        for (int[] p : new int[][]{{5, 0}, {-5, 0}, {0, 5}, {0, -5}}) {
            int x = p[0], z = p[1];
            if (sl.getBlockState(new BlockPos(cx + x, Y + ry, cz + z)).isAir()) continue;   // that part of the ring fell
            for (int dy = ry + 1; dy < H; dy++) set(sl, cx + x, Y + dy, cz + z, chain);
        }
        for (int dy = ry + 2; dy < H; dy++) set(sl, cx, Y + dy, cz, chain);
        hang(sl, cx, Y + ry + 1, cz);
        // two flights of stairs up to the balcony, against the north and south walls
        for (int f = 0; f < 2; f++) {
            int sgn = f == 0 ? 1 : -1;
            net.minecraft.core.Direction up = f == 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST;
            for (int i = 0; i < BAL; i++) {
                int x = cx + sgn * (5 + i);
                for (int row = 1; row <= 2; row++) {
                    int z = cz - sgn * (HALF - row);
                    for (int dy = 0; dy < i; dy++) set(sl, x, Y + dy, z, st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    set(sl, x, Y + i, z, st(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS).setValue(net.minecraft.world.level.block.StairBlock.FACING, up));
                    for (int dy = i + 1; dy <= (i >= 3 ? BAL : i + 3); dy++) set(sl, x, Y + dy, z, air);   // headroom: the balcony opens over the top steps
                }
            }
        }
    }

    /**
     * The bridges to the next rooms: a railed deck over the void on an arch of stone, lamp posts along it and a broken
     * arch over its middle, through a framed doorway in each wall.
     */
    public static void bridges(ServerLevel sl, Room room, int cx, int cz, ThreadLocalRandom rnd) {
        BlockState air = st(Blocks.AIR), wallBlock = st(Blocks.POLISHED_BLACKSTONE_BRICK_WALL), rail = st(Blocks.POLISHED_BLACKSTONE_BRICKS);
        int len = CELL - 2 * HALF, mid = HALF + len / 2;
        for (int dd : room.doors) {
            int ax = dd == 0 ? 1 : dd == 1 ? -1 : 0, az = dd == 2 ? 1 : dd == 3 ? -1 : 0;
            int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;   // sideways
            // the doorway, framed
            for (int w = -2; w <= 2; w++) for (int dy = 0; dy <= 5; dy++) {
                int x = cx + ax * HALF + sx * w, z = cz + az * HALF + sz * w;
                BlockState s = Math.abs(w) <= 1 && dy <= 3 ? air : Math.abs(w) == 2 && dy <= 3 ? st(Blocks.POLISHED_BASALT) : dy == 4 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE) : null;
                if (s != null) set(sl, x, Y + dy, z, s);
            }
            for (int k = HALF + 1; k < CELL - HALF; k++) {
                int d = Math.min(k - HALF, CELL - HALF - k);   // from the nearer room
                for (int w = -3; w <= 3; w++) {
                    int x = cx + ax * k + sx * w, z = cz + az * k + sz * w;
                    int aw = Math.abs(w);
                    if (aw == 3) {   // the deck's lip
                        set(sl, x, Y - 1, z, st(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
                        continue;
                    }
                    set(sl, x, Y - 1, z, aw == 0 ? st(Blocks.POLISHED_DEEPSLATE) : aw == 2 ? rail : st(Blocks.DEEPSLATE_TILES));
                    for (int dy = 0; dy <= 6; dy++) set(sl, x, Y + dy, z, air);
                    if (aw == 2) set(sl, x, Y, z, (k - HALF) % 3 == 0 ? st(Blocks.POLISHED_BLACKSTONE) : wallBlock);   // the railing, posts every three
                    if (aw == 2 && (k - HALF) % 3 == 0) {
                        set(sl, x, Y + 1, z, wallBlock);
                        set(sl, x, Y + 2, z, st(Blocks.SOUL_LANTERN));
                    }
                    // the arch under it: deep at the rooms, thin in the middle
                    int under = 1 + Math.max(0, 4 - d) + (aw <= 1 ? 1 : 0);
                    for (int u = 2; u <= under; u++) set(sl, x, Y - u, z, rnd.nextInt(5) == 0 ? st(Blocks.BASALT) : st(Blocks.BLACKSTONE));
                }
                if (k == mid) {   // an arch over the middle - whole, so nothing in it hangs in the air: two posts, a curved head, a keystone
                    for (int w = -2; w <= 2; w++) for (int dy = 1; dy <= 6; dy++) {
                        int x = cx + ax * k + sx * w, z = cz + az * k + sz * w;
                        boolean post = Math.abs(w) == 2 && dy <= 5, top = dy == 6 || (dy == 5 && Math.abs(w) >= 1);
                        if (post || top) set(sl, x, Y + dy, z, post ? st(Blocks.POLISHED_BASALT) : w == 0 && dy == 6 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE)
                                : rnd.nextInt(4) == 0 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : rail);
                    }
                }
            }
        }
    }

    /** Whether a wall of the room is torn open: every wall with no door, except behind a throne. */
    public static boolean torn(Room room, int side) {
        if (room.doors.contains(side)) return false;
        int t = room.type;
        return !(side == freeSide(room) && (t == ELITE || t == RELIC || t == LAIR || t == EXAM || t == GATE));
    }

    /** The torn walls of a room burn while someone's in it (client/RiftCrackClient, held flat beyond each tear). */
    public static void tears(Rift r, Room room, List<ServerPlayer> here) {
        Vec3 c = r.centre(room);
        for (int side = 0; side < 4; side++) {
            if (!torn(room, side)) continue;
            int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0;
            FxPacket k = new FxPacket();
            k.shape = 105;
            k.c = c.add(ax * (HALF + 3.5), 1.0, az * (HALF + 3.5));
            k.d = new Vec3(-ax, 0, -az);
            k.r = 11f;
            k.life = 30;
            k.a1 = (float) Math.floorMod((long) r.id * 7919L + (long) r.rooms.indexOf(room) * 131L + side * 17L, 100000L);
            for (ServerPlayer p : here) AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
        }
    }

    /** The side of the room with no door (for a throne, a pool, the way out), or -1. */
    public static int freeSide(Room room) {
        for (int side : new int[]{2, 0, 3, 1}) if (!room.doors.contains(side)) return side;
        return -1;
    }

    /** The entrance's way out: a circle on the floor by its free wall (the centre is where you arrive). */
    public static Vec3 exitSpot(Rift r, Room room) {
        int side = freeSide(room);
        if (side < 0) side = 3;
        int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0;
        Vec3 c = r.centre(room);
        return c.add(ax * (HALF - 4), 0, az * (HALF - 4));
    }

    /**
     * What each kind of room has in it - kept to the edges, so the middle stays clear to fight in: broken columns in
     * combat rooms, a striped warning ring and floor vents in trap rooms, a pool, moss and benches in the rest room, a
     * stepped throne at the back of elite rooms and relic chambers, and in the entrance the way out: a ring of pale
     * light on the floor (stand on it to leave).
     */
    public static void features(ServerLevel sl, Rift r, Room room, int cx, int cz, ThreadLocalRandom rnd) {
        int side = freeSide(room);
        int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0, sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
        int back = HALF - 1, step = HALF - 2;
        switch (room.type == Rifts.LAIR ? Rifts.RELIC : room.type == Rifts.GATE ? Rifts.EXAM : room.type) {   // a lair dressed like a relic chamber, the Gate like the Exam Hall
            case COMBAT -> {
                for (int i = 0; i < 12; i++) {   // broken columns round the edge
                    double a = rnd.nextDouble(Math.PI * 2);
                    int x = (int) Math.round(Math.cos(a) * 6.6 * K), z = (int) Math.round(Math.sin(a) * 6.6 * K);
                    if (Math.abs(x) <= k(2) || Math.abs(z) <= k(2) || Math.abs(x) + Math.abs(z) >= k(12)) continue;   // clear of where foes appear
                    int hgt = 1 + rnd.nextInt(4);
                    for (int dy = 0; dy < hgt; dy++) set(sl, cx + x, Y + dy, cz + z, dy == hgt - 1 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : st(Blocks.POLISHED_BLACKSTONE));
                    if (rnd.nextBoolean()) set(sl, cx + x, Y + hgt, cz + z, st(Blocks.POLISHED_BLACKSTONE_SLAB));
                }
                // a collapsed column lying on the terrace, and another fallen against the balcony
                double a = rnd.nextDouble(Math.PI * 2);
                for (int i = 0; i < 7; i++) {
                    double rad = 6.8 * K, t = (i - 3) * 0.06;
                    int x = (int) Math.round(Math.cos(a + t) * rad), z = (int) Math.round(Math.sin(a + t) * rad);
                    if (Math.min(Math.abs(x), Math.abs(z)) <= 3 || Math.abs(x) + Math.abs(z) >= DIAG - 4) continue;
                    set(sl, cx + x, Y, cz + z, i % 3 == 1 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : st(Blocks.POLISHED_BASALT)
                            .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Math.abs(Math.cos(a)) < Math.abs(Math.sin(a)) ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z));
                }
                double b = a + Math.PI * (0.6 + rnd.nextDouble(0.8));
                for (int i = 0; i <= 8; i++) {   // leaning from the floor up onto the balcony's rail
                    double rad = 6.3 * K + i * (HALF - 3 - 6.3 * K) / 8.0;
                    int x = (int) Math.round(Math.cos(b) * rad), z = (int) Math.round(Math.sin(b) * rad), dy = Math.min(BAL + 1, (int) Math.round(i * (BAL + 1) / 8.0));
                    if (Math.min(Math.abs(x), Math.abs(z)) <= 3 || Math.abs(x) + Math.abs(z) >= DIAG - 1) continue;
                    set(sl, cx + x, Y + dy, cz + z, i % 4 == 2 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : st(Blocks.POLISHED_BASALT));
                }
                for (int i = 0; i < 26; i++) {   // rubble
                    double c2 = rnd.nextDouble(Math.PI * 2), rad = rnd.nextDouble(6.0, 7.6) * K;
                    int x = (int) Math.round(Math.cos(c2) * rad), z = (int) Math.round(Math.sin(c2) * rad);
                    if (Math.min(Math.abs(x), Math.abs(z)) <= 3 || Math.abs(x) + Math.abs(z) >= DIAG - 1) continue;
                    if (sl.getBlockState(new BlockPos(cx + x, Y, cz + z)).isAir() || sl.getBlockState(new BlockPos(cx + x, Y, cz + z)).is(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB))
                        set(sl, cx + x, Y, cz + z, rnd.nextBoolean() ? st(Blocks.COBBLED_DEEPSLATE_SLAB) : st(Blocks.POLISHED_BLACKSTONE_SLAB));
                }
            }
            case TRAP -> {
                int R = k(7);
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {   // a black and yellow warning ring, vents in the floor
                    double rr = Math.sqrt(dx * dx + dz * dz) / K;
                    if (Math.abs(dx) + Math.abs(dz) >= k(13)) continue;
                    if (rr > 6.2 && rr <= 6.8) set(sl, cx + dx, Y - 1, cz + dz, ((dx + dz) & 2) == 0 ? st(Blocks.YELLOW_TERRACOTTA) : st(Blocks.BLACK_TERRACOTTA));
                    else if (rr > 1.5 && rr < 6 && rnd.nextInt(14) == 0) set(sl, cx + dx, Y - 1, cz + dz, st(Blocks.MAGMA_BLOCK));
                }
                for (int i = 0; i < 28; i++) {   // chains hanging all over the vault
                    int x = rnd.nextInt(-k(5), k(5) + 1), z = rnd.nextInt(-k(5), k(5) + 1);
                    for (int dy = H - 1; dy >= H - 3 - rnd.nextInt(6); dy--) set(sl, cx + x, Y + dy, cz + z, st(Blocks.CHAIN));
                }
                for (int i = 0; i < 7; i++) {   // grates in the floor over glowing pits
                    double a = rnd.nextDouble(Math.PI * 2), rad = rnd.nextDouble(2.2, 5.4) * K;
                    int px = (int) Math.round(Math.cos(a) * rad), pz = (int) Math.round(Math.sin(a) * rad);
                    for (int x = px - 1; x <= px + 1; x++) for (int z = pz - 1; z <= pz + 1; z++) {
                        set(sl, cx + x, Y - 1, cz + z, st(Blocks.IRON_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
                        set(sl, cx + x, Y - 2, cz + z, st(Blocks.AIR));
                        set(sl, cx + x, Y - 3, cz + z, (x + z) % 2 == 0 ? st(Blocks.MAGMA_BLOCK) : st(Blocks.SHROOMLIGHT));
                    }
                }
                for (int ws = 0; ws < 4; ws++) {   // machinery set in the walls: grilles glowing between the buttresses
                    int wx = ws == 0 ? 1 : ws == 1 ? -1 : 0, wz = ws == 2 ? 1 : ws == 3 ? -1 : 0, tx = wz != 0 ? 1 : 0, tz = wx != 0 ? 1 : 0;
                    for (int along = -16; along <= 16; along += 8) {
                        if (Math.abs(along) <= 8) continue;   // clear of doors and tears
                        for (int dy = 1; dy <= 4; dy++) {
                            set(sl, cx + wx * HALF + tx * along, Y + dy, cz + wz * HALF + tz * along, dy == 4 ? st(Blocks.OBSERVER) : st(Blocks.SHROOMLIGHT));
                            set(sl, cx + wx * (HALF - 1) + tx * along, Y + dy, cz + wz * (HALF - 1) + tz * along, dy == 4 ? st(Blocks.POLISHED_BASALT) : st(Blocks.IRON_BARS));
                        }
                    }
                }
            }
            case REST -> {
                int R = k(6);
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {   // moss creeping in from the walls
                    double rr = Math.sqrt(dx * dx + dz * dz) / K;
                    if (rr > 4.5 && Math.abs(dx) + Math.abs(dz) < k(13) && rnd.nextInt(3) > 0) {
                        set(sl, cx + dx, Y - 1, cz + dz, st(Blocks.MOSS_BLOCK));
                        if (rnd.nextInt(5) == 0) set(sl, cx + dx, Y, cz + dz, rnd.nextBoolean() ? st(Blocks.MOSS_CARPET) : st(Blocks.AZALEA));
                    }
                }
                int sc = k(4);
                for (int[] p : new int[][]{{-sc, -sc}, {sc, -sc}, {-sc, sc}, {sc, sc}}) set(sl, cx + p[0], Y + H - 4, cz + p[1], st(Blocks.SPORE_BLOSSOM));
                if (side >= 0) {   // a pool against the free wall, a waterfall pouring into it from high on the wall
                    for (int w = -3; w <= 3; w++) for (int kk = step - 1; kk <= back; kk++) {
                        int x = cx + ax * kk + sx * w, z = cz + az * kk + sz * w;
                        set(sl, x, Y - 2, z, kk == back || Math.abs(w) == 3 ? st(Blocks.SEA_LANTERN) : st(Blocks.POLISHED_BLACKSTONE));
                        set(sl, x, Y - 1, z, st(Blocks.WATER));
                        for (int dy = 0; dy <= BAL + 1; dy++) if (dy == 0 || dy >= BAL) set(sl, x, Y + dy, z, st(Blocks.AIR));   // the balcony breaks over it
                    }
                    for (int w = -1; w <= 1; w++) {
                        set(sl, cx + ax * back + sx * w, Y + BAL + 6, cz + az * back + sz * w, st(Blocks.MOSSY_STONE_BRICKS));
                        set(sl, cx + ax * back + sx * w, Y + BAL + 5, cz + az * back + sz * w, st(Blocks.WATER));
                    }
                    for (int w : new int[]{-4, 4}) set(sl, cx + ax * (HALF - 3) + sx * w, Y + BAL + 1, cz + az * (HALF - 3) + sz * w, st(Blocks.POLISHED_BLACKSTONE_BRICKS));   // the railing's ends
                }
                for (int dx = -HALF + 1; dx < HALF; dx++) for (int dz = -HALF + 1; dz < HALF; dz++) {   // a garden along the balcony
                    int wd = wallDist(Math.abs(dx), Math.abs(dz));
                    if (wd < 1 || wd > 2 || !sl.getBlockState(new BlockPos(cx + dx, Y + BAL, cz + dz)).is(Blocks.POLISHED_BLACKSTONE_BRICKS)) continue;
                    if (!sl.getBlockState(new BlockPos(cx + dx, Y + BAL + 1, cz + dz)).isAir()) continue;
                    int roll = rnd.nextInt(10);
                    if (roll < 5) set(sl, cx + dx, Y + BAL, cz + dz, st(Blocks.MOSS_BLOCK));
                    if (roll == 0) set(sl, cx + dx, Y + BAL + 1, cz + dz, st(Blocks.FLOWERING_AZALEA));
                    else if (roll < 3) set(sl, cx + dx, Y + BAL + 1, cz + dz, st(Blocks.MOSS_CARPET));
                    if (wd == 2 && rnd.nextInt(14) == 0) set(sl, cx + dx, Y + BAL - 1, cz + dz, st(Blocks.GLOW_LICHEN).setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.UP), true));
                }
            }
            case ELITE, RELIC -> {
                boolean relic = room.type == RELIC || room.type == Rifts.LAIR;
                int D = k(2);
                for (int dx = -D; dx <= D; dx++) for (int dz = -D; dz <= D; dz++)   // a dais in the middle
                    set(sl, cx + dx, Y - 1, cz + dz, Math.abs(dx) == D || Math.abs(dz) == D ? st(relic ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE) : st(Blocks.CRYING_OBSIDIAN));
                if (side >= 0) {   // a stepped throne against the back wall
                    for (int w = -4; w <= 4; w++) {
                        set(sl, cx + ax * step + sx * w, Y, cz + az * step + sz * w, st(Blocks.POLISHED_BLACKSTONE_SLAB));
                        for (int dy = 0; dy <= 1; dy++) set(sl, cx + ax * back + sx * w, Y + dy, cz + az * back + sz * w, Math.abs(w) == 4 ? st(Blocks.POLISHED_BASALT) : st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    }
                    for (int dy = 2; dy <= 6; dy++) set(sl, cx + ax * back, Y + dy, cz + az * back, st(dy == 6 ? Blocks.SHROOMLIGHT : Blocks.POLISHED_BLACKSTONE));   // its tall back
                    for (int w : new int[]{-3, 3}) set(sl, cx + ax * back + sx * w, Y + 2, cz + az * back + sz * w, st(Blocks.SOUL_LANTERN));
                    for (int w = -5; w <= 5; w++) set(sl, cx + ax * (step - 1) + sx * w, Y, cz + az * (step - 1) + sz * w, st(Blocks.POLISHED_BLACKSTONE_SLAB));   // a lower step
                    net.minecraft.core.Direction in = net.minecraft.core.Direction.getNearest(-ax, 0, -az);
                    BlockState banner = (relic ? Blocks.YELLOW_WALL_BANNER : Blocks.RED_WALL_BANNER).defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, in);
                    for (int w : new int[]{-6, -2, 2, 6}) {   // banners on the back wall
                        set(sl, cx + ax * HALF + sx * w, Y + 4, cz + az * HALF + sz * w, st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                        set(sl, cx + ax * back + sx * w, Y + 4, cz + az * back + sz * w, banner);
                    }
                }
            }
            case EXAM -> {   // the Exam Hall: a gilded dais, gold on the pillars, and a gold-trimmed throne for the examiners
                int D = k(3), pc = k(6);
                for (int dx = -D; dx <= D; dx++) for (int dz = -D; dz <= D; dz++)
                    set(sl, cx + dx, Y - 1, cz + dz, Math.abs(dx) == D || Math.abs(dz) == D ? st(Blocks.GILDED_BLACKSTONE) : (dx + dz) % 2 == 0 ? st(Blocks.POLISHED_BLACKSTONE) : st(Blocks.CHISELED_POLISHED_BLACKSTONE));
                for (int[] p : new int[][]{{-pc, -pc}, {pc, -pc}, {-pc, pc}, {pc, pc}}) { set(sl, cx + p[0], Y + 3, cz + p[1], st(Blocks.GILDED_BLACKSTONE)); set(sl, cx + p[0], Y + 4, cz + p[1], st(Blocks.SHROOMLIGHT)); }
                if (side >= 0) for (int w = -4; w <= 4; w++) for (int dy = 0; dy <= 2; dy++)
                    set(sl, cx + ax * back + sx * w, Y + dy, cz + az * back + sz * w, dy == 2 || Math.abs(w) == 4 ? st(Blocks.GILDED_BLACKSTONE) : st(Blocks.POLISHED_BLACKSTONE_BRICKS));
            }
            case MIRROR -> {   // the Hall of Mirrors: a pale floor, mirror panes standing round the edge, white light
                int R = k(6), pc = k(6);
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) >= k(12)) continue;
                    set(sl, cx + dx, Y - 1, cz + dz, (dx + dz) % 2 == 0 ? st(Blocks.CALCITE) : st(Blocks.POLISHED_DIORITE));
                }
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + Math.PI / 12;
                    int x = (int) Math.round(Math.cos(a) * 6.7 * K), z = (int) Math.round(Math.sin(a) * 6.7 * K);
                    for (int dy = 0; dy < 5; dy++) set(sl, cx + x, Y + dy, cz + z, dy == 4 ? st(Blocks.SEA_LANTERN) : st(Blocks.WHITE_STAINED_GLASS));
                }
                for (int[] p : new int[][]{{-pc, -pc}, {pc, -pc}, {-pc, pc}, {pc, pc}}) set(sl, cx + p[0], Y + 3, cz + p[1], st(Blocks.SEA_LANTERN));
            }
            case START -> {   // the way out: a ring of pale light set in the floor by the free wall
                Vec3 e = exitSpot(r, room);
                int ex = (int) Math.floor(e.x), ez = (int) Math.floor(e.z);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    double rr = Math.sqrt(dx * dx + dz * dz);
                    set(sl, ex + dx, Y - 1, ez + dz, rr > 1.6 && rr < 2.4 ? st(Blocks.SEA_LANTERN) : rr <= 0.5 ? st(Blocks.CHISELED_DEEPSLATE) : st(Blocks.POLISHED_DEEPSLATE));
                    set(sl, ex + dx, Y, ez + dz, st(Blocks.AIR));
                }
                if (side >= 0) {   // a ruined gatehouse framing it: two towers and a broken lintel
                    int front = HALF - 6;
                    for (int w : new int[]{-5, -4, 4, 5}) for (int kk = front; kk <= front + 2; kk++) for (int dy = 0; dy <= 9; dy++) {
                        boolean cren = dy == 9 && (kk + w) % 2 != 0;
                        if (cren || (dy == 9 && rnd.nextInt(3) == 0)) continue;
                        set(sl, cx + ax * kk + sx * w, Y + dy, cz + az * kk + sz * w, dy == 3 && Math.abs(w) == 4 && kk == front ? st(Blocks.SHROOMLIGHT)
                                : rnd.nextInt(7) == 0 ? st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    }
                    for (int w = -3; w <= 3; w++) for (int dy = 5; dy <= 7; dy++) {
                        if (dy == 5 && Math.abs(w) < 3) continue;   // the arch's curve
                        if (dy == 7 && rnd.nextInt(3) == 0) continue;   // broken off
                        set(sl, cx + ax * front + sx * w, Y + dy, cz + az * front + sz * w, dy == 6 && w == 0 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE) : st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    }
                    hang(sl, cx + ax * front, Y + 4, cz + az * front);
                }
            }
            default -> {}
        }
    }

    /** Broken islands drifting in the rift's sky around the rooms, seen through the windows. */
    public static void islands(ServerLevel sl, Rift r, ThreadLocalRandom rnd) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Room room : r.rooms) {
            Vec3 c = r.centre(room);
            minX = Math.min(minX, (int) c.x); maxX = Math.max(maxX, (int) c.x); minZ = Math.min(minZ, (int) c.z); maxZ = Math.max(maxZ, (int) c.z);
        }
        int n = 14 + r.rooms.size(), reach = 2 * HALF + 18;
        for (int i = 0, tries = 0; i < n && tries < 80; tries++) {
            int x = rnd.nextInt(minX - reach, maxX + reach + 1), z = rnd.nextInt(minZ - reach, maxZ + reach + 1), y = Y + rnd.nextInt(-22, 24);
            boolean clear = true;
            for (Room room : r.rooms) {
                Vec3 c = r.centre(room);
                if (Math.abs(c.x - x) < HALF + 9 && Math.abs(c.z - z) < HALF + 9) { clear = false; break; }
            }
            if (!clear) continue;
            i++;
            int rad = 3 + rnd.nextInt(6);   // an island: a flat top and a tapering underside
            for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                double rr = Math.sqrt(dx * dx + dz * dz);
                if (rr > rad + 0.3) continue;
                int depth = (int) ((rad + 1 - rr) * 1.6) + rnd.nextInt(2);
                for (int d = 0; d <= depth; d++)
                    set(sl, x + dx, y - d, z + dz, d == 0 ? st(Blocks.POLISHED_BLACKSTONE) : rnd.nextInt(5) == 0 ? st(Blocks.BASALT) : st(Blocks.BLACKSTONE));
            }
            if (rnd.nextBoolean()) for (int kk = 1; kk <= 3; kk++) set(sl, x, y + kk, z, kk == 3 ? st(Blocks.SHROOMLIGHT) : st(Blocks.POLISHED_BLACKSTONE_WALL));   // a ruined lamp post
        }
    }

    /**
     * What makes each room of a rift its own: a ring of runes in the floor, windows broken through the outer walls onto
     * the rift's sky, and the rift's law written into the room - Mana Burn: veins of crimson in the walls; Low Gravity:
     * slabs of stone hanging in the air; Echo: pillars of tinted glass; Hunted: patches of sculk and soul lanterns.
     */
    public static void decorate(ServerLevel sl, Rift r, Room room, int cx, int cz, ThreadLocalRandom rnd) {
        for (int i = 0; i < 48; i++) {   // the rune ring
            double a = i * Math.PI / 24;
            int x = cx + (int) Math.round(Math.cos(a) * 4.5 * K), z = cz + (int) Math.round(Math.sin(a) * 4.5 * K);
            set(sl, x, Y - 1, z, i % 2 == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        }
        // tears through the walls with no door, onto the rift's sky: jagged, rimmed with weeping obsidian
        for (int side = 0; side < 4; side++) {
            if (!torn(room, side)) continue;
            int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0;
            int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
            double lean = rnd.nextDouble(-0.25, 0.25);
            for (int dy = 2; dy <= 14; dy++) {
                double u = (dy - 1.5) / 13.0, hw = 5.2 * Math.pow(Math.sin(Math.PI * u), 0.8) + rnd.nextDouble(-0.9, 0.9), off = lean * (dy - 8);
                for (int w = -7; w <= 7; w++) {
                    double ww = Math.abs(w - off);
                    BlockState s = ww <= hw ? Blocks.AIR.defaultBlockState() : ww <= hw + 1.1 && rnd.nextInt(3) == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                            : ww <= hw + 1.1 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : null;
                    if (s != null) set(sl, cx + ax * HALF + sx * w, Y + dy, cz + az * HALF + sz * w, s);
                }
            }
        }
        // the law
        if ((r.rules & MANA_BURN) != 0) for (int i = 0; i < 64; i++) {
            int side = rnd.nextInt(4), w = rnd.nextInt(-(HALF - 2), HALF - 1), dy = rnd.nextInt(0, H);
            int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0, sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
            BlockPos bp = new BlockPos(cx + ax * HALF + sx * w, Y + dy, cz + az * HALF + sz * w);
            if (!sl.getBlockState(bp).isAir()) set(sl, bp.getX(), bp.getY(), bp.getZ(), (i % 3 == 0 ? Blocks.SHROOMLIGHT : Blocks.CRIMSON_HYPHAE).defaultBlockState());
        }
        if ((r.rules & LOW_GRAVITY) != 0) for (int i = 0; i < 22; i++) {
            int x = cx + rnd.nextInt(-k(5), k(5) + 1), z = cz + rnd.nextInt(-k(5), k(5) + 1), y = Y + rnd.nextInt(2, 14);
            if (Math.abs(x - cx) < k(2) && Math.abs(z - cz) < k(2)) continue;
            set(sl, x, y, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            if (rnd.nextBoolean()) set(sl, x + 1, y, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        }
        if ((r.rules & ECHO) != 0) for (int[] p : new int[][]{{-k(3), 0}, {k(3), 0}, {0, -k(3)}, {0, k(3)}}) {
            if (room.type == RELIC || room.type == ELITE || room.type == REST) break;
            for (int dy = 0; dy < 4; dy++) set(sl, cx + p[0], Y + dy, cz + p[1], Blocks.TINTED_GLASS.defaultBlockState());
        }
        if ((r.rules & HUNTED) != 0) {
            for (int i = 0; i < 40; i++) set(sl, cx + rnd.nextInt(-k(6), k(6) + 1), Y - 1, cz + rnd.nextInt(-k(6), k(6) + 1), Blocks.SCULK.defaultBlockState());
            for (int[] p : new int[][]{{-k(6), 0}, {k(6), 0}}) set(sl, cx + p[0], Y, cz + p[1], Blocks.SOUL_LANTERN.defaultBlockState());
        }
    }
    /** Seals (or opens) a room's doorways with walls of violet glass. */
    public static void seal(ServerLevel sl, Rift r, Room room, boolean shut) {
        Vec3 c = r.centre(room);
        int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
        for (int dd : room.doors) {
            int ax = dd == 0 ? 1 : dd == 1 ? -1 : 0, az = dd == 2 ? 1 : dd == 3 ? -1 : 0;
            int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
            BlockState s = shut ? com.ironspellgrimoire.registry.AddonBlocks.RIFT_SEAL.get().defaultBlockState()
                    .setValue(com.ironspellgrimoire.block.RiftSealBlock.AXIS, ax != 0 ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z) : Blocks.AIR.defaultBlockState();
            for (int w = -1; w <= 1; w++) for (int dy = 0; dy <= 3; dy++) set(sl, cx + ax * HALF + sx * w, Y + dy, cz + az * HALF + sz * w, s);
            Vec3 door = new Vec3(cx + ax * HALF + 0.5, Y + 2, cz + az * HALF + 0.5);
            if (shut) FxSend.ring(sl, VOIDP, door, 0.2f, 2.2f, 0.08f, 10);
            else {   // the seal shatters
                FxSend.ring(sl, VOIDP, door, 0.3f, 3f, 0.1f, 12);
                for (int k = 0; k < 4; k++) Kit.orb(sl, VOIDP, door.add(sx * (k - 1.5) * 0.7, (k % 2) - 0.5, sz * (k - 1.5) * 0.7), new Vec3(ax * 0.06, 0.04, az * 0.06), 0.18f, 10);
            }
        }
        sl.playSound(null, BlockPos.containing(c), shut ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.6f, shut ? 0.6f : 0.8f);
    }

}
