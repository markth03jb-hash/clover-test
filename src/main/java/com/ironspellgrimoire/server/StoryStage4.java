package com.ironspellgrimoire.server;

import static com.ironspellgrimoire.server.StoryStage.Y;
import static com.ironspellgrimoire.server.StoryStage.set;
import static com.ironspellgrimoire.server.StoryStage.st;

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

    static final double[] LANTERN_SPAWN = {0, 0, 30}, CORVIN = {2, 0, 24}, ILSA = {0, 0, 2}, MAREN = {-3, 0, 22};
    /** The star scorches in Lanternmere (each a five-pointed burn with a cold white fire at its heart). */
    static final int[][] SCORCHES = {{-14, -6}, {13, -10}, {0, -22}};
    static final double[] CRATER_SPAWN = {0, 0, 34}, HEART = {0, -5, 0}, SEDGE = {-3, 0, 31};

    // ================================================================== Lanternmere
    static void lanternmere(ServerLevel sl, int ox, int oz, Random rnd) {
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
    static void starScorch(ServerLevel sl, int cx, int cz, int R, Random rnd) {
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
    static final double[] HILL_SPAWN = {0, 0, 30}, HILL_ILSA = {0, 8, -2}, HILL_CORVIN = {3, 0, 22};

    /**
     * The Broken Hill: a round green hill rising to a top 8 blocks up, split down the middle by the star (a dark crack
     * with white fire in it), a broken ring of standing stones on the top (one fallen), a lone dead tree.
     */
    static void brokenHill(ServerLevel sl, int ox, int oz, Random rnd) {
        BlockState air = st(Blocks.AIR);
        int R = 40, TOP = 8;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > R + 0.5) continue;
            int x = ox + dx, z = oz + dz;
            for (int y = -2; y <= 22; y++) set(sl, x, Y + y, z, air);
            double k = Math.max(0, 1 - r / 30.0);
            int h = (int) Math.round(TOP * (k * k * (3 - 2 * k)));   // a smooth rounded hill
            boolean crack = Math.abs(dx + Math.sin(dz * 0.35) * 1.5) < 1.2 && dz < 18 && dz > -22;
            for (int y = -6; y < h; y++) set(sl, x, Y + y, z, y < h - 3 ? st(Blocks.STONE) : st(Blocks.DIRT));
            if (crack && h > 1) {   // the split: down into the hill, white fire at the bottom
                for (int y = Math.max(-1, h - 5); y < h; y++) set(sl, x, Y + y, z, air);
                set(sl, x, Y + Math.max(-1, h - 5) - 1, z, st(Blocks.SEA_LANTERN));
                if (rnd.nextInt(3) == 0) set(sl, x, Y + Math.max(-1, h - 5), z, st(Blocks.END_ROD));
            } else set(sl, x, Y + h - 1, z, rnd.nextInt(10) == 0 ? st(Blocks.COARSE_DIRT) : st(Blocks.GRASS_BLOCK));
            if (r > R - 1.5) for (int y = 0; y <= 14; y++) set(sl, x, Y + y, z, st(Blocks.BARRIER));
        }
        // the ring of standing stones on the top (one has fallen)
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9;
            int sx = ox + (int) Math.round(Math.cos(a) * 7), sz = oz + (int) Math.round(Math.sin(a) * 7);
            if (Math.abs(sx - ox) <= 2 && sz < oz + 2 && sz > oz - 9) continue;   // not over the crack
            int ground = Y + TOP - 1;
            if (i == 4) { for (int d = 0; d < 4; d++) set(sl, sx + d, ground + 1, sz, st(Blocks.SMOOTH_STONE)); continue; }   // fallen
            int hh = 3 + rnd.nextInt(3);
            for (int y = 1; y <= hh; y++) set(sl, sx, ground + y, sz, y == hh && rnd.nextBoolean() ? st(Blocks.CRACKED_STONE_BRICKS) : st(Blocks.STONE_BRICKS));
        }
        // a lone dead tree, below the top
        int tx = ox - 14, tz = oz + 6;
        int g = Y;
        for (int y = TOP + 1; y >= -1; y--) if (!sl.getBlockState(new net.minecraft.core.BlockPos(tx, Y + y, tz)).isAir()) { g = Y + y + 1; break; }
        for (int y = 0; y < 6; y++) set(sl, tx, g + y, tz, st(Blocks.DARK_OAK_LOG));
        set(sl, tx + 1, g + 4, tz, st(Blocks.DARK_OAK_FENCE)); set(sl, tx - 1, g + 5, tz, st(Blocks.DARK_OAK_FENCE)); set(sl, tx - 2, g + 6, tz, st(Blocks.DARK_OAK_FENCE));
        // a path up from the south
        for (int dz = 6; dz <= 34; dz++) for (int dx = 2; dx <= 3; dx++) {
            int x = ox + dx, z = oz + dz;
            for (int y = TOP; y >= -1; y--) if (!sl.getBlockState(new net.minecraft.core.BlockPos(x, Y + y, z)).isAir()) { set(sl, x, Y + y, z, st(Blocks.DIRT_PATH)); break; }
        }
    }

    // ================================================================== the Fallen Star's crater
    static void crater(ServerLevel sl, int ox, int oz, Random rnd) {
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
