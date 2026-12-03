package com.ironspellgrimoire.client;

import com.ironspellgrimoire.server.progression.BookTree;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * The exclusive tree of the Vector, Quiet Fuse or Foreseen grimoire (server/BookTree), each drawn its own way:
 *   The Vector Field  white and cyan on slate: a field of small arrows that turn toward the pointer; nodes are diamonds,
 *                     the paths between them arrows.
 *   The Fuse Board    rose on charcoal plum: bubbles drift up behind; nodes are round charges with a fuse, lit when
 *                     learned, and a spark runs along every learned path.
 *   The Sightlines    ice-white on deep navy: a star chart turning slowly behind; nodes are eyes - shut, half-open
 *                     when you can learn them, open when learned; the paths are dotted.
 * Point at a node to read it, click to learn it. The header has the growth level, its bar and the points to spend; the
 * panel has the node, and at its foot Unlearn All (free, once every five minutes - click twice).
 */
public class BookTreeScreen extends Screen {
    /** For the screenshots: the node shown as pointed at (null: follow the mouse). */
    public static String forceHover;
    private int ticks;
    private String hover, sel;
    private boolean confirm;
    private int x0, y0, W, H, bx0, by0, bw, bh, cellW, cellH, cols, rows;
    /** How far the board is scrolled (a tree bigger than the window - the Bond Tree - is dragged or wheeled about). */
    private double scrollX, scrollY;
    private boolean dragging, centred;

    public BookTreeScreen() { super(Component.literal("Grimoire Tree")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { ticks++; if (BookTreeClient.book < 0) onClose(); }

    static ResourceLocation icon(String key) { return new ResourceLocation("iron_spell_grimoire", "textures/gui/spell_icons/" + key + ".png"); }

    private void layout() {
        W = Math.min(452, width - 12); H = Math.min(262, height - 10);
        x0 = (width - W) / 2; y0 = (height - H) / 2;
        bx0 = x0 + 8; by0 = y0 + 34; bw = W - 150 - 16; bh = H - 34 - 10;
        cols = 9; rows = 7;
        int b = BookTreeClient.book;
        if (b >= 0) for (BookTree.Node n : shown(b)) { cols = Math.max(cols, n.x() + 1); rows = Math.max(rows, n.y() + 1); }
        cellW = Math.max(bw / cols, 30); cellH = Math.max(bh / rows, 30);
        scrollX = Math.max(0, Math.min(scrollX, maxX())); scrollY = Math.max(0, Math.min(scrollY, maxY()));
    }
    /** The board's nodes, without the ones still sealed (the Wind Grimoire's Stellar branch before its Stellar Half opens). */
    private static List<BookTree.Node> shown(int b) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        net.minecraft.world.item.ItemStack bk = mc.player == null ? net.minecraft.world.item.ItemStack.EMPTY : io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(mc.player);
        return BookTree.visible(b, bk == null ? net.minecraft.world.item.ItemStack.EMPTY : bk);
    }
    private double maxX() { return Math.max(0, cellW * cols - bw); }
    private double maxY() { return Math.max(0, cellH * rows - bh); }
    private double offX() { double c = cellW * cols; return c <= bw ? (bw - c) / 2.0 : -scrollX; }
    private double offY() { double c = cellH * rows; return c <= bh ? (bh - c) / 2.0 : -scrollY; }
    private double nx(BookTree.Node n) { return bx0 + offX() + cellW * (n.x() + 0.5); }
    private double ny(BookTree.Node n) { return by0 + offY() + cellH * (n.y() + 0.5); }
    private boolean onBoard(double mx, double my) { return mx >= bx0 && mx <= bx0 + bw && my >= by0 && my <= by0 + bh; }
    private double rad(BookTree.Node n) { return n.kind() == BookTree.ROOT ? 12 : n.kind() == BookTree.KEY ? 11 : 9; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int b = BookTreeClient.book;
        if (b < 0) return;
        layout();
        int[] th = BookTreeClient.THEME[b];
        int BG = th[0], PANEL = th[1], LINE = th[2], ACC = th[3], BRIGHT = th[4], DIM = th[5];
        float t = (ticks + pt) / 20f;
        List<BookTree.Node> nodes = shown(b);
        if (!centred) {   // open on the node shown (the screenshots), or on the root
            centred = true;
            BookTree.Node c = BookTree.node(b, forceHover != null ? forceHover : "root");
            if (c != null) { scrollX = cellW * (c.x() + 0.5) - bw / 2.0; scrollY = cellH * (c.y() + 0.5) - bh / 2.0; layout(); }
        }
        hover = null;
        if (onBoard(mx, my)) for (BookTree.Node n : nodes) {
            double dx = mx - nx(n), dy = my - ny(n);
            if (dx * dx + dy * dy <= (rad(n) + 3) * (rad(n) + 3)) hover = n.id();
        }
        if (forceHover != null) hover = forceHover;
        String show = hover != null ? hover : sel;

        g.fill(0, 0, width, height, 0x88000000);
        Shapes.begin(g);
        Shapes.rect(x0, y0, x0 + W, y0 + H, BG);
        // the frame
        Shapes.rect(x0, y0, x0 + W, y0 + 1.5, ACC); Shapes.rect(x0, y0 + H - 1.5, x0 + W, y0 + H, ACC);
        Shapes.rect(x0, y0, x0 + 1.5, y0 + H, ACC); Shapes.rect(x0 + W - 1.5, y0, x0 + W, y0 + H, ACC);
        Shapes.rect(x0 + W - 150, y0 + 4, x0 + W - 4, y0 + H - 4, PANEL);
        Shapes.rect(x0 + 4, y0 + 4, x0 + W - 154, y0 + 30, PANEL);
        // the growth bar
        float[] nx = BookTree.toNext(BookTreeClient.xp);
        double barX = x0 + 78, barW = W - 154 - 84;
        Shapes.rect(barX, y0 + 20, barX + barW, y0 + 24, Shapes.alpha(LINE, 1f));
        Shapes.rect(barX, y0 + 20, barX + barW * Math.min(1, nx[0] / Math.max(1, nx[1])), y0 + 24, ACC);
        Shapes.end();
        g.enableScissor(bx0, by0, bx0 + bw, by0 + bh);
        Shapes.begin(g);
        background(b, t, mx, my, ACC, BRIGHT);
        // the paths
        for (BookTree.Node n : nodes)
            for (String q : n.req()) {
                BookTree.Node p = BookTree.node(b, q);
                if (p == null) continue;
                boolean lit = BookTreeClient.rank(n.id()) > 0 && BookTreeClient.rank(p.id()) > 0;
                path(b, nx(p), ny(p), nx(n), ny(n), rad(p), rad(n), lit, t, lit ? ACC : LINE, BRIGHT);
            }
        // the keystone pairs: a bar between the two sides
        for (BookTree.Node n : nodes)
            if (n.kind() == BookTree.KEY && n.excl() != null && n.id().compareTo(n.excl()) < 0) {
                BookTree.Node o = BookTree.node(b, n.excl());
                Shapes.dashed(nx(n) + rad(n) + 2, ny(n), nx(o) - rad(o) - 2, ny(o), 1, 3, Shapes.alpha(DIM, 0.8f));
            }
        // the nodes
        for (BookTree.Node n : nodes) node(b, n, t, n.id().equals(show), BG, LINE, ACC, BRIGHT, DIM);
        Shapes.end();

        // icons and ranks
        for (BookTree.Node n : nodes) {
            int r = BookTreeClient.rank(n.id());
            if (!n.icon().isEmpty()) {   // every node has its own picture now (tools/tree_node_icons.py)
                int s = n.kind() == BookTree.ROOT || n.kind() == BookTree.KEY ? 14 : 10;
                if (b == BookTree.FORESEEN && r == 0) continue;   // a shut eye shows nothing
                g.setColor(1f, 1f, 1f, r > 0 ? 1f : 0.45f);
                g.blit(icon(n.icon()), (int) nx(n) - s / 2, (int) ny(n) - s / 2, s, s, 0, 0, 64, 64, 64, 64);
                g.setColor(1f, 1f, 1f, 1f);
            }
            if (n.ranks() > 1 && nx(n) > 10 && nx(n) < width - 10) g.drawCenteredString(font, r + "/" + n.ranks(), (int) nx(n), (int) (ny(n) + rad(n) + 1), r > 0 ? BRIGHT : DIM);   // (not for a node scrolled off the side)
        }
        g.disableScissor();
        if (maxX() > 0 || maxY() > 0) {   // the board is bigger than its window: say how to move it, and show where you are
            g.drawString(font, "drag or scroll to look round", bx0 + 3, by0 + bh - 10, Shapes.alpha(DIM, 0.9f));
            g.fill(bx0 + bw - 3, by0 + (int) (bh * scrollY / (cellH * rows)), bx0 + bw - 1, by0 + (int) (bh * (scrollY + bh) / (cellH * rows)), Shapes.alpha(ACC, 0.7f));
        }

        // the header
        g.drawString(font, BookTree.TREE[b], x0 + 10, y0 + 8, BRIGHT);
        g.drawString(font, "Level " + BookTreeClient.level() + (BookTreeClient.level() >= BookTree.MAX_LEVEL ? " (max)" : ""), x0 + 10, y0 + 19, ACC);
        String pts = BookTreeClient.free() + " / " + BookTreeClient.points + " points";
        g.drawString(font, pts, x0 + W - 158 - font.width(pts), y0 + 8, BookTreeClient.free() > 0 ? BRIGHT : DIM);

        // the panel
        int px = x0 + W - 144, py = y0 + 10, pw = 136;
        BookTree.Node n = show == null ? null : BookTree.node(b, show);
        if (n == null) {
            py = para(g, px, py, pw, "Point at a node to read it; click to learn it.", DIM);
            py = para(g, px, py + 6, pw, BookTree.GROWTH[b] + ": " + (int) BookTreeClient.xp + ".", BRIGHT);
            py = para(g, px, py + 6, pw, "Points come from your " + BookTree.TREE[b] + " level (" + BookTree.GROWTH[b].toLowerCase() + ") and two for each mastery level.", DIM);
            py = para(g, px, py + 6, pw, "Keystones come in pairs: take one side, never both.", DIM);
            para(g, px, py + 6, pw, "G opens the wheel; its centre opens this tree.", DIM);
        } else {
            int r = BookTreeClient.rank(n.id());
            g.drawString(font, n.name(), px, py, BRIGHT); py += 11;
            String kind = switch (n.kind()) { case BookTree.STAT -> "Stat"; case BookTree.PASSIVE -> "Passive"; case BookTree.SKILL -> "Page upgrade";
                case BookTree.WHEEL -> "G-wheel ability"; case BookTree.KEY -> "Keystone"; default -> "The root"; };
            g.drawString(font, kind + (n.ranks() > 1 ? "  -  rank " + r + "/" + n.ranks() : "") + (n.kind() == BookTree.ROOT ? "" : "  -  " + n.cost() + " pt" + (n.cost() > 1 ? "s" : "")), px, py, ACC); py += 13;
            py = para(g, px, py, pw, n.desc(), BRIGHT);
            if (n.excl() != null) py = para(g, px, py + 4, pw, "Shuts: " + BookTree.node(b, n.excl()).name(), DIM);
            String why = BookTreeClient.blocked(n);
            para(g, px, py + 6, pw, why == null ? "Click to learn." : why, why == null ? ACC : DIM);
        }
        // the Treasure Grimoire's relic slots (the Relics branch opens them; click a set relic to take it out)
        if (b == BookTree.TREASURE) relicSlots(g, px, y0 + H - 50, mx, my, LINE, ACC, DIM);
        // Unlearn All
        int ux = px, uy = y0 + H - 22;
        boolean onU = mx >= ux && mx <= ux + pw && my >= uy && my <= uy + 14;
        g.fill(ux, uy, ux + pw, uy + 14, onU ? Shapes.alpha(ACC, 0.35f) : Shapes.alpha(LINE, 0.6f));
        String ul = BookTreeClient.respec > 0 ? "Unlearn All in " + (BookTreeClient.respec + 19) / 20 + " s" : confirm ? "Click again: unlearn all" : "Unlearn All (free)";
        g.drawCenteredString(font, ul, ux + pw / 2, uy + 3, BookTreeClient.respec > 0 ? DIM : BRIGHT);
    }

    static net.minecraft.world.item.ItemStack relic(int idx) {
        if (idx < 0 || idx >= com.ironspellgrimoire.server.grimoire.VaultRelics.ALL.length) return net.minecraft.world.item.ItemStack.EMPTY;
        return new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation("iron_spell_grimoire", com.ironspellgrimoire.server.grimoire.VaultRelics.ALL[idx])));
    }

    private int relicAt(int px, int ry, double mx, double my) {
        for (int i = 0; i < 3; i++) { int sx = px + 46 + i * 30; if (mx >= sx && mx <= sx + 20 && my >= ry && my <= ry + 20) return i; }
        return -1;
    }

    private void relicSlots(GuiGraphics g, int px, int ry, int mx, int my, int LINE, int ACC, int DIM) {
        int[] x = BookTreeClient.extra;
        int open = x.length > 2 ? x[2] : 0;
        g.drawString(font, "Relics", px, ry + 6, ACC);
        int on = relicAt(px, ry, mx, my);
        net.minecraft.world.item.ItemStack tip = null;
        for (int i = 0; i < 3; i++) {
            int sx = px + 46 + i * 30;
            boolean unlocked = i < open;
            int idx = x.length > 3 + i ? x[3 + i] : -1;
            g.fill(sx - 1, ry - 1, sx + 21, ry + 21, unlocked ? Shapes.alpha(ACC, on == i ? 0.9f : 0.55f) : Shapes.alpha(LINE, 0.5f));
            g.fill(sx, ry, sx + 20, ry + 20, unlocked ? 0xE0100A02 : 0xC0000000);
            if (!unlocked) { g.drawCenteredString(font, "x", sx + 10, ry + 6, DIM); continue; }
            net.minecraft.world.item.ItemStack st = relic(idx);
            if (!st.isEmpty()) { g.renderItem(st, sx + 2, ry + 2); if (on == i) tip = st; }
        }
        if (tip != null) g.renderComponentTooltip(font, List.of(tip.getHoverName(), Component.literal("Click to take it out").withStyle(net.minecraft.ChatFormatting.GRAY)), mx, my);
    }

    private int para(GuiGraphics g, int x, int y, int w, String s, int col) {
        for (FormattedCharSequence l : font.split(Component.literal(s), w)) { g.drawString(font, l, x, y, col); y += 10; }
        return y;
    }

    // ------------------------------------------------------------------ each book's look
    private void background(int b, float t, int mx, int my, int acc, int bright) {
        if (b == BookTree.VECTOR) {
            for (int x = bx0 + 6; x < bx0 + bw; x += 18)
                for (int y = by0 + 4; y < by0 + bh; y += 18) {
                    double a = Math.atan2(my - y, mx - x) + Math.sin(t * 1.3 + x * 0.04 + y * 0.03) * 0.35;
                    Shapes.line(x - Math.cos(a) * 4, y - Math.sin(a) * 4, x + Math.cos(a) * 3, y + Math.sin(a) * 3, 0.8, Shapes.alpha(acc, 0.18f));
                    Shapes.arrowHead(x + Math.cos(a) * 4, y + Math.sin(a) * 4, a, 2.2, Shapes.alpha(acc, 0.22f));
                }
        } else if (b == BookTree.BOUND) {   // salt drifting down, and the faint seams of a blade
            Random r = new Random(13);
            for (int i = 0; i < 46; i++) {
                double sx = bx0 + r.nextDouble() * bw + Math.sin(t * 0.7 + i) * 4, sp = 4 + r.nextDouble() * 7;
                double sy = by0 + ((r.nextDouble() * bh + t * sp) % bh);
                Shapes.rect(sx, sy, sx + 1.2, sy + 1.2, Shapes.alpha(bright, 0.25f + 0.2f * (i % 3)));
            }
            for (int k = 0; k < 3; k++) {
                double yy = by0 + bh * (0.25 + 0.3 * k);
                Shapes.line(bx0, yy + 30, bx0 + bw, yy - 30, 0.7, Shapes.alpha(acc, 0.12f));
            }
        } else if (b == BookTree.OMEN) {   // ink blots spreading and fading, a few black feathers... no - footprints walking across
            Random r = new Random(21);
            for (int i = 0; i < 14; i++) {
                double bx = bx0 + r.nextDouble() * bw, by = by0 + r.nextDouble() * bh, ph = (t * 0.15 + r.nextDouble()) % 1.0;
                Shapes.disc(bx, by, 2 + ph * 9, Shapes.alpha(0xFF000000, 0.35f * (float) (1 - ph)));
                Shapes.ring(bx, by, 1.5 + ph * 9, 2.2 + ph * 9, Shapes.alpha(acc, 0.12f * (float) (1 - ph)));
            }
            for (int k = 0; k < 3; k++) {   // a trail of prints crossing the board
                double yy = by0 + bh * (0.2 + 0.3 * k), off = (t * 12 + k * 90) % (bw + 80) - 40;
                for (int j = 0; j < 6; j++) {
                    double fx = bx0 + off - j * 16, fy = yy + (j % 2 == 0 ? -3 : 3);
                    if (fx > bx0 && fx < bx0 + bw) { Shapes.disc(fx, fy, 2.2, Shapes.alpha(acc, 0.14f * (6 - j) / 6f)); Shapes.disc(fx - 3, fy, 1.4, Shapes.alpha(acc, 0.12f * (6 - j) / 6f)); }
                }
            }
        } else if (b == BookTree.WIND) {   // wind: long pale streaks blowing across the board
            Random r = new Random(41);
            for (int i = 0; i < 26; i++) {
                double y = by0 + r.nextDouble() * bh, len = 20 + r.nextDouble() * 60, sp = 30 + r.nextDouble() * 50;
                double x = bx0 + ((r.nextDouble() * (bw + len) + t * sp) % (bw + len)) - len;
                double wav = Math.sin(t * 1.5 + i) * 3;
                Shapes.line(Math.max(bx0, x), y + wav, Math.min(bx0 + bw, x + len), y - wav, 0.8, Shapes.alpha(acc, 0.12f + 0.1f * (i % 3)));
            }
        } else if (b == BookTree.OVERDRIVE) {   // a heart monitor: a trace running across the board, beating
            for (int k = 0; k < 3; k++) {
                double yy = by0 + bh * (0.22 + 0.28 * k), head = (t * 60 + k * 120) % (bw + 60);
                double px = bx0, py = yy;
                for (int x = 0; x <= (int) bw; x += 3) {
                    double ph = (x + k * 70) % 90, yv = ph > 40 && ph < 44 ? -14 : ph >= 44 && ph < 48 ? 10 : ph > 56 && ph < 64 ? -3 : 0;
                    double nx = bx0 + x, ny = yy + yv, behind = head - x;
                    if (behind >= 0 && behind < 160) Shapes.line(px, py, nx, ny, 1, Shapes.alpha(acc, 0.28f * (float) (1 - behind / 160)));
                    px = nx; py = ny;
                }
            }
        } else if (b == BookTree.TREASURE) {   // golden ripples opening and closing across the board
            Random r = new Random(61);
            for (int i = 0; i < 10; i++) {
                double cx = bx0 + r.nextDouble() * bw, cy = by0 + r.nextDouble() * bh, ph = (t * 0.25 + r.nextDouble()) % 1.0;
                for (int k = 0; k < 3; k++) { double rr = 3 + (ph + k * 0.33) % 1.0 * 14; Shapes.ring(cx, cy, rr, rr + 0.8, Shapes.alpha(acc, 0.16f * (float) (1 - (ph + k * 0.33) % 1.0))); }
            }
        } else if (b == BookTree.SLASH) {   // hair-thin cuts flashing across the board, then splitting
            Random r = new Random(71);
            for (int i = 0; i < 14; i++) {
                double ph = (t * 0.5 + r.nextDouble()) % 1.0, x = bx0 + r.nextDouble() * bw, y = by0 + r.nextDouble() * bh, len = 20 + r.nextDouble() * 50, a = r.nextDouble() * Math.PI;
                double dx = Math.cos(a) * len / 2, dy = Math.sin(a) * len / 2, sp = ph * 3;
                float al = 0.3f * (float) (1 - ph);
                Shapes.line(x - dx, y - dy - sp, x + dx, y + dy - sp, 0.8, Shapes.alpha(acc, al));
                Shapes.line(x - dx, y - dy + sp, x + dx, y + dy + sp, 0.8, Shapes.alpha(acc, al));
            }
        } else if (b == BookTree.WEATHER) {   // a sky over the board: clouds drifting, and rain slanting down out of them
            Random r = new Random(51);
            for (int i = 0; i < 6; i++) {
                double cx = bx0 + ((r.nextDouble() * bw + t * (4 + r.nextDouble() * 4)) % (bw + 60)) - 30, cy = by0 + 10 + r.nextDouble() * bh * 0.35;
                for (int q = 0; q < 3; q++) Shapes.disc(cx + q * 9 - 9, cy + (q == 1 ? -4 : 0), 8 + (q == 1 ? 3 : 0), Shapes.alpha(bright, 0.05f));
            }
            for (int i = 0; i < 40; i++) {
                double x = bx0 + r.nextDouble() * bw, y = by0 + ((r.nextDouble() * bh + t * (50 + r.nextDouble() * 30)) % bh);
                Shapes.line(x, y, x - 2, y + 6, 0.7, Shapes.alpha(acc, 0.18f));
            }
        } else if (b == BookTree.MERIDIAN) {   // the sun's arc: a sun climbing across the board, and its warm light
            double ph = (t * 0.03) % 1.0, sx = bx0 + bw * (0.1 + 0.8 * ph), sy = by0 + bh * (0.75 - 0.55 * Math.sin(Math.PI * ph));
            for (int k = 0; k < 4; k++) Shapes.disc(sx, sy, 30 - k * 6, Shapes.alpha(acc, 0.04f + 0.03f * k));
            Shapes.disc(sx, sy, 7, Shapes.alpha(bright, 0.5f));
            for (int k = 0; k < 12; k++) { double a = k * Math.PI / 6 + t * 0.2; Shapes.line(sx + Math.cos(a) * 10, sy + Math.sin(a) * 10, sx + Math.cos(a) * 16, sy + Math.sin(a) * 16, 1, Shapes.alpha(acc, 0.35f)); }
        } else if (b == BookTree.BLACK) {   // flakes of black torn off and drifting, and red cuts across the board
            Random r = new Random(31);
            for (int i = 0; i < 40; i++) {
                double sx = bx0 + ((r.nextDouble() * bw + t * (3 + r.nextDouble() * 6)) % bw), sy = by0 + ((r.nextDouble() * bh - t * (2 + r.nextDouble() * 4)) % bh + bh) % bh;
                double s0 = 1 + r.nextDouble() * 2.2, rot = t * (r.nextDouble() - 0.5) * 2 + i;
                Shapes.line(sx - Math.cos(rot) * s0, sy - Math.sin(rot) * s0, sx + Math.cos(rot) * s0, sy + Math.sin(rot) * s0, 1.6, Shapes.alpha(0xFF000000, 0.7f));
                if (i % 5 == 0) Shapes.disc(sx, sy, 0.7, Shapes.alpha(acc, 0.35f));
            }
            for (int k = 0; k < 3; k++) {
                double yy = by0 + bh * (0.2 + 0.32 * k), ph = (t * 0.25 + k * 0.37) % 1.0;
                Shapes.line(bx0 + bw * 0.1, yy + 26, bx0 + bw * 0.9, yy - 26, 0.8, Shapes.alpha(acc, 0.1f + 0.15f * (float) (1 - ph)));
            }
        } else if (b == BookTree.DARK) {   // night: slow rings of darkness and a crescent rising across it
            Random r = new Random(17);
            for (int i = 0; i < 12; i++) {
                double bx = bx0 + r.nextDouble() * bw, by = by0 + r.nextDouble() * bh, ph = (t * 0.1 + r.nextDouble()) % 1.0;
                Shapes.ring(bx, by, 2 + ph * 14, 3 + ph * 14, Shapes.alpha(acc, 0.12f * (float) (1 - ph)));
                Shapes.disc(bx, by, 1.5 + ph * 5, Shapes.alpha(0xFF000000, 0.3f * (float) (1 - ph)));
            }
            double mx0 = bx0 + bw * (0.15 + 0.7 * ((t * 0.02) % 1.0)), my0 = by0 + bh * 0.3;
            Shapes.disc(mx0, my0, 13, Shapes.alpha(bright, 0.12f));
            Shapes.disc(mx0 + 5, my0 - 3, 12, Shapes.alpha(0xFF07040E, 0.95f));
        } else if (b == BookTree.FUSE) {
            Random r = new Random(5);
            for (int i = 0; i < 26; i++) {
                double bx = bx0 + r.nextDouble() * bw, sp = 6 + r.nextDouble() * 10, rr = 2 + r.nextDouble() * 5;
                double by = by0 + bh - ((r.nextDouble() * bh + t * sp) % bh);
                bx += Math.sin(t + i) * 3;
                Shapes.ring(bx, by, rr - 0.8, rr, Shapes.alpha(acc, 0.25f));
                Shapes.disc(bx - rr * 0.35, by - rr * 0.35, Math.max(0.6, rr * 0.18), Shapes.alpha(bright, 0.3f));
            }
        } else {
            Random r = new Random(9);
            double cx = bx0 + bw / 2.0, cy = by0 + bh / 2.0, rot = t * 0.03;
            double[][] st = new double[40][2];
            for (int i = 0; i < st.length; i++) {
                double a = r.nextDouble() * Math.PI * 2 + rot, d = Math.sqrt(r.nextDouble()) * Math.max(bw, bh) * 0.6;
                st[i][0] = cx + Math.cos(a) * d; st[i][1] = cy + Math.sin(a) * d * 0.8;
            }
            for (int i = 0; i + 1 < st.length; i += 3) {
                if (inBoard(st[i]) && inBoard(st[i + 1]) && Math.hypot(st[i][0] - st[i + 1][0], st[i][1] - st[i + 1][1]) < 70)
                    Shapes.line(st[i][0], st[i][1], st[i + 1][0], st[i + 1][1], 0.6, Shapes.alpha(acc, 0.18f));
            }
            for (int i = 0; i < st.length; i++)
                if (inBoard(st[i])) Shapes.disc(st[i][0], st[i][1], 0.9 + (i % 3) * 0.3, Shapes.alpha(bright, 0.35f + 0.3f * (float) Math.sin(t * 2 + i)));
        }
    }
    private boolean inBoard(double[] p) { return p[0] > bx0 && p[0] < bx0 + bw && p[1] > by0 && p[1] < by0 + bh; }

    private void path(int b, double x0, double y0, double x1, double y1, double r0, double r1, boolean lit, float t, int col, int bright) {
        double dx = x1 - x0, dy = y1 - y0, l = Math.sqrt(dx * dx + dy * dy);
        if (l < 1) return;
        double ux = dx / l, uy = dy / l;
        double ax = x0 + ux * (r0 + 1), ay = y0 + uy * (r0 + 1), bx = x1 - ux * (r1 + 1), by = y1 - uy * (r1 + 1);
        if (b == BookTree.VECTOR) {
            Shapes.line(ax, ay, bx, by, lit ? 1.6 : 1, col);
            Shapes.arrowHead((ax + bx) / 2 + ux * 2, (ay + by) / 2 + uy * 2, Math.atan2(uy, ux), lit ? 3.5 : 2.6, col);
        } else if (b == BookTree.BOUND) {   // a cut: a dark line, lit crimson with a white core when learned
            Shapes.line(ax, ay, bx, by, lit ? 2.2 : 1.2, col);
            if (lit) Shapes.line(ax, ay, bx, by, 0.6, Shapes.alpha(bright, 0.8f));
        } else if (b == BookTree.OMEN) {   // a line of ink; learned, a pale thread runs in it
            Shapes.line(ax, ay, bx, by, lit ? 2.4 : 1.4, lit ? col : Shapes.alpha(col, 0.6f));
            if (lit) Shapes.line(ax, ay, bx, by, 0.7, Shapes.alpha(bright, 0.7f));
        } else if (b == BookTree.BLACK) {   // a jagged cut, red when learned
            double mx = (ax + bx) / 2 + (uy) * 3, my = (ay + by) / 2 - (ux) * 3;
            Shapes.line(ax, ay, mx, my, lit ? 2.0 : 1.1, col);
            Shapes.line(mx, my, bx, by, lit ? 2.0 : 1.1, col);
        } else if (b == BookTree.DARK) {   // a thread of darkness; learned, violet light runs along it
            Shapes.line(ax, ay, bx, by, lit ? 2.6 : 1.4, lit ? 0xFF000000 : Shapes.alpha(col, 0.6f));
            if (lit) { double f = (t * 0.4 + (x0 + y1) * 0.01) % 1.0; Shapes.line(ax, ay, bx, by, 0.8, Shapes.alpha(col, 0.8f)); Shapes.disc(ax + (bx - ax) * f, ay + (by - ay) * f, 1.6, bright); }
        } else if (b == BookTree.FUSE) {
            Shapes.line(ax, ay, bx, by, lit ? 1.8 : 1.2, col);
            if (lit) {
                double f = (t * 0.6 + (x0 + y1) * 0.01) % 1.0;
                Shapes.disc(ax + (bx - ax) * f, ay + (by - ay) * f, 1.8, bright);
            }
        } else Shapes.dashed(ax, ay, bx, by, lit ? 1.4 : 1, 2.5, col);
    }

    private void node(int b, BookTree.Node n, float t, boolean hot, int bg, int line, int acc, int bright, int dim) {
        double x = nx(n), y = ny(n), r = rad(n);
        int rank = BookTreeClient.rank(n.id());
        boolean learned = rank > 0, can = BookTreeClient.blocked(n) == null;
        float pulse = can ? 0.55f + 0.45f * (float) Math.sin(t * 5) : 1f;
        int rim = learned ? acc : can ? Shapes.alpha(bright, pulse) : dim;
        if (hot) Shapes.ring(x, y, r + 2.5, r + 4, Shapes.alpha(bright, 0.8f));
        if (b == BookTree.VECTOR) {
            Shapes.diamond(x, y, r + 1, rim);
            Shapes.diamond(x, y, r - 0.8, learned ? Shapes.alpha(acc, 0.45f) : bg);
            if (n.kind() == BookTree.KEY) Shapes.diamondRing(x, y, r + 4, 1, rim);
            if (n.kind() == BookTree.STAT || n.kind() == BookTree.PASSIVE) {
                Shapes.arrowHead(x + 1, y, 0, n.kind() == BookTree.STAT ? 3.2 : 4, learned ? bright : dim);
                if (n.kind() == BookTree.PASSIVE) Shapes.line(x - 4, y, x, y, 1.2, learned ? bright : dim);
            }
        } else if (b == BookTree.BOUND) {   // a sword guard: eight-sided, an eye in it that opens when learned
            Shapes.octagon(x, y, r + 1.2, rim);
            Shapes.octagon(x, y, r - 0.6, learned ? Shapes.alpha(acc, 0.5f) : bg);
            if (n.kind() == BookTree.KEY) { Shapes.octagon(x, y, r + 4.5, Shapes.alpha(rim, 0.5f)); Shapes.octagon(x, y, r + 3.3, bg); Shapes.octagon(x, y, r + 1.2, rim); Shapes.octagon(x, y, r - 0.6, learned ? Shapes.alpha(acc, 0.5f) : bg); }
            if (n.kind() == BookTree.STAT || n.kind() == BookTree.PASSIVE) {
                Shapes.eye(x, y, r * 0.65, learned ? 0.8 : can ? 0.4 : 0.15, learned ? 0xFF200608 : bg, learned ? bright : dim);
                if (learned) Shapes.disc(x, y, 1.6, acc);
            }
        } else if (b == BookTree.OMEN) {   // a coin: a rim, a black face, and an eye on it that opens when learned
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.4, learned ? 0xFF05060C : bg);
            Shapes.ring(x, y, r - 2.4, r - 1.6, Shapes.alpha(rim, 0.6f));
            Shapes.eye(x, y, r * 0.6, learned ? 0.85 : can ? 0.4 : 0.12, learned ? Shapes.alpha(acc, 0.4f) : bg, learned ? bright : dim);
            if (n.kind() == BookTree.KEY) { Shapes.ring(x, y, r + 3.2, r + 4.4, rim); Shapes.ring(x, y, r + 5.6, r + 6.2, Shapes.alpha(rim, 0.5f)); }
            if (n.kind() == BookTree.STAT) for (int k = 0; k < 4; k++) { double a = k * Math.PI / 2 + t; Shapes.disc(x + Math.cos(a) * (r + 2.5), y + Math.sin(a) * (r + 2.5), 0.9, learned ? bright : dim); }
        } else if (b == BookTree.WIND) {   // a disc with a swirl of wind through it
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF0A2420 : bg);
            for (int q = 0; q < 3; q++) { double a = q * 2.1 + t; Shapes.line(x + Math.cos(a) * r * 0.2, y + Math.sin(a) * r * 0.2, x + Math.cos(a + 0.9) * r * 0.75, y + Math.sin(a + 0.9) * r * 0.75, learned ? 1.4 : 1, learned ? acc : dim); }
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.OVERDRIVE) {   // a disc with a heartbeat across it; learned, it beats red
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF22060A : bg);
            int c = learned ? acc : dim;
            double w = r * 0.75;
            Shapes.line(x - w, y, x - w * 0.3, y, 1, c); Shapes.line(x - w * 0.3, y, x - w * 0.1, y - r * 0.55, 1, c);
            Shapes.line(x - w * 0.1, y - r * 0.55, x + w * 0.15, y + r * 0.45, 1, c); Shapes.line(x + w * 0.15, y + r * 0.45, x + w * 0.35, y, 1, c); Shapes.line(x + w * 0.35, y, x + w, y, 1, c);
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.TREASURE) {   // a gold coin; learned, a ripple round it
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF2A1E04 : bg);
            Shapes.ring(x, y, r * 0.35, r * 0.55, learned ? bright : dim);
            if (learned) Shapes.ring(x, y, r * 0.75, r * 0.85, acc);
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.SLASH) {   // a disc cut through; learned, the cut glows green
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF06160A : bg);
            Shapes.line(x - r * 0.7, y + r * 0.35, x + r * 0.7, y - r * 0.35, learned ? 1.4 : 1, learned ? acc : dim);
            if (learned) Shapes.line(x - r * 0.5, y + r * 0.25, x + r * 0.5, y - r * 0.25, 0.6, bright);
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.WEATHER) {   // a little cloud; learned, rain falls from it
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF0C1A30 : bg);
            int c = learned ? bright : dim;
            Shapes.disc(x - r * 0.3, y - r * 0.1, r * 0.3, c); Shapes.disc(x + r * 0.15, y - r * 0.25, r * 0.38, c); Shapes.disc(x + r * 0.4, y - r * 0.05, r * 0.25, c);
            if (learned) for (int q = 0; q < 3; q++) Shapes.line(x - r * 0.3 + q * r * 0.3, y + r * 0.3, x - r * 0.38 + q * r * 0.3, y + r * 0.6, 1, acc);
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.MERIDIAN) {   // a little sun; learned, its rays shine
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF2A1A04 : bg);
            Shapes.disc(x, y, r * 0.35, learned ? bright : dim);
            if (learned) for (int q = 0; q < 8; q++) { double a = q * Math.PI / 4; Shapes.line(x + Math.cos(a) * r * 0.5, y + Math.sin(a) * r * 0.5, x + Math.cos(a) * r * 0.8, y + Math.sin(a) * r * 0.8, 1, acc); }
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.2, r + 4.4, rim);
        } else if (b == BookTree.BLACK) {   // a black shield with a blade across it; learned, the edge burns red
            Shapes.diamond(x, y, r + 1.2, rim);
            Shapes.diamond(x, y, r - 0.6, learned ? 0xFF120406 : bg);
            Shapes.line(x - r * 0.55, y + r * 0.55, x + r * 0.55, y - r * 0.55, learned ? 1.6 : 1, learned ? acc : dim);
            if (n.kind() == BookTree.KEY) Shapes.diamondRing(x, y, r + 4, 1, rim);
            if (n.kind() == BookTree.STAT) Shapes.disc(x, y, 1.4, learned ? bright : dim);
        } else if (b == BookTree.DARK) {   // a crescent moon on a night disc; learned, it glows
            Shapes.disc(x, y, r + 1.2, rim);
            Shapes.disc(x, y, r - 0.5, learned ? 0xFF0A0614 : bg);
            Shapes.disc(x - 1.5, y, r * 0.55, learned ? Shapes.alpha(bright, 0.9f) : dim);
            Shapes.disc(x + 0.6, y - 1, r * 0.5, learned ? 0xFF0A0614 : bg);
            if (n.kind() == BookTree.KEY) { Shapes.ring(x, y, r + 3.2, r + 4.4, rim); }
        } else if (b == BookTree.FUSE) {
            Shapes.line(x + r * 0.6, y - r * 0.6, x + r * 1.05, y - r * 1.15, 1.5, rim);
            Shapes.disc(x, y, r + 0.8, rim);
            Shapes.disc(x, y, r - 0.6, learned ? Shapes.alpha(acc, 0.4f) : bg);
            if (learned) Shapes.disc(x + r * 1.1, y - r * 1.2, 1.6 + 0.6 * Math.sin(t * 9 + x), bright);
            if (n.kind() == BookTree.KEY) Shapes.ring(x, y, r + 3.5, r + 4.5, rim);
            if (n.kind() == BookTree.STAT) { Shapes.rect(x - 3, y - 0.6, x + 3, y + 0.6, learned ? bright : dim); Shapes.rect(x - 0.6, y - 3, x + 0.6, y + 3, learned ? bright : dim); }
            if (n.kind() == BookTree.PASSIVE) Shapes.ring(x, y, 2, 3, learned ? bright : dim);
        } else {
            double open = learned ? 1 : can ? 0.45 + 0.15 * Math.sin(t * 3) : 0.22;   // shut (a slit), half-open when you can learn it, open when learned
            Shapes.disc(x, y, r - 1, Shapes.alpha(line, 0.55f));
            Shapes.eye(x, y, r + 2, open, learned ? Shapes.alpha(acc, 0.35f) : bg, rim);
            if (learned && n.kind() != BookTree.SKILL && n.kind() != BookTree.WHEEL && n.kind() != BookTree.ROOT) {
                Shapes.disc(x, y, 3.2, acc); Shapes.disc(x, y, 1.4, bg);
            }
            if (n.kind() == BookTree.KEY) { Shapes.arc(x, y, r + 3, r + 4, Math.PI * 1.1, Math.PI * 1.9, rim); Shapes.arc(x, y, r + 3, r + 4, Math.PI * 0.1, Math.PI * 0.9, rim); }
        }
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && (dragging || onBoard(mx, my))) {
            dragging = true;
            scrollX -= dx; scrollY -= dy;
            layout();
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) { dragging = false; return super.mouseReleased(mx, my, button); }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (hasShiftDown()) scrollX -= delta * 24; else scrollY -= delta * 24;
        layout();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        int px = x0 + W - 144, uy = y0 + H - 22;
        if (button == 0 && mx >= px && mx <= px + 136 && my >= uy && my <= uy + 14) {
            if (BookTreeClient.respec > 0) return true;
            if (confirm) { BookTreeClient.send(2, 0, null); confirm = false; } else confirm = true;
            return true;
        }
        if (button == 0 && BookTreeClient.book == BookTree.TREASURE) {
            int i = relicAt(px, y0 + H - 50, mx, my);
            int[] x = BookTreeClient.extra;
            if (i >= 0 && x.length > 3 + i && x[3 + i] >= 0) { BookTreeClient.send(4, i, null); return true; }
        }
        confirm = false;
        if (button == 0 && hover != null) {
            sel = hover;
            BookTree.Node n = BookTree.node(BookTreeClient.book, hover);
            if (n != null && BookTreeClient.blocked(n) == null) BookTreeClient.send(1, 0, n.id());
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
