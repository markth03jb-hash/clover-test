package com.ironspellgrimoire.server.story;


import net.minecraft.core.BlockPos;

import static com.ironspellgrimoire.server.story.StoryStage.Y;
import static com.ironspellgrimoire.server.story.StoryStage.set;
import static com.ironspellgrimoire.server.story.StoryStage.st;

import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * ASHFALL, Arc IV's places (the story's own sunlit dimension): Lanternmere - the village Ilsa saved, scorched in the
 * shapes of stars, cold white fires still burning in the scorches; and the Fallen Star's crater beyond Emberfall - a
 * great glowing bowl with fragments of the star hanging over it.
 */
public final class StoryStage4 {
    private StoryStage4() {}

    public static final double[] LANTERN_SPAWN = {0, 0, 30}, CORVIN = {2, 0, 24}, ILSA = {0, 0, 2}, MAREN = {-3, 0, 22};
    /** The star scorches in Lanternmere (each a five-pointed burn with a cold white fire at its heart). */
    public static final int[][] SCORCHES = {{-14, -6}, {13, -10}, {0, -22}};
    public static final double[] CRATER_SPAWN = {0, 0, 34}, HEART = {0, -5, 0}, SEDGE = {-3, 0, 31};

    // ================================================================== Lanternmere
    public static void lanternmere(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int R = 38;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.5) continue;
            int x = ox + dx, z = oz + dz;
            for (int y = 0; y <= 18; y++) set(sl, x, Y + y, z, air);
            boolean road = Math.abs(dx) <= 1 && dz > -26;
            set(sl, x, Y - 1, z, road ? (rnd.nextInt(4) == 0 ? st(Blocks.COARSE_DIRT) : st(Blocks.DIRT_PATH)) : rnd.nextInt(12) == 0 ? st(Blocks.COARSE_DIRT) : st(Blocks.GRASS_BLOCK));
            int depth = 2 + (int) ((R + 1 - r) * 0.35) + rnd.nextInt(2);
            for (int d = 2; d <= depth; d++) set(sl, x, Y - d, z, d < 4 ? st(Blocks.DIRT) : st(Blocks.STONE));
            if (r > R - 1.5) for (int y = 0; y <= 10; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        // the cottages - most still standing: she saved them
        int[][] houses = {{-11, 4}, {11, 4}, {-9, 14}, {10, 15}, {-20, -14}, {20, -18}, {-6, -12}, {7, -28}};
        for (int[] h : houses) StoryStage3.cottage(sl, ox + h[0], oz + h[1], h[0] > 0 ? Direction.WEST : Direction.EAST, rnd);
        // the green, with a lantern post at the middle
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (dx * dx + dz * dz <= 10) set(sl, ox + dx, Y - 1, oz + dz, st(Blocks.MOSS_BLOCK));
        for (int y = 0; y < 4; y++) set(sl, ox, Y + y, oz, st(Blocks.SPRUCE_FENCE));
        set(sl, ox, Y + 4, oz, st(Blocks.LANTERN));
        // the star scorches: five-pointed burns of white ash and calcite, a cold fire at each heart
        for (int[] s : SCORCHES) starScorch(sl, ox + s[0], oz + s[1], 9, rnd);
        for (int i = 0; i < 7; i++) {   // smaller ones through the village, where the light came down
            double a = rnd.nextDouble() * Math.PI * 2, rr = 8 + rnd.nextDouble() * 22;
            starScorch(sl, ox + (int) (Math.cos(a) * rr), oz + (int) (Math.sin(a) * rr), 4 + rnd.nextInt(2), rnd);
        }
        // a field fence and some hay, so it still reads as a farm
        for (int dx = 18; dx <= 30; dx++) { set(sl, ox + dx, Y, oz + 6, st(Blocks.OAK_FENCE)); set(sl, ox - dx, Y, oz + 6, st(Blocks.OAK_FENCE)); }
        for (int[] h : new int[][]{{24, 10}, {-25, 11}, {22, 13}}) set(sl, ox + h[0], Y, oz + h[1], st(Blocks.HAY_BLOCK));
    }

    /** A five-pointed star burnt into the ground (white ash, calcite at the arms' edges), an end-rod flame at its heart. */
    public static void starScorch(ServerLevel sl, int cx, int cz, int R, Random rnd) {
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.3) continue;
            double a = Math.atan2(dz, dx);
            double ph = ((a + Math.PI / 2) / (Math.PI * 2 / 5)) % 1.0;
            if (ph < 0) ph += 1;
            double arm = Math.abs(ph - 0.5) * 2;   // 1 on an arm's tip line, 0 halfway between two arms: sharp points
            double reach = R * (0.36 + 0.64 * arm * arm);
            if (r > reach) continue;
            set(sl, cx + dx, Y - 1, cz + dz, r > reach - 1.1 ? st(Blocks.CALCITE) : rnd.nextInt(3) == 0 ? st(Blocks.WHITE_CONCRETE_POWDER) : st(Blocks.SNOW_BLOCK));
        }
        if (R >= 4) { set(sl, cx, Y, cz, st(Blocks.END_ROD)); set(sl, cx, Y - 1, cz, st(Blocks.SEA_LANTERN)); }
    }

    // ================================================================== the Broken Hill
    public static final double[] HILL_SPAWN = {0, 0, 30}, HILL_ILSA = {-2.5, 8, -2}, HILL_CORVIN = {3, 0, 22};

    /**
     * The Broken Hill (reworked in Arc IV batch 3): a round green hill rising to a flat top 8 blocks up, its slopes
     * rolling (low noise, so no stair-step rings), grass, ferns and wildflowers on them; a scorched star burnt into the
     * top; the star's split down the middle - jagged basalt walls, white fire at the bottom, veins of light running out
     * into the turf; a ruined ring of mossy menhirs (three pairs with lintels, two fallen); a stepping-stone path from the
     * south with lantern posts, bending round boulders; star shards stuck in the slope; live oaks round the foot, and the
     * old dead tree.
     */
    public static void brokenHill(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int R = 40, TOP = 8;
        int[][] H = new int[2 * R + 1][2 * R + 1];
        boolean[][] crack = new boolean[2 * R + 1][2 * R + 1];
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            H[dx + R][dz + R] = hillH(dx, dz);
            double w = 1.0 + 0.6 * Math.abs(Math.sin(dz * 0.9 + dx * 0.3)) + 0.3 * Math.sin(dz * 2.3);   // the split's width wanders
            crack[dx + R][dz + R] = Math.abs(dx + Math.sin(dz * 0.35) * 1.5) < w && dz < 18 && dz > -22 && H[dx + R][dz + R] > 1;
        }
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.5) continue;
            int x = ox + dx, z = oz + dz, h = H[dx + R][dz + R];
            for (int y = -2; y <= 22; y++) set(sl, x, Y + y, z, air);
            boolean wall = !crack[dx + R][dz + R] && nearCrack(crack, dx + R, dz + R);
            for (int y = -6; y < h; y++)
                set(sl, x, Y + y, z, wall && y >= h - 6 ? (rnd.nextInt(3) == 0 ? st(Blocks.BLACKSTONE) : st(Blocks.BASALT)) : y < h - 3 ? st(Blocks.STONE) : st(Blocks.DIRT));
            if (crack[dx + R][dz + R]) {   // the split: down into the hill, white fire at the bottom
                int bot = Math.max(-1, h - 5 - rnd.nextInt(2));
                for (int y = bot; y < h; y++) set(sl, x, Y + y, z, air);
                set(sl, x, Y + bot - 1, z, rnd.nextInt(3) == 0 ? st(Blocks.CALCITE) : st(Blocks.SEA_LANTERN));
                if (rnd.nextInt(3) == 0) set(sl, x, Y + bot, z, st(Blocks.END_ROD));
            } else {
                BlockState top = wall ? st(Blocks.SMOOTH_BASALT) : rnd.nextInt(14) == 0 ? st(Blocks.COARSE_DIRT) : rnd.nextInt(18) == 0 ? st(Blocks.MOSS_BLOCK) : st(Blocks.GRASS_BLOCK);
                set(sl, x, Y + h - 1, z, top);
                if (!wall && r < R - 2 && r > 9) cover(sl, x, Y + h, z, rnd);
            }
            if (r > R - 1.5) for (int y = 0; y <= 14; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        // the scorched star on the top (coarse dirt and ash, the split through its heart)
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            if (crack[dx + R][dz + R]) continue;
            double r = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
            double ph = ((a + Math.PI / 2) / (Math.PI * 2 / 5)) % 1.0;
            if (ph < 0) ph += 1;
            double arm = Math.abs(ph - 0.5) * 2, reach = 6.5 * (0.36 + 0.64 * arm * arm);
            if (r > reach) continue;
            set(sl, ox + dx, Y + TOP - 1, oz + dz, r > reach - 1.1 ? st(Blocks.COARSE_DIRT) : rnd.nextInt(3) == 0 ? st(Blocks.GRAY_CONCRETE_POWDER) : st(Blocks.TUFF));
            set(sl, ox + dx, Y + TOP, oz + dz, air);
        }
        // veins of light running out of the split into the turf
        for (int v = 0; v < 14; v++) {
            int cz = -18 + rnd.nextInt(34);
            double cx = -Math.sin(cz * 0.35) * 1.5;
            int dir = rnd.nextBoolean() ? 1 : -1;
            double x = cx + dir * 2, z = cz;
            for (int k = 0; k < 5 + rnd.nextInt(6); k++) {
                x += dir * (0.8 + rnd.nextDouble() * 0.6); z += rnd.nextDouble() * 1.6 - 0.8;
                int ix = (int) Math.round(x), iz = (int) Math.round(z);
                if (Math.abs(ix) > R - 3 || Math.abs(iz) > R - 3 || crack[ix + R][iz + R]) break;
                int h = H[ix + R][iz + R];
                set(sl, ox + ix, Y + h - 1, oz + iz, k % 3 == 2 ? st(Blocks.SEA_LANTERN) : st(Blocks.CALCITE));
                set(sl, ox + ix, Y + h, oz + iz, air);
            }
        }
        // the ring of menhirs: tall, mossy, tapering; three pairs carry lintels, two have fallen
        int[][] stones = new int[9][];
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9 + 0.17;
            int sx = (int) Math.round(Math.cos(a) * 7.5), sz = (int) Math.round(Math.sin(a) * 7.5);
            if (Math.abs(sx + Math.sin(sz * 0.35) * 1.5) < 3) sx += sx >= 0 ? 2 : -2;   // stand clear of the split
            stones[i] = new int[]{sx, sz, 0};
        }
        for (int i = 0; i < 9; i++) {
            int sx = stones[i][0], sz = stones[i][1], g = Y + H[sx + R][sz + R];
            if (i == 2 || i == 6) {   // fallen: lying along the slope, half sunk
                int ddx = sx > 0 ? 1 : -1;
                for (int d = 0; d < 5; d++) for (int w = 0; w < 2; w++) {
                    int lx = sx + ddx * d, lz = sz + w;
                    set(sl, ox + lx, Y + H[lx + R][lz + R] - (d == 0 ? 0 : 1) + (d < 3 ? 1 : 0), oz + lz, mossy(rnd));
                }
                continue;
            }
            int hh = 5 + rnd.nextInt(3);
            stones[i][2] = hh;
            for (int y = 0; y < hh; y++) for (int w = 0; w < (y < hh - 2 ? 2 : 1); w++) set(sl, ox + sx + (sx >= 0 ? -w : w) * 0, g + y, oz + sz + w, mossy(rnd));
        }
        for (int[] pr : new int[][]{{0, 1}, {3, 4}, {7, 8}}) {   // the lintels (a slab-capped beam across each pair's tops)
            int[] a = stones[pr[0]], b = stones[pr[1]];
            if (a[2] == 0 || b[2] == 0) continue;
            int top = Math.max(Y + H[a[0] + R][a[1] + R] + a[2], Y + H[b[0] + R][b[1] + R] + b[2]);
            int n = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
            for (int k = 0; k <= n; k++) {
                int lx = a[0] + Math.round((b[0] - a[0]) * k / (float) n), lz = a[1] + Math.round((b[1] - a[1]) * k / (float) n);
                for (int y = Y + H[lx + R][lz + R]; y < top; y++) if (k == 0 || k == n) set(sl, ox + lx, y, oz + lz, mossy(rnd));
                set(sl, ox + lx, top, oz + lz, rnd.nextInt(4) == 0 ? st(Blocks.MOSSY_STONE_BRICKS) : st(Blocks.STONE_BRICKS));
                set(sl, ox + lx, top + 1, oz + lz, k % 2 == 0 ? st(Blocks.STONE_BRICK_SLAB) : air);
            }
        }
        // star shards stuck in the slope round the split (calcite and quartz, a white tip)
        for (int i = 0; i < 12; i++) {
            int cz = -16 + rnd.nextInt(30), sx = (int) Math.round(-Math.sin(cz * 0.35) * 1.5) + (rnd.nextBoolean() ? 1 : -1) * (4 + rnd.nextInt(7));
            if (Math.abs(sx) > R - 4 || crack[sx + R][cz + R]) continue;
            int g = Y + H[sx + R][cz + R], hh = 1 + rnd.nextInt(3);
            for (int y = 0; y < hh; y++) set(sl, ox + sx, g + y, oz + cz, y == 0 ? st(Blocks.CALCITE) : st(Blocks.QUARTZ_PILLAR));
            set(sl, ox + sx, g + hh, oz + cz, st(Blocks.END_ROD));
            if (rnd.nextBoolean()) set(sl, ox + sx + 1, g, oz + cz, st(Blocks.CALCITE));
        }
        // the path up from the south: stepping stones on trodden dirt, bending round two boulders, lanterns on posts
        int[][] boulders = {{5, 24}, {-1, 15}};
        for (int[] bo : boulders) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 0; dy <= 2; dy++)
            if (dx * dx + dz * dz + dy * dy * 2 <= 5 + rnd.nextInt(2)) set(sl, ox + bo[0] + dx, Y + H[bo[0] + dx + R][bo[1] + dz + R] + dy - 1, oz + bo[1] + dz, rnd.nextInt(3) == 0 ? st(Blocks.MOSSY_COBBLESTONE) : st(Blocks.COBBLESTONE));
        for (int dz = 8; dz <= 37; dz++) {
            int px = (int) Math.round(Math.sin(dz * 0.22) * 3);
            for (int dx = px - 1; dx <= px + 1; dx++) {
                if (crack[dx + R][dz + R]) continue;
                int h = H[dx + R][dz + R];
                set(sl, ox + dx, Y + h - 1, oz + dz, (dx + dz) % 3 == 0 ? (rnd.nextBoolean() ? st(Blocks.MOSSY_COBBLESTONE) : st(Blocks.COBBLESTONE)) : st(Blocks.DIRT_PATH));
                set(sl, ox + dx, Y + h, oz + dz, air);
            }
            if (dz % 7 == 3) {   // a lantern post
                int lx = px + (dz % 14 == 3 ? 3 : -3), h = H[lx + R][dz + R];
                for (int y = 0; y < 2; y++) set(sl, ox + lx, Y + h + y, oz + dz, st(Blocks.SPRUCE_FENCE));
                set(sl, ox + lx, Y + h + 2, oz + dz, st(Blocks.LANTERN));
            }
        }
        // live oaks round the foot
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7 + 0.4 + rnd.nextDouble() * 0.3, rr = 29 + rnd.nextDouble() * 5;
            int tx = (int) Math.round(Math.cos(a) * rr), tz = (int) Math.round(Math.sin(a) * rr);
            if (Math.abs(tx) < 6 && tz > 0) continue;   // not on the path
            oak(sl, ox + tx, Y + H[tx + R][tz + R], oz + tz, rnd);
        }
        // the lone dead tree, below the top
        int tx = -14, tz = 6, g = Y + H[tx + R][tz + R];
        for (int y = 0; y < 6; y++) set(sl, ox + tx, g + y, oz + tz, st(Blocks.DARK_OAK_LOG));
        set(sl, ox + tx + 1, g + 4, oz + tz, st(Blocks.DARK_OAK_FENCE)); set(sl, ox + tx - 1, g + 5, oz + tz, st(Blocks.DARK_OAK_FENCE)); set(sl, ox + tx - 2, g + 6, oz + tz, st(Blocks.DARK_OAK_FENCE));
    }

    /** The hill's height (blocks above Y) at dx, dz: flat on the top, rolling below it. */
    public static int hillH(int dx, int dz) {
        double r = Math.sqrt(dx * dx + dz * dz), TOP = 8;
        if (r < 8.5) return 8;
        double a = Math.atan2(dz, dx);
        double fadeW = Math.min(1, (r - 8.5) / 5);
        double rw = r + fadeW * (2.6 * Math.sin(3 * a + 0.7) + 1.6 * Math.sin(5 * a + 2.1) + 1.0 * Math.sin(7 * a + r * 0.15));   // wavy, not round: no rings
        double k = Math.max(0, 1 - rw / 31.0);
        double base = TOP * (k * k * (3 - 2 * k));
        double roll = 1.1 * Math.sin(dx * 0.21 + dz * 0.07) + 0.9 * Math.sin(dz * 0.19 - dx * 0.11) + 0.6 * Math.sin((dx + dz) * 0.37) + 0.4 * Math.sin(dx * 0.53 - dz * 0.47);
        double fade = Math.min(1, (r - 8.5) / 5) * Math.min(1, Math.max(0, (37 - r) / 6));
        return (int) Math.max(0, Math.min(8, Math.round(base + roll * fade)));
    }

    public static boolean nearCrack(boolean[][] c, int i, int j) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            int x = i + a, z = j + b;
            if (x >= 0 && z >= 0 && x < c.length && z < c.length && c[x][z]) return true;
        }
        return false;
    }

    public static BlockState mossy(Random rnd) {
        int k = rnd.nextInt(5);
        return k < 2 ? st(Blocks.MOSSY_STONE_BRICKS) : k == 2 ? st(Blocks.MOSSY_COBBLESTONE) : k == 3 ? st(Blocks.CRACKED_STONE_BRICKS) : st(Blocks.STONE);
    }

    /** Grass, ferns and wildflowers on the slopes. */
    public static void cover(ServerLevel sl, int x, int y, int z, Random rnd) {
        int k = rnd.nextInt(100);
        BlockState b = k < 34 ? st(Blocks.GRASS) : k < 40 ? st(Blocks.FERN) : k < 41 ? st(Blocks.CORNFLOWER) : k < 42 ? st(Blocks.OXEYE_DAISY)
                : k < 43 ? st(Blocks.DANDELION) : k < 44 ? st(Blocks.AZURE_BLUET) : k < 45 ? st(Blocks.POPPY) : null;
        if (b != null) set(sl, x, y, z, b);
    }

    public static void oak(ServerLevel sl, int x, int g, int z, Random rnd) {
        BlockState leaf = st(Blocks.OAK_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        int h = 4 + rnd.nextInt(2);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = h - 2; dy <= h + 1; dy++) {
            int rr = dx * dx + dz * dz + (dy > h ? 2 : 0);
            if (rr <= 5 && !(Math.abs(dx) == 2 && Math.abs(dz) == 2 && rnd.nextBoolean())) set(sl, x + dx, g + dy, z + dz, leaf);
        }
        for (int y = 0; y < h; y++) set(sl, x, g + y, z, st(Blocks.OAK_LOG));
    }

    // ================================================================== Arc IV ch5: Emberfall Ridge
    public static final double[] RIDGE_SPAWN = {0, 0, 30}, RIDGE_ILSA = {0, 6, -3}, RIDGE_CORVIN = {3, 5, 4};

    /** Emberfall Ridge: a long grass ridge above Lanternmere, an old log palisade along its crest (broken in places),
     *  the village's watch-fires on posts, rocks and pines. Where the party holds Ilsa's light while the Maw tastes it. */
    public static void ridge(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int R = 40;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.5) continue;
            int x = ox + dx, z = oz + dz, h = ridgeH(dx, dz);
            for (int y = -2; y <= 20; y++) set(sl, x, Y + y, z, air);
            for (int y = -6; y < h; y++) set(sl, x, Y + y, z, y < h - 3 ? (rnd.nextInt(6) == 0 ? st(Blocks.ANDESITE) : st(Blocks.STONE)) : st(Blocks.DIRT));
            set(sl, x, Y + h - 1, z, rnd.nextInt(9) == 0 ? st(Blocks.COARSE_DIRT) : rnd.nextInt(25) == 0 ? st(Blocks.STONE) : st(Blocks.GRASS_BLOCK));
            if (r < R - 2 && Math.abs(dz + 3) > 4) cover(sl, x, Y + h, z, rnd);
            if (r > R - 1.5) for (int y = 0; y <= 14; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        // the palisade along the crest (north side), with gaps where it has fallen
        for (int dx = -30; dx <= 30; dx++) {
            if (Math.abs(dx) < 3 || rnd.nextInt(7) == 0) continue;
            int z = -9, h = ridgeH(dx, z);
            int tall = 3 + (dx % 2 == 0 ? 1 : 0) - (rnd.nextInt(5) == 0 ? 2 : 0);
            for (int y = 0; y < tall; y++) set(sl, ox + dx, Y + h + y, oz + z, st(Blocks.SPRUCE_LOG));
        }
        // watch-fires: stone braziers with a glowing heart, on the crest
        for (int dx = -24; dx <= 24; dx += 12) {
            int z = -6, h = ridgeH(dx, z);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) set(sl, ox + dx + a, Y + h, oz + z + b, (a == 0 && b == 0) ? st(Blocks.SHROOMLIGHT) : st(Blocks.STONE_BRICK_WALL));
            set(sl, ox + dx, Y + h - 1, oz + z, st(Blocks.STONE_BRICKS));
        }
        // the watch-post at the middle: a lantern on a tall post where Ilsa stands
        int h0 = ridgeH(0, -3);
        for (int y = 0; y < 4; y++) set(sl, ox + 2, Y + h0 + y, oz - 5, st(Blocks.SPRUCE_FENCE));
        set(sl, ox + 2, Y + h0 + 4, oz - 5, st(Blocks.LANTERN));
        // pines and rocks on the slopes
        for (int i = 0; i < 16; i++) {
            int tx = -34 + rnd.nextInt(68), tz = (rnd.nextBoolean() ? 1 : -1) * (12 + rnd.nextInt(18));
            if (Math.sqrt(tx * tx + tz * tz) > R - 4 || Math.abs(tx) < 5 && tz > 0) continue;
            int g = Y + ridgeH(tx, tz);
            if (rnd.nextInt(3) == 0) { for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) set(sl, ox + tx + a, g + (a + b == 0 ? 1 : 0), oz + tz + b, st(Blocks.MOSSY_COBBLESTONE)); continue; }
            BlockState leaf = st(Blocks.SPRUCE_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
            int hh = 6 + rnd.nextInt(3);
            for (int y = 2; y <= hh; y++) { int rr = Math.max(0, (hh - y) / 2); for (int a = -rr; a <= rr; a++) for (int b = -rr; b <= rr; b++) if (Math.abs(a) + Math.abs(b) <= rr + 1) set(sl, ox + tx + a, g + y, oz + tz + b, leaf); }
            for (int y = 0; y < hh - 1; y++) set(sl, ox + tx, g + y, oz + tz, st(Blocks.SPRUCE_LOG));
            set(sl, ox + tx, g + hh + 1, oz + tz, leaf);
        }
        // the road up from Lanternmere (south)
        for (int dz = 2; dz <= 37; dz++) for (int dx = -1; dx <= 1; dx++) set(sl, ox + dx, Y + ridgeH(dx, dz) - 1, oz + dz, rnd.nextInt(4) == 0 ? st(Blocks.COARSE_DIRT) : st(Blocks.DIRT_PATH));
    }

    public static int ridgeH(int dx, int dz) {
        double crest = 6 * Math.exp(-Math.pow((dz + 3 + 3 * Math.sin(dx * 0.12)) / 11.0, 2));   // the crest wanders
        double roll = 1.0 * Math.sin(dx * 0.17 + dz * 0.11) + 0.6 * Math.sin(dx * 0.41 + dz * 0.2) + 0.5 * Math.sin(dz * 0.33 - dx * 0.07);
        return (int) Math.max(0, Math.round(crest + roll * Math.min(1, Math.abs(dz + 3) / 4.0 + 0.3)));
    }

    // ================================================================== Arc IV ch6: the Last Light
    public static final double[] HEART_SPAWN = {0, 0, 16}, HEART_ILSA = {0, 0, 2}, HEART_CORVIN = {4, 0, 14}, MAW = {0, 3.5, -16};
    public static final int ARENA = 22;

    /** The Last Light: the crater's heart-stone, lifted into a starless dark - a floating disc (R 22) of pale stone with
     *  a star of light in its floor and eight white-fire pillars round it, inside a vast black hollow where the last
     *  few stars still burn on one side. */
    public static void heart(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int S = 46, CY = Y + 4;
        for (int dx = -S; dx <= S; dx++) for (int dz = -S; dz <= S; dz++) for (int dy = -S; dy <= S; dy++) {   // the dark: a hollow shell
            double d = Math.sqrt(dx * dx + dz * dz + dy * dy);
            if (d > S + 0.5) continue;
            BlockPos at = new BlockPos(ox + dx, CY + dy, oz + dz);
            if (d > S - 1) sl.setBlock(at, dz < -10 && dy > 4 && rnd.nextInt(70) == 0 ? st(Blocks.SEA_LANTERN) : st(Blocks.BLACK_CONCRETE), 2);   // a last few stars, on the Maw's side
            else if (!sl.getBlockState(at).isAir()) sl.setBlock(at, air, 2);
        }
        for (int dx = -ARENA; dx <= ARENA; dx++) for (int dz = -ARENA; dz <= ARENA; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > ARENA + 0.5) continue;
            int x = ox + dx, z = oz + dz;
            double a = Math.atan2(dz, dx), ph = ((a + Math.PI / 2) / (Math.PI * 2 / 5)) % 1.0;
            if (ph < 0) ph += 1;
            double arm = Math.abs(ph - 0.5) * 2;
            boolean star = r < 9 * (0.36 + 0.64 * arm * arm) && r > 9 * (0.36 + 0.64 * arm * arm) - 1.2;
            set(sl, x, Y - 1, z, r < 1.5 || star ? st(Blocks.SEA_LANTERN) : r > ARENA - 1.2 ? st(Blocks.POLISHED_DEEPSLATE) : rnd.nextInt(6) == 0 ? st(Blocks.SMOOTH_STONE) : st(Blocks.CALCITE));
            int depth = 2 + (int) ((ARENA + 1 - r) * 0.65) + rnd.nextInt(2);   // the underside: a cone of rock torn up with it
            for (int d = 2; d <= depth; d++) set(sl, x, Y - d, z, d < 4 ? st(Blocks.CALCITE) : rnd.nextInt(3) == 0 ? st(Blocks.BLACKSTONE) : st(Blocks.TUFF));
            if (r > ARENA - 0.8) for (int y = 0; y <= 12; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        for (int i = 0; i < 8; i++) {   // the white-fire pillars: the light you hold
            double a = i * Math.PI / 4 + Math.PI / 8;
            int px = ox + (int) Math.round(Math.cos(a) * 16), pz = oz + (int) Math.round(Math.sin(a) * 16);
            for (int y = 0; y < 5; y++) set(sl, px, Y + y, pz, y == 0 ? st(Blocks.CHISELED_QUARTZ_BLOCK) : st(Blocks.QUARTZ_PILLAR));
            set(sl, px, Y + 5, pz, st(Blocks.SEA_LANTERN));
            set(sl, px, Y + 6, pz, st(Blocks.END_ROD));
        }
    }

    // ================================================================== the Fallen Star's crater
    public static void crater(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int R = 44, C = 24;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.5) continue;
            int x = ox + dx, z = oz + dz;
            for (int y = -8; y <= 26; y++) set(sl, x, Y + y, z, air);
            int floor = r < C ? -(int) Math.round(6 * (1 - (r / C) * (r / C))) : r < C + 3 ? 1 : 0;   // the bowl, its thrown-up rim
            BlockState top = r < 4 ? st(Blocks.SHROOMLIGHT) : r < 8 ? (rnd.nextInt(3) == 0 ? st(Blocks.CALCITE) : st(Blocks.SMOOTH_BASALT))
                    : r < C ? (rnd.nextInt(5) == 0 ? st(Blocks.CALCITE) : rnd.nextBoolean() ? st(Blocks.BLACKSTONE) : st(Blocks.BASALT))
                    : StoryStage.ash(dx, dz, rnd);
            set(sl, x, Y - 1 + floor, z, top);
            int depth = 3 + (int) ((R + 1 - r) * 0.4) + rnd.nextInt(2);
            for (int d = 2; d <= depth + 6; d++) set(sl, x, Y + floor - d, z, d < 4 ? st(Blocks.TUFF) : rnd.nextInt(3) == 0 ? st(Blocks.BLACKSTONE) : st(Blocks.DEEPSLATE));
            if (r > 4 && r < C - 2 && rnd.nextInt(40) == 0) set(sl, x, Y + floor, z, st(Blocks.END_ROD));   // little white flames down the slope
            if (r > R - 1.5) for (int y = 0; y <= 12; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        // the heart: where it struck - white glass and light, still too bright to look at
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(sl, ox + dx, Y - 7, oz + dz, st(Blocks.SEA_LANTERN));
        set(sl, ox, Y - 6, oz, st(Blocks.WHITE_STAINED_GLASS)); set(sl, ox, Y - 5, oz, st(Blocks.END_ROD));
        // fragments of the star, hanging in the air over the bowl
        for (int i = 0; i < 11; i++) {
            double a = i * Math.PI * 2 / 11 + rnd.nextDouble() * 0.4, rr = 6 + rnd.nextDouble() * 15;
            int fx = ox + (int) (Math.cos(a) * rr), fz = oz + (int) (Math.sin(a) * rr), fy = Y + 4 + rnd.nextInt(9);
            int n = 1 + rnd.nextInt(3);
            for (int k = 0; k < n; k++) {
                int bx = fx + rnd.nextInt(2), by = fy + rnd.nextInt(2), bz = fz + rnd.nextInt(2);
                set(sl, bx, by, bz, rnd.nextInt(3) == 0 ? st(Blocks.SEA_LANTERN) : rnd.nextBoolean() ? st(Blocks.CALCITE) : st(Blocks.WHITE_STAINED_GLASS));
            }
        }
        // the road in from the south, and dead trees round the rim
        for (int dz = C + 2; dz <= R - 2; dz++) for (int dx = -1; dx <= 1; dx++) set(sl, ox + dx, Y - 1, oz + dz, rnd.nextBoolean() ? st(Blocks.GRAVEL) : st(Blocks.PACKED_MUD));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + rnd.nextDouble() * 0.3;
            int x = ox + (int) Math.round(Math.cos(a) * (C + 9)), z = oz + (int) Math.round(Math.sin(a) * (C + 9));
            if (Math.abs(x - ox) < 4 && z > oz) continue;
            int h = 4 + rnd.nextInt(3);
            for (int y = 0; y < h; y++) set(sl, x, Y + y, z, st(Blocks.DARK_OAK_LOG));
            set(sl, x, Y + h, z, st(Blocks.DARK_OAK_FENCE));
        }
    }
}
