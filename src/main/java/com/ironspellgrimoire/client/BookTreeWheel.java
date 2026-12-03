package com.ironspellgrimoire.client;

import com.ironspellgrimoire.server.progression.BookTree;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The G wheel of the Vector, Quiet Fuse and Foreseen grimoires: four abilities round the edge - the first always
 * there, the other three opened by their wheel nodes in the tree - and the tree itself in the middle. Hold G, point,
 * let go (or click). Each book draws it its own way: Vector's slices end in arrowheads round a turning compass, the
 * Quiet Fuse's centre is a lit charge, the Foreseen's an eye that follows the pointer.
 */
public class BookTreeWheel extends Screen {
    /** For the screenshots: the slice shown as pointed at (-1: follow the mouse, -2: the middle). */
    public static int forceHover = -1;
    private int hover = -1, ticks;
    private boolean centre;
    private float open;
    private long lastNs;

    public BookTreeWheel() { super(Component.literal("Grimoire Wheel")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { ticks++; if (BookTreeClient.book < 0) onClose(); }

    /** What the middle says under the book's name: its stance, mode or state (from the server's extra numbers). */
    static String state(int b) {
        int[] x = BookTreeClient.extra;
        if (b == BookTree.VECTOR) return x.length > 0 ? new String[]{"Reflect", "Return", "Flow"}[Math.max(0, Math.min(2, x[0]))] + " stance" : "";
        if (b == BookTree.FUSE) return x.length > 2 ? x[1] + "/" + x[2] + " armed  -  " + new String[]{"on Detonate", "3 s timer", "proximity"}[Math.max(0, Math.min(2, x[0]))] : "";
        if (b == BookTree.BOUND) {
            if (x.length < 8) return "";
            String mode = new String[]{"Balanced", "Restrain", "Release"}[Math.max(0, Math.min(2, x[5]))];
            return x[1] > 0 ? "TAKEN OVER" : x[3] > 0 ? "Awake - " + (x[3] + 19) / 20 + " s" : "Possession " + x[0] + "%  -  " + mode;
        }
        if (b == BookTree.BLACK) return x.length > 1 ? (x[1] > 0 ? "Null Ward - " + (x[1] + 19) / 20 + " s" : new String[]{"No sword drawn", "One sword drawn", "Both swords drawn"}[Math.max(0, Math.min(2, x[0]))]) : "";
        if (b == BookTree.WIND) return x.length > 1 ? (x[0] > 0 ? "Sylph Ward - " + (x[0] + 19) / 20 + " s" : x[1] > 0 ? "Tailwind x" + x[1] : "The wind is still") : "";
        if (b == BookTree.OVERDRIVE) return x.length > 1 ? x[0] + " bpm" + (x[1] > 0 ? " - sensing " + (x[1] + 19) / 20 + " s" : "") : "";
        if (b == BookTree.WEATHER) return x.length > 1 ? "Forecast: " + new String[]{"Sun", "Rain", "Storm", "Hail", "Wind", "Fog"}[Math.max(0, Math.min(5, x[0]))]
                + (x[1] > 0 ? " - umbrella " + (x[1] + 19) / 20 + " s" : "") : "";
        if (b == BookTree.TREASURE) return x.length > 1 ? x[0] + " portal" + (x[0] == 1 ? "" : "s") + " open" + (x[1] > 0 ? " - ward " + (x[1] + 19) / 20 + " s" : "") : "";
        if (b == BookTree.SLASH) return x.length > 1 ? (x[0] > 0 ? "Prey marked - " + (x[0] + 19) / 20 + " s" : x[1] > 0 ? "Ready to step aside" : "The edge is sheathed") : "";
        if (b == BookTree.MERIDIAN) return x.length > 1 ? (x[0] == 1 ? "Night pages" : "Day pages") + (x[1] > 0 ? " (turned by hand)" : "") : "";
        if (b == BookTree.DARK) return x.length > 0 ? (x[0] > 0 ? "Dark Cloak - " + (x[0] + 19) / 20 + " s" : "Blade bare") : "";
        if (b == BookTree.OMEN) return x.length > 2 ? (x[2] > 0 ? "The Law holds - " + (x[2] + 19) / 20 + " s" : x[0] + " marked  -  fullest bar " + x[1] + "%") : "";
        return x.length > 0 ? String.format("%.2f s warning", x[0] / 20f) : "";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int b = BookTreeClient.book;
        if (b < 0) return;
        long ns = System.nanoTime();
        float dt = lastNs == 0 ? 0 : Math.min(0.1F, (ns - lastNs) / 1e9F);
        lastNs = ns;
        open = Math.min(1F, open + dt * 7F);
        float e = 1 - (1 - open) * (1 - open), t = (ticks + pt) / 20f;
        int[] th = BookTreeClient.THEME[b];
        int BG = th[0], LINE = th[2], ACC = th[3], BRIGHT = th[4], DIM = th[5];
        int cx = width / 2, cy = height / 2;
        double R = Math.min(108, height / 2.0 - 40), r0 = 30 * e, r1 = R * e;
        double dx = mx - cx, dy = my - cy, dist = Math.sqrt(dx * dx + dy * dy);
        double ang = Math.atan2(dx, -dy);
        if (ang < 0) ang += Math.PI * 2;
        centre = dist <= 28;
        int N = BookTree.WHEEL_NAMES[b].length;   // four slots (the Wind Grimoire: five)
        double STEP = Math.PI * 2 / N;
        hover = dist > 28 ? (int) Math.floor((ang + STEP / 2) / STEP) % N : -1;
        if (forceHover >= 0) { hover = forceHover; centre = false; e = 1; r0 = 30; r1 = R; }
        if (forceHover == -2) { hover = -1; centre = true; e = 1; r0 = 30; r1 = R; }

        Shapes.begin(g);
        for (int i = 0; i < N; i++) {
            double mid = i * STEP, a0 = mid - STEP / 2 + 0.04, a1 = mid + STEP / 2 - 0.04;
            boolean ok = BookTreeClient.wheelOpen(i), h = i == hover;
            double out = r1 + (h ? 8 : 0);
            int fill = h && ok ? Shapes.alpha(ACC, 0.55f) : Shapes.alpha(BG, 0.92f);
            // screen angles: 0 is up, clockwise; Shapes.arc wants maths angles
            Shapes.arc(cx, cy, r0, out, a0 - Math.PI / 2, a1 - Math.PI / 2, fill);
            Shapes.arc(cx, cy, out - 2, out, a0 - Math.PI / 2, a1 - Math.PI / 2, ok ? ACC : LINE);
            if (b == BookTree.VECTOR && ok) {   // an arrowhead on the rim
                double sx = cx + Math.sin(mid) * (out + 4), sy = cy - Math.cos(mid) * (out + 4);
                Shapes.arrowHead(sx, sy, mid - Math.PI / 2, 5, ACC);
            }
            if (BookTreeClient.cd.length > i && BookTreeClient.cd[i] > 0) {   // the cooldown as a shadow sweeping back
                float f = Math.min(1f, BookTreeClient.cd[i] / (float) BookTree.WHEEL_COOLDOWN[b][i]);
                Shapes.arc(cx, cy, r0, out - 2, a0 - Math.PI / 2, a0 - Math.PI / 2 + (a1 - a0) * f, 0x88000000);
            }
        }
        // the middle
        int mc = centre ? ACC : LINE;
        Shapes.disc(cx, cy, 27, Shapes.alpha(BG, 0.96f));
        Shapes.ring(cx, cy, 26, 28, mc);
        if (b == BookTree.VECTOR) {
            for (int k = 0; k < 8; k++) {
                double a = t * 0.8 + k * Math.PI / 4;
                Shapes.arrowHead(cx + Math.cos(a) * 21, cy + Math.sin(a) * 21, a + Math.PI / 2, 2.5, Shapes.alpha(ACC, 0.6f));
            }
        } else if (b == BookTree.BOUND) {   // the demon's eye, Possession filling it
            float poss = BookTreeClient.extra.length > 0 ? Math.min(1f, BookTreeClient.extra[0] / 100f) : 0f;
            Shapes.eye(cx, cy - 10, 14, 0.3 + 0.6 * poss, 0xEE140608, ACC);
            Shapes.disc(cx, cy - 10, 2.5 + 2.5 * poss, ACC);
            Shapes.disc(cx, cy - 10, 1.1, BG);
        } else if (b == BookTree.WIND) {   // three curls of wind
            for (int q = 0; q < 3; q++) { double a = q * 2.1; Shapes.line(cx + Math.cos(a) * 3, cy - 12 + Math.sin(a) * 3, cx + Math.cos(a + 1) * 11, cy - 12 + Math.sin(a + 1) * 11, 2, ACC); }
        } else if (b == BookTree.OVERDRIVE) {   // a heartbeat trace
            double[][] pts = {{-14, 0}, {-5, 0}, {-2, -9}, {2, 8}, {5, 0}, {14, 0}};
            for (int q = 0; q < pts.length - 1; q++) Shapes.line(cx + pts[q][0], cy - 12 + pts[q][1], cx + pts[q + 1][0], cy - 12 + pts[q + 1][1], 1.6, ACC);
        } else if (b == BookTree.WEATHER) {   // a cloud with rain under it
            Shapes.disc(cx - 5, cy - 13, 5, ACC); Shapes.disc(cx + 2, cy - 15, 6, ACC); Shapes.disc(cx + 7, cy - 12, 4, ACC);
            for (int q = 0; q < 3; q++) Shapes.line(cx - 5 + q * 5, cy - 7, cx - 6 + q * 5, cy - 3, 1, BRIGHT);
        } else if (b == BookTree.TREASURE) {   // a key
            Shapes.ring(cx - 6, cy - 12, 3, 5, ACC);
            Shapes.line(cx - 1, cy - 12, cx + 11, cy - 12, 2, ACC);
            Shapes.line(cx + 7, cy - 12, cx + 7, cy - 8, 2, ACC); Shapes.line(cx + 10, cy - 12, cx + 10, cy - 9, 2, ACC);
        } else if (b == BookTree.SLASH) {   // a cut, split
            Shapes.line(cx - 12, cy - 6, cx + 12, cy - 18, 2, ACC);
            Shapes.line(cx - 10, cy - 3, cx + 13, cy - 15, 0.8, BRIGHT);
        } else if (b == BookTree.MERIDIAN) {   // the sun
            Shapes.disc(cx, cy - 12, 6, ACC);
            for (int q = 0; q < 8; q++) { double a = q * Math.PI / 4; Shapes.line(cx + Math.cos(a) * 8, cy - 12 + Math.sin(a) * 8, cx + Math.cos(a) * 12, cy - 12 + Math.sin(a) * 12, 1.5, ACC); }
        } else if (b == BookTree.BLACK) {   // a greatsword standing in the middle
            Shapes.line(cx, cy - 24, cx, cy - 2, 3, ACC);
            Shapes.line(cx - 7, cy - 6, cx + 7, cy - 6, 2, ACC);
            Shapes.line(cx, cy - 24, cx, cy - 6, 1, BRIGHT);
        } else if (b == BookTree.DARK) {   // a crescent
            Shapes.disc(cx - 3, cy - 12, 10, ACC);
            Shapes.disc(cx + 1, cy - 14, 9, Shapes.alpha(BG, 1f));
        } else if (b == BookTree.FUSE) {
            Shapes.line(cx + 14, cy - 14, cx + 20, cy - 21, 2, mc);
            Shapes.disc(cx + 21, cy - 22, 2 + Math.sin(t * 11), BRIGHT);
        } else {
            double ex = Math.max(-4, Math.min(4, dx / 30)), ey = Math.max(-2, Math.min(2, dy / 40));
            Shapes.eye(cx, cy - 10, 14, 0.8, Shapes.alpha(ACC, 0.25f), ACC);
            Shapes.disc(cx + ex, cy - 10 + ey, 3.4, ACC);
            Shapes.disc(cx + ex, cy - 10 + ey, 1.4, BG);
        }
        Shapes.end();

        for (int i = 0; i < N; i++) {
            double mid = i * STEP, rr = r0 + (r1 - r0) * 0.62 + (i == hover ? 4 : 0);
            int tx = (int) (cx + Math.sin(mid) * rr), ty = (int) (cy - Math.cos(mid) * rr);
            boolean ok = BookTreeClient.wheelOpen(i);
            g.setColor(1f, 1f, 1f, ok ? 1f : 0.35f);
            g.blit(BookTreeScreen.icon(BookTree.WHEEL_ICONS[b][i]), tx - 8, ty - 14, 16, 16, 0, 0, 64, 64, 64, 64);
            g.setColor(1f, 1f, 1f, 1f);
            String name = BookTree.WHEEL_NAMES[b][i];
            g.drawCenteredString(font, name, tx, ty + 4, !ok ? DIM : i == hover ? 0xFFFFFFFF : BRIGHT);
            if (ok && BookTreeClient.cd.length > i && BookTreeClient.cd[i] > 0) g.drawCenteredString(font, (BookTreeClient.cd[i] + 19) / 20 + "s", tx, ty + 14, DIM);
        }
        boolean eyeMid = b == BookTree.FORESEEN || b == BookTree.BOUND || b == BookTree.OMEN || b == BookTree.BLACK || b == BookTree.DARK || b == BookTree.WIND || b == BookTree.MERIDIAN || b == BookTree.OVERDRIVE || b == BookTree.WEATHER || b == BookTree.TREASURE || b == BookTree.SLASH;
        g.drawCenteredString(font, eyeMid ? "" : "Tree", cx, cy - 4, centre ? 0xFFFFFFFF : BRIGHT);
        if (eyeMid) g.drawCenteredString(font, "Tree", cx, cy + 6, centre ? 0xFFFFFFFF : BRIGHT);
        if (BookTreeClient.free() > 0) g.drawCenteredString(font, "+" + BookTreeClient.free(), cx, cy + (eyeMid ? 16 : 6), ACC);

        g.drawCenteredString(font, state(b), cx, cy - (int) R - 22, ACC);
        String title = null, desc = null;
        if (hover >= 0) {
            boolean ok = BookTreeClient.wheelOpen(hover);
            title = BookTree.WHEEL_NAMES[b][hover];
            desc = ok ? BookTree.WHEEL_DESC[b][hover] : "Learn " + BookTree.node(b, BookTree.WHEEL_IDS[b][hover]).name() + " in the tree to use this.";
        } else if (centre) {
            title = BookTree.TREE[b];
            desc = "Let go here to open the tree" + (BookTreeClient.free() > 0 ? " - " + BookTreeClient.free() + " points to spend." : ".");
        }
        if (title != null) caption(g, title, desc, cx, cy, (int) R);
    }

    /** The name and words of what's under the cursor, on a dark plate so they never melt into the world or the bars:
     *  wrapped to a readable width, white with a shadow, and kept clear of the hotbar and the mana bar. */
    private void caption(GuiGraphics g, String title, String desc, int cx, int cy, int R) {
        String d = desc == null ? "" : desc;
        // under the wheel when there's room above the hotbar and the mana bar; otherwise beside it, to the left
        int maxW = Math.min(g.guiWidth() - 24, 340);
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(net.minecraft.network.chat.Component.literal(d), maxW);
        int h = 12 + lines.size() * 10 + 6, top = cy + R + 10, mid = cx;
        if (top + h > g.guiHeight() - 64) {
            int side = cx - R - 14;
            maxW = Math.max(60, Math.min(side - 8, 200));
            lines = font.split(net.minecraft.network.chat.Component.literal(d), maxW);
            h = 12 + lines.size() * 10 + 6;
            mid = Math.max(maxW / 2 + 8, side - maxW / 2);
            top = cy - h / 2;
        }
        int w = font.width(title);
        for (var l : lines) w = Math.max(w, font.width(l));
        int x0 = mid - w / 2 - 6, x1 = mid + w / 2 + 6;
        g.fill(x0, top - 3, x1, top + h - 3, 0xD80A0D14);
        g.fill(x0, top - 3, x1, top - 2, 0xFF6A7A8C);
        g.fill(x0, top + h - 4, x1, top + h - 3, 0xFF6A7A8C);
        g.drawCenteredString(font, title, mid, top + 1, 0xFFFFFFFF);
        int ly = top + 13;
        for (var l : lines) { g.drawCenteredString(font, l, mid, ly, 0xFFE6ECF3); ly += 10; }
    }

    /** Let go within this many ticks of pressing G: a tap, not a pick (the cursor starts in the middle, so a tap used to read as 'the middle'). */
    static final int TAP = 6;

    private void pick() {
        int h = hover;
        boolean c = centre;
        onClose();
        if (ticks < TAP) BookTreeClient.send(0, 0, null);   // a tap (the cursor never left the middle): the Wind Grimoire's flip, else the tree
        else if (h >= 0 && BookTreeClient.wheelOpen(h)) BookTreeClient.send(3, h, null);
        else if (c) BookTreeClient.send(5, 0, null);   // held, let go in the middle: the tree
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ParasiteClient.KEY.matches(key, scan)) { pick(); return true; }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) { pick(); return true; }
        if (button == 1) { onClose(); return true; }
        return super.mouseClicked(mx, my, button);
    }
}
