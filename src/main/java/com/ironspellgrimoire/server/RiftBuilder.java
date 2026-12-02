package com.ironspellgrimoire.server;

import com.ironspellgrimoire.IronSpellGrimoire;
import static com.ironspellgrimoire.server.Rifts.*;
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
    static void set(ServerLevel sl, int x, int y, int z, BlockState s) { sl.setBlock(new BlockPos(x, y, z), s, 2); }

    static void build(ServerLevel sl, Rift r) {
        BlockState wall = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), crack = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState floor = Blocks.DEEPSLATE_TILES.defaultBlockState(), light = Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (Room room : r.rooms) {
            Vec3 c = r.centre(room);
            int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
            int keep = r.rules;
            if (r.exam) r.rules = FLOOR_LAWS[Math.min(r.rooms.indexOf(room), FLOOR_LAWS.length - 1)];   // each exam floor shows its own law
            shell(sl, room, cx, cz, rnd);
            features(sl, r, room, cx, cz, rnd);
            decorate(sl, r, room, cx, cz, rnd);
            r.rules = keep;
            // doorways and the corridors to the next rooms
            for (int dd : room.doors) {
                int ax = dd == 0 ? 1 : dd == 1 ? -1 : 0, az = dd == 2 ? 1 : dd == 3 ? -1 : 0;
                int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;   // sideways
                for (int k = HALF; k <= CELL - HALF; k++) for (int w = -2; w <= 2; w++) for (int dy = -2; dy <= 5; dy++) {
                    int x = cx + ax * k + sx * w, z = cz + az * k + sz * w;
                    boolean inner = Math.abs(w) <= 1 && dy >= 0 && dy <= 3;
                    if (k == HALF || k == CELL - HALF) { if (inner) set(sl, x, Y + dy, z, air); continue; }
                    boolean rib = k % 4 == 0, window = k % 4 == 2 && Math.abs(w) == 2 && (dy == 1 || dy == 2);
                    BlockState s;
                    if (inner) s = air;
                    else if (window) s = air;   // slits onto the rift's sky
                    else if (dy == -2 || dy == 5) s = Math.abs(w) == 2 ? air : Blocks.POLISHED_BLACKSTONE.defaultBlockState();   // a rounded tube, not a box
                    else if (dy == -1) s = Math.abs(w) <= 1 ? (w == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : floor) : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                    else if (dy == 4) s = w == 0 && k % 4 == 2 ? light : rib ? Blocks.POLISHED_BASALT.defaultBlockState() : wall;
                    else s = rib ? Blocks.POLISHED_BASALT.defaultBlockState() : rnd.nextInt(6) == 0 ? crack : wall;
                    set(sl, x, Y + dy, z, s);
                }
                for (int k = HALF + 2; k <= CELL - HALF - 2; k += 4) {   // soul lanterns hung in the corridor
                    int x = cx + ax * k, z = cz + az * k;
                    set(sl, x, Y + 3, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
                }
            }
        }
        islands(sl, r, rnd);
        r.built = true;
    }

    // ------------------------------------------------------------------ the shape of a room
    static BlockState st(net.minecraft.world.level.block.Block b) { return b.defaultBlockState(); }

    /** The room's scale against the first, smaller rifts (HALF was 8): every distance in a room is drawn times this. */
    static final double K = HALF / 8.0;
    static int k(double v) { return (int) Math.round(v * K); }

    /**
     * A room is an octagon, not a box: its corners are walled off on the diagonal, the ceiling steps up into a vault
     * (low at the walls, high in the middle), ribs of basalt run up the walls, and the floor is laid in rings and
     * spokes. Under it hangs a jagged spur of rock, so each room is a broken island floating in the rift. (1.134.0: the
     * rooms are twice as wide and much taller - room to fight.)
     */
    static void shell(ServerLevel sl, Room room, int cx, int cz, ThreadLocalRandom rnd) {
        BlockState wall = st(Blocks.POLISHED_BLACKSTONE_BRICKS), crack = st(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), air = st(Blocks.AIR);
        BlockState light = st(Blocks.SHROOMLIGHT), basalt = st(Blocks.POLISHED_BASALT);
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            double rr = Math.sqrt(dx * dx + dz * dz) / K;   // in the old room's units
            boolean outer = ax == HALF || az == HALF, corner = ax + az >= k(13);
            int ceil = rr > 7 ? H - 6 : rr > 5.5 ? H - 3 : rr > 3.5 ? H - 1 : H;   // the stepped vault
            int along = ax == HALF ? dz : dx;   // position along an outer wall
            for (int dy = -1; dy <= H; dy++) {
                BlockState s;
                if (dy == -1) {   // the floor: a centre stone, rings and spokes
                    if (corner) s = wall;
                    else if (rr <= 1.5) s = st(Blocks.CHISELED_DEEPSLATE);
                    else if (rr > 6.2 && rr <= 6.8) s = st(Blocks.POLISHED_BLACKSTONE);
                    else if (rr > 2.5 && rr <= 2.9) s = st(Blocks.DEEPSLATE_BRICKS);
                    else if (dx == 0 || dz == 0 || ax == az) s = st(Blocks.POLISHED_DEEPSLATE);
                    else s = (ax + az) % 5 == 0 ? st(Blocks.CRACKED_DEEPSLATE_TILES) : st(Blocks.DEEPSLATE_TILES);
                } else if (outer || corner) {
                    s = outer && Math.abs(along) % 4 == 0 && Math.abs(along) != HALF ? basalt : rnd.nextInt(6) == 0 ? crack : wall;
                } else if (dy > ceil) s = wall;
                else if (dy == ceil) s = (dx % 4 == 0 && dz % 4 == 0) ? light : rr <= 1.5 ? st(Blocks.CHISELED_POLISHED_BLACKSTONE) : wall;
                else if ((ax == HALF - 1 || az == HALF - 1) && !corner && Math.abs(ax == HALF - 1 ? dz : dx) % 8 == 4) s = basalt;   // ribs standing off the walls
                else s = air;
                set(sl, cx + dx, Y + dy, cz + dz, s);
            }
            // the rock spur hanging under the room
            double spur = (HALF + 0.5) - rr * K * 0.9;
            int depth = (int) Math.min(14, Math.max(0, spur + rnd.nextInt(3)));
            if (!corner || rnd.nextBoolean()) for (int d = 2; d <= 1 + depth; d++)
                set(sl, cx + dx, Y - d, cz + dz, d > depth - 1 && rnd.nextInt(3) == 0 ? st(Blocks.BASALT)
                        : rnd.nextInt(4) == 0 ? st(Blocks.BASALT) : d % 3 == 0 ? st(Blocks.DEEPSLATE) : st(Blocks.BLACKSTONE));
        }
        int pc = k(6);
        for (int[] p : new int[][]{{-pc, -pc}, {pc, -pc}, {-pc, pc}, {pc, pc}}) {   // corner pillars up into the vault
            for (int dy = 0; dy < 3; dy++) set(sl, cx + p[0], Y + dy, cz + p[1], st(Blocks.POLISHED_BLACKSTONE));
            set(sl, cx + p[0], Y + 3, cz + p[1], light);
            for (int dy = 4; dy < H - 6; dy++) set(sl, cx + p[0], Y + dy, cz + p[1], st(Blocks.POLISHED_BLACKSTONE));
        }
        int lc = k(3);
        for (int[] p : new int[][]{{-lc, -lc}, {lc, -lc}, {-lc, lc}, {lc, lc}}) {   // soul lanterns on chains from the vault
            for (int dy = H - 1; dy >= H - 5; dy--) set(sl, cx + p[0], Y + dy, cz + p[1], st(Blocks.CHAIN));
            set(sl, cx + p[0], Y + H - 6, cz + p[1], st(Blocks.SOUL_LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        }
    }

    /** The side of the room with no door (for a throne, a pool, the way out), or -1. */
    static int freeSide(Room room) {
        for (int side : new int[]{2, 0, 3, 1}) if (!room.doors.contains(side)) return side;
        return -1;
    }

    /** The entrance's way out: a circle on the floor by its free wall (the centre is where you arrive). */
    static Vec3 exitSpot(Rift r, Room room) {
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
    static void features(ServerLevel sl, Rift r, Room room, int cx, int cz, ThreadLocalRandom rnd) {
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
            }
            case TRAP -> {
                int R = k(7);
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {   // a black and yellow warning ring, vents in the floor
                    double rr = Math.sqrt(dx * dx + dz * dz) / K;
                    if (Math.abs(dx) + Math.abs(dz) >= k(13)) continue;
                    if (rr > 6.2 && rr <= 6.8) set(sl, cx + dx, Y - 1, cz + dz, ((dx + dz) & 2) == 0 ? st(Blocks.YELLOW_TERRACOTTA) : st(Blocks.BLACK_TERRACOTTA));
                    else if (rr > 1.5 && rr < 6 && rnd.nextInt(14) == 0) set(sl, cx + dx, Y - 1, cz + dz, st(Blocks.MAGMA_BLOCK));
                }
                for (int i = 0; i < 16; i++) {   // chains hanging all over the vault
                    int x = rnd.nextInt(-k(5), k(5) + 1), z = rnd.nextInt(-k(5), k(5) + 1);
                    for (int dy = H - 1; dy >= H - 3 - rnd.nextInt(4); dy--) set(sl, cx + x, Y + dy, cz + z, st(Blocks.CHAIN));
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
                if (side >= 0) {   // a little pool against the free wall, and benches beside it
                    for (int w = -3; w <= 3; w++) for (int kk = step - 1; kk <= step; kk++) {
                        int x = cx + ax * kk + sx * w, z = cz + az * kk + sz * w;
                        set(sl, x, Y - 2, z, st(Blocks.POLISHED_BLACKSTONE));
                        set(sl, x, Y - 1, z, st(Blocks.WATER));
                        set(sl, x, Y, z, st(Blocks.AIR));
                    }
                    for (int w = -3; w <= 3; w++) set(sl, cx + ax * back + sx * w, Y - 1, cz + az * back + sz * w, st(Blocks.SEA_LANTERN));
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
                }
            }
            default -> {}
        }
    }

    /** Broken islands drifting in the rift's sky around the rooms, seen through the windows. */
    static void islands(ServerLevel sl, Rift r, ThreadLocalRandom rnd) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Room room : r.rooms) {
            Vec3 c = r.centre(room);
            minX = Math.min(minX, (int) c.x); maxX = Math.max(maxX, (int) c.x); minZ = Math.min(minZ, (int) c.z); maxZ = Math.max(maxZ, (int) c.z);
        }
        int n = 10 + r.rooms.size(), reach = 2 * HALF + 18;
        for (int i = 0, tries = 0; i < n && tries < 80; tries++) {
            int x = rnd.nextInt(minX - reach, maxX + reach + 1), z = rnd.nextInt(minZ - reach, maxZ + reach + 1), y = Y + rnd.nextInt(-22, 24);
            boolean clear = true;
            for (Room room : r.rooms) {
                Vec3 c = r.centre(room);
                if (Math.abs(c.x - x) < HALF + 9 && Math.abs(c.z - z) < HALF + 9) { clear = false; break; }
            }
            if (!clear) continue;
            i++;
            int rad = 2 + rnd.nextInt(4);   // an island: a flat top and a tapering underside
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
    static void decorate(ServerLevel sl, Rift r, Room room, int cx, int cz, ThreadLocalRandom rnd) {
        for (int i = 0; i < 24; i++) {   // the rune ring
            double a = i * Math.PI / 12;
            int x = cx + (int) Math.round(Math.cos(a) * 4.5 * K), z = cz + (int) Math.round(Math.sin(a) * 4.5 * K);
            set(sl, x, Y - 1, z, i % 2 == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        }
        // windows onto the rift's sky, in walls with no door
        for (int side = 0; side < 4; side++) {
            if (room.doors.contains(side)) continue;
            int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0;
            int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
            for (int w = -4; w <= 4; w++) for (int dy = 3; dy <= 9; dy++) {
                if (Math.abs(w) >= 3 && (dy == 3 || dy == 9)) continue;   // rounded corners
                set(sl, cx + ax * HALF + sx * w, Y + dy, cz + az * HALF + sz * w, rnd.nextInt(7) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
        // the law
        if ((r.rules & MANA_BURN) != 0) for (int i = 0; i < 36; i++) {
            int side = rnd.nextInt(4), w = rnd.nextInt(-(HALF - 2), HALF - 1), dy = rnd.nextInt(0, H);
            int ax = side == 0 ? 1 : side == 1 ? -1 : 0, az = side == 2 ? 1 : side == 3 ? -1 : 0, sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;
            BlockPos bp = new BlockPos(cx + ax * HALF + sx * w, Y + dy, cz + az * HALF + sz * w);
            if (!sl.getBlockState(bp).isAir()) set(sl, bp.getX(), bp.getY(), bp.getZ(), (i % 3 == 0 ? Blocks.SHROOMLIGHT : Blocks.CRIMSON_HYPHAE).defaultBlockState());
        }
        if ((r.rules & LOW_GRAVITY) != 0) for (int i = 0; i < 12; i++) {
            int x = cx + rnd.nextInt(-k(5), k(5) + 1), z = cz + rnd.nextInt(-k(5), k(5) + 1), y = Y + rnd.nextInt(2, 9);
            if (Math.abs(x - cx) < k(2) && Math.abs(z - cz) < k(2)) continue;
            set(sl, x, y, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            if (rnd.nextBoolean()) set(sl, x + 1, y, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        }
        if ((r.rules & ECHO) != 0) for (int[] p : new int[][]{{-k(3), 0}, {k(3), 0}, {0, -k(3)}, {0, k(3)}}) {
            if (room.type == RELIC || room.type == ELITE || room.type == REST) break;
            for (int dy = 0; dy < 4; dy++) set(sl, cx + p[0], Y + dy, cz + p[1], Blocks.TINTED_GLASS.defaultBlockState());
        }
        if ((r.rules & HUNTED) != 0) {
            for (int i = 0; i < 20; i++) set(sl, cx + rnd.nextInt(-k(6), k(6) + 1), Y - 1, cz + rnd.nextInt(-k(6), k(6) + 1), Blocks.SCULK.defaultBlockState());
            for (int[] p : new int[][]{{-k(6), 0}, {k(6), 0}}) set(sl, cx + p[0], Y, cz + p[1], Blocks.SOUL_LANTERN.defaultBlockState());
        }
    }
    /** Seals (or opens) a room's doorways with walls of violet glass. */
    static void seal(ServerLevel sl, Rift r, Room room, boolean shut) {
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
