package com.ironspellgrimoire.client;

import com.ironspellgrimoire.server.progression.GrimoireMastery;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.joml.Matrix4f;

import java.lang.reflect.Field;

/**
 * The spell wheel, redrawn as a grimoire - each grimoire with its own wheel (see THEMES) when one of the addon's grimoires is equipped (any other spellbook keeps
 * Iron's own wheel). An original design in the spirit of the magic knights' grimoires:
 *   - a dark, worn-leather wheel split into pages, with gold filigree edges and dividing lines
 *   - an outer double gold ring with rune ticks slowly turning between the rings, and black-flame wisps
 *     flickering along it
 *   - a clover emblem in the centre (three leaves; four for Yuno, five black leaves for Asta) behind the selected
 *     spell's icon
 *   - the page under the mouse lifts out and lights up in the grimoire's own colour; it glides there smoothly
 *   - the wheel opens with a quick, eased unfolding
 *   - a gold-bordered page under the wheel with the spell's name, level, mana cost and cooldown
 * Picking works exactly like Iron's wheel: hold the key, point, release. Only the drawing is replaced - the
 * selection is handed back to Iron's wheel (its own fields), so releasing the key selects as usual.
 */
@EventBusSubscriber(modid = "iron_spell_grimoire", value = {Dist.CLIENT})
public final class GrimoireWheel {
    private GrimoireWheel() {}

    private static final double TAU = Math.PI * 2;
    private static float[] pop = new float[0];
    private static float open = 0.0F;
    private static long lastNs = 0L;
    private static boolean wasActive = false;
    private static Field selField, smField;

    // ------------------------------------------------------------------ hooking Iron's wheel
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        SpellWheelOverlay w = SpellWheelOverlay.instance;
        if (w == null) return;
        boolean isWheel = e.getOverlay().overlay() == w || e.getOverlay().id().getPath().contains("wheel");
        if (!isWheel) return;
        int book = grimoireIndex();
        if (book < 0) return;   // a normal spellbook: Iron's own wheel
        e.setCanceled(true);
        try {
            render(w, e.getGuiGraphics(), themeFor(book));
        } catch (Throwable t) {
            // never leave the player without a wheel: fall back to Iron's from the next frame on
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("[Iron Spell Grimoire] grimoire spell wheel failed, using Iron's wheel instead", t);
        }
    }

    private static boolean failed = false;
    /** Held open by the automatic UI pictures (client/UiShots). */
    static boolean forceOpen = false;
    private static double leafLobe = 0.3;

    /** The Blood Grimoire (GrimoireMastery.BOOKS) and the theme its menus take under the Scarlet Moon. */
    static final int BLOOD = 20, GRAVITY = 21, SOUND = 22, INK = 23, ERROR = 24, TREASURE = 25,
            CHAIN = 26, HUNTER = 27, VOID = 28, GAMBLER = 29, TAROT = 30, ABYSS = 31, MECH = 32, WEATHER = 33, OVERDRIVE = 34, DREAM = 35, SHADOW = 36,
            PARASITE = 37, HUNGER = 38, ARCHITECT = 39, MERIDIAN = 40, BOUND = 41, VECTOR = 42, FUSE = 43, FORESEEN = 44, OMEN = 45, TWINS = 46,
            ICE = 100,   // (not a grimoire: the Blood Grimoire's look under the Scarlet Moon)
            STELLAR = 101, WIND = 2;   // (the Wind Grimoire's Stellar side: client/StellarClient)

    /** The theme every menu should wear right now: the equipped grimoire's, or the ice one under the Scarlet Moon. */
    static int themeIndex() { return themeFor(grimoireIndex()); }

    static int themeFor(int book) { return book == BLOOD && BloodHud.moon() ? ICE : book == WIND && StellarClient.up() ? STELLAR : book; }

    static int grimoireIndex() {
        if (failed) return -1;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return -1;
        ItemStack s = Utils.getPlayerSpellbookStack(mc.player);
        if (s == null || s.isEmpty()) return -1;
        GrimoireMastery.Book b = GrimoireMastery.bookOf(s);
        if (b != null) return GrimoireMastery.BOOKS.indexOf(b);
        return "iron_spell_grimoire".equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace()) ? 0 : -1;
    }

    private static void set(SpellWheelOverlay w, String name, Object v) throws Exception {
        Field f = name.equals("wheelSelection") ? selField : smField;
        if (f == null) {
            f = SpellWheelOverlay.class.getDeclaredField(name);
            f.setAccessible(true);
            if (name.equals("wheelSelection")) selField = f; else smField = f;
        }
        f.set(w, v);
    }

    // ------------------------------------------------------------------ the wheel
    private static void render(SpellWheelOverlay w, GuiGraphics g, int book) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        float dt = lastNs == 0L ? 0.016F : Mth.clamp((now - lastNs) / 1.0E9F, 0.0F, 0.1F);
        lastNs = now;
        if (forceOpen) w.active = true;   // the automatic UI pictures hold it open
        if (!w.active) { wasActive = false; open = 0.0F; return; }
        LocalPlayer pl = mc.player;
        if (pl == null || mc.screen != null || (mc.mouseHandler.isMouseGrabbed() && !forceOpen)) { w.close(); return; }
        SpellSelectionManager sm = ClientMagicData.getSpellSelectionManager();
        int count = sm.getSpellCount();
        if (count <= 0) { w.close(); return; }
        set(w, "swsm", sm);
        if (!wasActive) { wasActive = true; open = 0.0F; }
        if (pop.length != count) pop = new float[count];

        // which page is the mouse on (same feel as Iron's: a dead zone in the middle keeps the current spell)
        double rawCx = mc.getWindow().getScreenWidth() * 0.5, rawCy = mc.getWindow().getScreenHeight() * 0.5;
        double mdx = mc.mouseHandler.xpos() - rawCx, mdy = mc.mouseHandler.ypos() - rawCy;
        double step = TAU / count;
        int sel;
        if (mdx * mdx + mdy * mdy < 4225.0) sel = Math.max(0, Math.min(count - 1, sm.getSelectionIndex()));
        else {
            double a = Math.atan2(mdx, -mdy);
            if (a < 0) a += TAU;
            sel = Mth.clamp((int) (((a + step * 0.5) % TAU) / step), 0, count - 1);
        }
        set(w, "wheelSelection", sel);

        // smooth motion: the wheel unfolds, pages glide in and out
        open = Math.min(1.0F, open + dt * 6.0F);
        float k = 1.0F - (float) Math.exp(-dt * 16.0);
        for (int i = 0; i < count; i++) pop[i] += ((i == sel ? 1.0F : 0.0F) - pop[i]) * k;
        float ease = backOut(open);
        double time = now / 1.0E9;

        Theme th = theme(book);
        float[] col = th.accent;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        double rIn = 24.0 * ease, rOut = Mth.clamp(60.0 + count * 2.0, 66.0, 84.0) * ease;
        Matrix4f m = g.pose().last().pose();
        float A = open;
        float[] tr = th.trim;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();   // shapes are wound both ways
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        // a vignette behind it all, tinted to the grimoire
        ring(bb, m, cx, cy, 0, rOut + 26 * ease, 0, TAU, th.pageIn[0] * 0.3F, th.pageIn[1] * 0.3F, th.pageIn[2] * 0.3F, 0.6F * A, 0.0F, 0.0F, 0.0F, 0.0F, 64);
        // pages
        for (int i = 0; i < count; i++) {
            double a0 = i * step - step * 0.5, a1 = a0 + step;
            float p = pop[i];
            double lift = 7.0 * p;
            double ri = rIn + 1.5 + lift * 0.4, ro = rOut + lift;
            float[] pi = th.pageIn, po = th.pageOut;
            ring(bb, m, cx, cy, ri, ro, a0 + 0.012, a1 - 0.012,
                    pi[0] + 0.08F * p * col[0], pi[1] + 0.08F * p * col[1], pi[2] + 0.08F * p * col[2], 0.9F * A,
                    po[0] + (col[0] * 0.8F - po[0]) * p, po[1] + (col[1] * 0.6F - po[1]) * p, po[2] + (col[2] * 0.6F - po[2]) * p, 0.92F * A, 12);
            if (th.grain) {   // a faint second band across the page: worn leather / metal plate / bone ridge
                double rm = ri + (ro - ri) * 0.62;
                ring(bb, m, cx, cy, rm, rm + 0.8, a0 + 0.05, a1 - 0.05, tr[0], tr[1], tr[2], 0.18F * A, tr[0], tr[1], tr[2], 0.18F * A, 8);
            }
            if (p > 0.02F) {   // the chosen page's glowing rim
                ring(bb, m, cx, cy, ro - 2.0, ro + 1.5, a0 + 0.012, a1 - 0.012, col[0], col[1], col[2], 0.9F * p * A, 1.0F, 1.0F, 0.92F, 0.7F * p * A, 12);
                ring(bb, m, cx, cy, ro + 1.5, ro + 7.0, a0 + 0.012, a1 - 0.012, col[0], col[1], col[2], 0.35F * p * A, col[0], col[1], col[2], 0.0F, 12);
            }
            pageDeco(bb, m, cx, cy, book, th, a0, a1, ri, ro, p, A, time);   // every grimoire cuts its pages to its own shape
            line(bb, m, cx, cy, a0, rIn + 1.0, rOut + 1.0, 1.1, tr[0], tr[1], tr[2], 0.85F * A);
        }
        // the trim: inner edge and outer double ring
        ring(bb, m, cx, cy, rIn - 0.5, rIn + 1.2, 0, TAU, tr[0], tr[1], tr[2], 0.95F * A, tr[0], tr[1], tr[2], 0.95F * A, 48);
        ring(bb, m, cx, cy, rOut + 2.0, rOut + 3.2, 0, TAU, tr[0], tr[1], tr[2], 0.95F * A, tr[0], tr[1], tr[2], 0.95F * A, 72);
        ring(bb, m, cx, cy, rOut + 10.0, rOut + 11.0, 0, TAU, tr[0] * 0.82F, tr[1] * 0.82F, tr[2] * 0.82F, 0.85F * A, tr[0] * 0.82F, tr[1] * 0.82F, tr[2] * 0.82F, 0.85F * A, 72);
        marks(bb, m, cx, cy, th, rOut, time, A);
        ornaments(bb, m, cx, cy, th, rOut + 11.0, ease, time, A);
        // the clover in the centre (three leaves; Yuno's four; Asta's five black leaves)
        double rl = (rIn - 2.0) * 0.78;
        double spin = time * (book == 0 ? -0.25 : 0.25);
        leafLobe = th.leaves >= 5 ? 0.24 : 0.3;
        if (book == STELLAR) {   // the Stellar side: no clover - an eight-point gold star, slowly turning, a white heart
            for (int arm = 0; arm < 8; arm++) {
                double a = time * 0.15 + arm * TAU / 8;
                double len = rl * (arm % 2 == 0 ? 1.25 : 0.7);
                line(bb, m, cx, cy, a, 0, len, arm % 2 == 0 ? 3.0 : 2.0, tr[0], tr[1], tr[2], 0.95F * A);
                line(bb, m, cx, cy, a, 0, len * 0.9, 1.0, 1.0F, 0.97F, 0.85F, 0.97F * A);
            }
            ring(bb, m, cx, cy, 0, 2.8, 0, TAU, 1.0F, 1.0F, 1.0F, A, 1.0F, 0.85F, 0.5F, A, 12);
        } else
        if (book == ICE) {   // the Scarlet Moon: no clover, a snowflake, slowly turning
            for (int arm = 0; arm < 6; arm++) {
                double a = time * 0.2 + arm * TAU / 6;
                line(bb, m, cx, cy, a, 0, rl * 1.15, 2.4, tr[0], tr[1], tr[2], 0.95F * A);
                line(bb, m, cx, cy, a, 0, rl * 1.1, 1.1, 1.0F, 1.0F, 1.0F, 0.97F * A);
                for (int b = 1; b <= 2; b++) {   // two pairs of branches on each arm
                    double rb = rl * (0.4 + 0.3 * b);
                    float bx = px(cx, a, rb), by = py(cy, a, rb);
                    line(bb, m, Math.round(bx), Math.round(by), a + 0.8, 0, rl * 0.3 / b, 0.9, 0.85F, 0.93F, 1.0F, 0.95F * A);
                    line(bb, m, Math.round(bx), Math.round(by), a - 0.8, 0, rl * 0.3 / b, 0.9, 0.85F, 0.93F, 1.0F, 0.95F * A);
                }
            }
            ring(bb, m, cx, cy, 0, 2.6, 0, TAU, 1.0F, 1.0F, 1.0F, A, 0.75F, 0.9F, 1.0F, A, 12);
        } else
        if (book == 18) {   // Julius: no clover, a clock - it keeps the real time, the second hand ticking round
            float[] pi = th.pageIn, ac = th.accent;
            double cr = rIn - 2.0;
            ring(bb, m, cx, cy, 0, cr, 0, TAU, pi[0] * 0.6F, pi[1] * 0.6F, pi[2] * 0.6F, 0.96F * A, pi[0], pi[1], pi[2], 0.96F * A, 40);
            ring(bb, m, cx, cy, cr - 1.3, cr, 0, TAU, tr[0], tr[1], tr[2], 0.95F * A, tr[0], tr[1], tr[2], 0.95F * A, 40);
            for (int i = 0; i < 12; i++) line(bb, m, cx, cy, i * TAU / 12, cr - (i % 3 == 0 ? 5.0 : 3.2), cr - 1.6, i % 3 == 0 ? 1.4 : 0.8, tr[0], tr[1], tr[2], 0.95F * A);
            java.time.LocalTime lt = java.time.LocalTime.now();
            double sec = lt.getSecond() + Math.floor(lt.getNano() / 1.0E9 * 4) / 4;   // it ticks in quarter steps, like a clock
            double mn = lt.getMinute() + sec / 60, hr = (lt.getHour() % 12) + mn / 60;
            line(bb, m, cx, cy, hr * TAU / 12, 0, cr * 0.5, 2.0, ac[0], ac[1], ac[2], 0.97F * A);
            line(bb, m, cx, cy, mn * TAU / 60, 0, cr * 0.78, 1.3, tr[0], tr[1], tr[2], 0.97F * A);
            line(bb, m, cx, cy, sec * TAU / 60, -cr * 0.18, cr * 0.86, 0.6, 1.0F, 1.0F, 1.0F, 0.9F * A);
            ring(bb, m, cx, cy, 0, 2.2, 0, TAU, ac[0], ac[1], ac[2], A, ac[0], ac[1], ac[2], A, 12);
        } else
        for (int pass = 0; pass < 2; pass++) {   // the trim colour as an outline first, the leaf over it
            for (int l = 0; l < th.leaves; l++) {
                double a = spin + l * TAU / th.leaves;
                if (pass == 0) leaf(bb, m, cx, cy, a, rl, 1.6, tr[0], tr[1], tr[2], 0.95F * A);
                else leaf(bb, m, cx, cy, a, rl, 0.0, th.leaf[0], th.leaf[1], th.leaf[2], 0.97F * A);
            }
        }
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableCull();

        // spell icons on the pages
        Font font = mc.font;
        for (int i = 0; i < count; i++) {
            SpellData sd = sm.getSpellData(i);
            if (sd == null || sd.getSpell() == null) continue;
            AbstractSpell sp = sd.getSpell();
            double a = i * step;
            double rr = (rIn + rOut) * 0.5 + 4.0 * pop[i];
            int size = (int) Math.round(16 + 4 * pop[i]);
            int ix = (int) Math.round(cx + Math.sin(a) * rr) - size / 2, iy = (int) Math.round(cy - Math.cos(a) * rr) - size / 2;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, A);
            g.blit(icon(sp), ix, iy, 0, 0, size, size, size, size);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            float cd = ClientMagicData.getCooldownPercent(sp);
            if (cd > 0.0F) g.fill(ix, iy + (int) (size * (1.0F - cd)), ix + size, iy + size, 0xAA000000);
        }
        // the chosen spell's icon in the clover's heart
        SpellData chosen = sm.getSpellData(sel);
        if (chosen != null && chosen.getSpell() != null) {
            int s = 10;
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, A);
            g.blit(icon(chosen.getSpell()), cx - s / 2, cy - s / 2, 0, 0, s, s, s, s);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            // text can't fade below ~4% alpha (Minecraft draws that fully opaque), so it waits for the wheel to open
            if (A > 0.15F) infoPage(g, font, pl, sm, chosen, sel, cx, (int) (cy - rOut - 16 * ease), th, A);   // above the wheel, clear of the health bar
        }
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------ each grimoire's own wheel
    private static final int O_BLACK_FLAME = 0, O_SMOKE = 1, O_WIND = 2, O_DROPS = 3, O_FIRE = 4, O_BOLTS = 5, O_MANE = 6, O_BONES = 7, O_RIVETS = 8, O_BLOOD = 9, O_FROST = 10, O_STARS = 11;
    private static final int M_RUNES = 0, M_DOTS = 1, M_CRESCENTS = 2, M_NOTCHES = 3;

    /** pageIn / pageOut = page colour at the centre and the rim; trim = filigree; leaf = clover; title = name colour. */
    private record Theme(float[] pageIn, float[] pageOut, float[] trim, float[] accent, float[] leaf, int leaves,
                         int ornament, int marks, boolean grain, int panel, int title) {}

    private static float[] c(int rgb) { return new float[]{(rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F}; }

    private static final Theme[] THEMES = {
            // Asta: pitch-black pages, blood-red rim, tarnished iron trim, jagged black flames, five black leaves
            new Theme(c(0x060406), c(0x1A0607), c(0x8A7A6E), c(0xFF2014), c(0x080608), 5, O_BLACK_FLAME, M_RUNES, true, 0x0A0607, 0xFF6A5A),
            // Yami: violet-black pages, silver trim, drifting darkness and crescent marks
            new Theme(c(0x07040C), c(0x1C0E2C), c(0xB4A9C8), c(0x9A40FF), c(0x120A1C), 3, O_SMOKE, M_CRESCENTS, false, 0x0B0712, 0xD6B8FF),
            // Yuno: deep jade pages, pale gold trim, wind arcs racing round, four emerald leaves
            new Theme(c(0x05130E), c(0x0F3A2A), c(0xE7D9A0), c(0x8CFFC0), c(0x167A4A), 4, O_WIND, M_DOTS, false, 0x07140F, 0xC8FFE0),
            // Nozel: steel-blue pages, chrome trim, mercury drops hanging off the ring
            new Theme(c(0x0B0F16), c(0x2A3442), c(0xDCE6F2), c(0xE6EEFF), c(0x5C6A80), 3, O_DROPS, M_NOTCHES, true, 0x0C1018, 0xEEF4FF),
            // Magna: scorched brown pages, brass trim, roaring flames
            new Theme(c(0x120604), c(0x3A1206), c(0xD9A94C), c(0xFF8A26), c(0x5A1C06), 3, O_FIRE, M_DOTS, true, 0x140805, 0xFFC27A),
            // Luck: midnight-blue pages, white-gold trim, crackling bolts
            new Theme(c(0x040A16), c(0x0E2244), c(0xEDE7C8), c(0x73BFFF), c(0x123A6A), 3, O_BOLTS, M_RUNES, false, 0x060C18, 0xBFE4FF),
            // Mereoleona: crimson pages, gold trim, a lion's mane of flame claws
            new Theme(c(0x150304), c(0x4A0A08), c(0xE8B652), c(0xFF3A1E), c(0x7A120C), 3, O_MANE, M_NOTCHES, true, 0x160505, 0xFFB08A),
            // Zenon: bone-white trim on dark red-black pages, ribs of bone round the ring
            new Theme(c(0x0E0606), c(0x2C1414), c(0xEDE3CC), c(0xF2E6CC), c(0x3A2622), 3, O_BONES, M_NOTCHES, true, 0x100808, 0xF5EBD5),
            // Klaus: grey steel plates with gold trim, a riveted band
            new Theme(c(0x0E1014), c(0x353C46), c(0xD9A94C), c(0xC7D6EA), c(0x4A5462), 3, O_RIVETS, M_NOTCHES, true, 0x101216, 0xE6EEF8),
            // Vanessa: rose-pink pages, silver-white trim, threads drawn round the ring
            new Theme(c(0x1A0712), c(0x4A1634), c(0xF2DDE8), c(0xFF8CC6), c(0x6A1E46), 3, O_SMOKE, M_DOTS, false, 0x1C0814, 0xFFD0E8),
            // Finral: deep indigo pages, gold trim, little gates turning round it
            new Theme(c(0x07051A), c(0x1C1450), c(0xE7C766), c(0x9C78FF), c(0x2A1E6A), 3, O_BOLTS, M_CRESCENTS, false, 0x090620, 0xE6DAFF),
            // Noelle: deep sea-blue pages, white-silver trim, waves and drops of water round the ring
            new Theme(c(0x04101C), c(0x0C3A66), c(0xE4F2FF), c(0x5CC8FF), c(0x1A5A9A), 3, O_DROPS, M_DOTS, false, 0x061320, 0xBFE8FF),
            // Gauche: smoky silver-violet pages, bright silver trim with a rose glint, framed like mirrors
            new Theme(c(0x0C0A12), c(0x2E2A44), c(0xE8E8F2), c(0xFFB0D8), c(0x58587A), 3, O_RIVETS, M_CRESCENTS, false, 0x0E0C18, 0xEEE6FF),
            // Langris: black-plum pages, pale orchid trim, cracks of space across the ring
            new Theme(c(0x0A0410), c(0x35103E), c(0xE0B0F0), c(0xE040D8), c(0x5A1E6E), 3, O_BOLTS, M_NOTCHES, true, 0x0C0612, 0xF0C8FF),
            // Fuegoleon: vermilion pages, pale gold trim, a flame spirit's tongues round the ring
            new Theme(c(0x140503), c(0x4C1208), c(0xF0CE7A), c(0xFF5A1E), c(0x7A1C08), 3, O_FIRE, M_NOTCHES, true, 0x160604, 0xFFB890),
            // Leopold: scorched amber pages, bright gold trim, a lion's mane of claws
            new Theme(c(0x160A02), c(0x5A2E06), c(0xFFD36B), c(0xFFB02E), c(0x8A4A0A), 3, O_MANE, M_DOTS, true, 0x180C03, 0xFFE0A0),
            // Jack: black-green pages, white trim, a vivid green edge
            new Theme(c(0x040C06), c(0x0C3A18), c(0xE8F0E8), c(0x44FF6C), c(0x12602A), 3, O_BOLTS, M_NOTCHES, true, 0x0E0609, 0xFFC0CC),
            // Sol: baked-clay pages, sandstone trim, riveted like a slab of stone
            new Theme(c(0x120C06), c(0x3E2A14), c(0xD8B878), c(0xC8964E), c(0x6A4A26), 3, O_RIVETS, M_NOTCHES, true, 0x140E07, 0xEBD0A0),
            // Julius: midnight-blue pages, bright cyan trim, a little clock on every page
            new Theme(c(0x040E1C), c(0x0F3050), c(0xBDF0FF), c(0x3CC8F0), c(0x1A4A70), 3, O_RIVETS, M_NOTCHES, true, 0x05101E, 0xD8F8FF),
            // Patolli: deep night pages, white-gold trim, a sword of light with a star on every page
            new Theme(c(0x0C0A04), c(0x3A3010), c(0xFFF4C8), c(0xFFD860), c(0x5A4A18), 3, O_RIVETS, M_NOTCHES, true, 0x100C04, 0xFFF4C0),
            // Blood: oxblood pages, cold silver trim, blood running down off the ring, a crescent mark on the turn
            new Theme(c(0x120308), c(0x480A16), c(0xD8D0D8), c(0xE0182E), c(0x5A0612), 3, O_BLOOD, M_CRESCENTS, true, 0x12040A, 0xFFB0B8),
            // Gravity: near-black pages, cold violet trim, a little world held in orbit on every page
            new Theme(c(0x07040E), c(0x241640), c(0xC9B8FF), c(0x8A5CFF), c(0x3A2266), 3, O_SMOKE, M_DOTS, true, 0x0A0614, 0xDCCBFF),
            // Sound: deep sea-green pages, pale jade trim, sound rippling out of every page
            new Theme(c(0x03100E), c(0x0E3A34), c(0xC8FFF0), c(0x5CFFD0), c(0x16564C), 3, O_WIND, M_NOTCHES, true, 0x041412, 0xD6FFF4),
            // Ink: ink-black pages, paper-white trim, an indigo sheen, ink drops round the ring
            new Theme(c(0x08080F), c(0x1C1C2E), c(0xEDE3CC), c(0x6A70FF), c(0x101018), 3, O_DROPS, M_RUNES, true, 0x0C0C14, 0xF0E8D8),
            // Error: black pages, magenta trim slipping off cyan, broken lines round the ring
            new Theme(c(0x050208), c(0x200A26), c(0xFF3CC8), c(0x3CF0FF), c(0x180818), 3, O_BOLTS, M_NOTCHES, false, 0x08040C, 0xFFD0F4),
            // Treasure: deep gold pages, bright gold trim, rivets like a vault door
            new Theme(c(0x140E02), c(0x4A3608), c(0xFFE7A0), c(0xFFC23C), c(0x6A4C10), 3, O_RIVETS, M_DOTS, true, 0x140E04, 0xFFF0C0),
            // Chain: gunmetal pages, steel trim, a pale gold glint - links of chain on every page
            new Theme(c(0x0A0C10), c(0x2C323C), c(0xC8D0DC), c(0xE8C66A), c(0x3A4250), 3, O_RIVETS, M_NOTCHES, true, 0x0C0E12, 0xE6ECF4),
            // Hunter: soot-black pages, tarnished silver trim, a blood-red moon glint, a saw's teeth on every page
            new Theme(c(0x0C0606), c(0x2E1414), c(0xB8B0A8), c(0xD0182A), c(0x3A1A1A), 3, O_BLOOD, M_CRESCENTS, true, 0x0E0606, 0xF0D0C8),
            // Void: pure black pages, hard white trim, a hole of nothing on every page
            new Theme(c(0x000000), c(0x101010), c(0xFFFFFF), c(0xFFFFFF), c(0x0A0A0A), 3, O_SMOKE, M_NOTCHES, false, 0x050505, 0xFFFFFF),
            // Gambler: casino-green felt pages, gold trim, a die on every page
            new Theme(c(0x04140A), c(0x0E4A26), c(0xF2CF5A), c(0xE8344A), c(0x0A3A1C), 3, O_RIVETS, M_DOTS, true, 0x05160C, 0xFFF0B8),
            // Tarot: deep violet pages, gold trim, a card with a star on every page
            new Theme(c(0x0E0618), c(0x341450), c(0xE8C66A), c(0xC8A0FF), c(0x2A0E44), 3, O_SMOKE, M_CRESCENTS, true, 0x10071C, 0xF4E4FF),
            // Abyss: black-blue pages, dull steel-blue trim, a teal lure light glowing on every page
            new Theme(c(0x02040A), c(0x08182C), c(0x5C7A94), c(0x34F0D2), c(0x0A1C30), 3, O_DROPS, M_DOTS, false, 0x03060C, 0xA8FFF0),
            // Mech: gunmetal pages, hazard-yellow trim, an orange visor light, a gear on every page
            new Theme(c(0x0C0E10), c(0x30363E), c(0xFFC21A), c(0xFF7A20), c(0x3C434C), 3, O_RIVETS, M_NOTCHES, true, 0x0E1012, 0xFFE8A8),
            // Weather: sky-blue pages, cloud-white trim, a sun-gold glint, a little sky on every page
            new Theme(c(0x081828), c(0x2A6496), c(0xF2F8FF), c(0xFFD34A), c(0x1C4A72), 3, O_WIND, M_DOTS, true, 0x0A1A2A, 0xEAF6FF),
            // Overdrive: black pages, a crimson edge, bone-white trim, a heartbeat trace across every page
            new Theme(c(0x0A0204), c(0x3A0610), c(0xF2EEE6), c(0xFF2A3A), c(0x2A0810), 3, O_SMOKE, M_NOTCHES, true, 0x0C0306, 0xFFE8EA),
            // Dream: night-lavender pages, coral and peacock-teal trim, a gold star, a little crescent moon on every page
            new Theme(c(0x120C24), c(0x3A2A6A), c(0xFF9AA2), c(0x3CE0D0), c(0x281C4C), 3, O_DROPS, M_DOTS, true, 0x140E28, 0xFFF0F4),
            // Shadow: black pages, blue-fire trim, a pale blue glint, wisps of smoke rising off every page
            new Theme(c(0x05060C), c(0x141C34), c(0x3C78E0), c(0x8CC8FF), c(0x0C1224), 3, O_DROPS, M_DOTS, true, 0x06080F, 0xD8ECFF),
            // Parasite: raw-flesh pages, bone-pink trim, red veins pulsing through every page, blood off the ring
            new Theme(c(0x12040A), c(0x481222), c(0xE8B8B0), c(0xFF3050), c(0x5A1020), 3, O_BLOOD, M_NOTCHES, true, 0x140608, 0xFFC8C8),
            // Hunger Blade: rust-black iron pages, bone trim, a hungry ember-red edge, a fanged blade on every page
            new Theme(c(0x0E0806), c(0x3A2014), c(0xE6DCC8), c(0xFF5A28), c(0x40261A), 3, O_BONES, M_NOTCHES, true, 0x100A08, 0xFFD8C0),
            // Architect: blueprint-blue pages, chalk-white trim, a cyan line, a drafted plan on every page
            new Theme(c(0x041228), c(0x0E3A6E), c(0xF0F6FF), c(0x6AE0FF), c(0x14467A), 4, O_RIVETS, M_NOTCHES, false, 0x05142A, 0xE0F4FF),
            // Meridian: sun-gold pages, white-gold trim, fire round the ring, a little sun on every page
            new Theme(c(0x1A0C02), c(0x6A3A06), c(0xFFF2C8), c(0xFFB82E), c(0x8A5208), 3, O_FIRE, M_DOTS, true, 0x1C0E03, 0xFFF0C0),
            // Bound Demon: black pages with a blue sheen, crimson edge, black smoke curling, a claw mark on every page
            new Theme(c(0x030308), c(0x10142C), c(0x6A7ADC), c(0xE00A1E), c(0x0A0A14), 5, O_SMOKE, M_CRESCENTS, true, 0x05050A, 0xFFB8C0),
            // Vector: black pages, hard white trim, an arrow (a vector) pointing out of every page, wind racing round
            new Theme(c(0x020204), c(0x18181E), c(0xFFFFFF), c(0xC8D8FF), c(0x0C0C10), 3, O_WIND, M_NOTCHES, false, 0x050507, 0xFFFFFF),
            // Quiet Fuse: soot pages, brass trim, a bomb with a fizzing wick on every page
            new Theme(c(0x0C0806), c(0x2E1E14), c(0xD9A94C), c(0xFF7A1E), c(0x3A2418), 3, O_FIRE, M_DOTS, true, 0x0E0906, 0xFFD8A0),
            // Foreseen: pale glass pages, silver trim, a watching eye on every page, cracks of light round the ring
            new Theme(c(0x0A101C), c(0x2E3E5A), c(0xEEF4FF), c(0x9CC8FF), c(0x3A4A66), 3, O_BOLTS, M_CRESCENTS, false, 0x0C121E, 0xEAF2FF),
            // Ill Omen: ink-black pages, ash-white trim, a pale-blue calamity glint, a cracked coin on every page
            new Theme(c(0x06070C), c(0x1A1C2A), c(0xDCDCE4), c(0x5C8CFF), c(0x101220), 3, O_DROPS, M_RUNES, true, 0x08090E, 0xD8E4FF),
            // Masked Twins: pages split light and dark, gold trim, a mask on every page
            new Theme(c(0x0E0A12), c(0x3A2E48), c(0xF0D27A), c(0xE8E0FF), c(0x2A2034), 3, O_SMOKE, M_DOTS, true, 0x100C14, 0xFFF0D0),
    };
    /** The Scarlet Moon's ice (the Blood Grimoire under its mode): frosted blue pages, white trim, crystals of ice round the ring. */
    private static final Theme ICE_THEME = new Theme(c(0x08142A), c(0x2E5884), c(0xF2F8FF), c(0xBFE6FF), c(0xDDEEFF), 6, O_FROST, M_DOTS, false, 0x0A1828, 0xEAF6FF);

    /** The Wind Grimoire's Stellar side: midnight-blue pages, gold trim stamped with stars, an eight-point star in the middle. */
    private static final Theme STELLAR_THEME = new Theme(c(0x050A22), c(0x14204E), c(0xE8C068), c(0xFFD87A), c(0x1C2A60), 4, O_STARS, M_DOTS, false, 0x070C24, 0xFFE6A8);

    private static Theme theme(int book) { return book == ICE ? ICE_THEME : book == STELLAR ? STELLAR_THEME : THEMES[book >= 0 && book < THEMES.length ? book : 0]; }

    /** {page inside, page edge, trim, accent, panel, title} as RGB ints, for the grimoire book screen and others. */
    static int[] themeColors(int book) {
        Theme t = theme(book);
        return new int[]{rgb(t.pageIn), rgb(t.pageOut), rgb(t.trim), rgb(t.accent), t.panel, t.title};
    }

    private static int rgb(float[] c) { return ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255); }

    /**
     * What each page of the wheel is shaped like, beyond its colours: Asta's pages end in black blades, Yami's carry a
     * glowing crescent, Yuno's are feathers, Nozel's hold a mercury drop, Magna's end in embers, Luck's edge zigzags,
     * Mereoleona's sweep into claws, Zenon's are arches of rib, Klaus's are bolted plates, Vanessa's are stitched
     * patches, Finral's are little gates.
     */
    private static void pageDeco(BufferBuilder bb, Matrix4f m, int cx, int cy, int book, Theme th, double a0, double a1,
                                 double ri, double ro, float p, float A, double time) {
        double am = (a0 + a1) * 0.5, w = a1 - a0, mid = ri + (ro - ri) * 0.5;
        float[] ac = th.accent, t = th.trim;
        switch (book) {
            case 0 -> {   // Asta: a black blade standing on each page, red along its edge
                tri(bb, m, cx, cy, a0 + w * 0.12, ro, a1 - w * 0.12, ro, am + 0.02, ro + 5.0 + 3.0 * p, 0.02F, 0.0F, 0.02F, 0.95F * A);
                seg(bb, m, cx, cy, a0 + w * 0.12, ro, am + 0.02, ro + 5.0 + 3.0 * p, 0.8, ac[0], ac[1], ac[2], 0.85F * A);
            }
            case 1 -> {   // Yami: a crescent of violet light inside the page, and a thin inner rim
                ring(bb, m, cx, cy, ri + 3, ri + 8, a0 + w * 0.1, a1 - w * 0.1, ac[0], ac[1], ac[2], 0.0F, ac[0], ac[1], ac[2], (0.35F + 0.4F * p) * A, 10);
                ring(bb, m, cx, cy, ro - 9, ro - 8, a0 + w * 0.2, a1 - w * 0.2, t[0], t[1], t[2], 0.7F * A, t[0], t[1], t[2], 0.7F * A, 8);
            }
            case 2 -> {   // Yuno: a feather - a spine and a vane
                line(bb, m, cx, cy, am, ri + 3, ro - 1, 0.9, t[0], t[1], t[2], 0.85F * A);
                tri(bb, m, cx, cy, am - w * 0.3, ri + (ro - ri) * 0.42, am + w * 0.3, ri + (ro - ri) * 0.42, am, ro - 2, ac[0], ac[1], ac[2], (0.2F + 0.3F * p) * A);
                tri(bb, m, cx, cy, am - w * 0.2, ri + (ro - ri) * 0.18, am + w * 0.2, ri + (ro - ri) * 0.18, am, ri + (ro - ri) * 0.62, ac[0], ac[1], ac[2], 0.14F * A);
            }
            case 3 -> {   // Nozel: a drop of mercury hanging in each page
                double x = cx + Math.sin(am) * (mid + 3), y = cy - Math.cos(am) * (mid + 3);
                tri(bb, m, cx, cy, am - 0.045, mid - 4, am + 0.045, mid - 4, am, mid + 1, 0.7F, 0.76F, 0.86F, 0.8F * A);
                disc(bb, m, x, y, 2.6 + p, 0.66F, 0.72F, 0.82F, 0.95F * A);
                disc(bb, m, x - 0.8, y - 0.8, 0.9, 1.0F, 1.0F, 1.0F, 0.9F * A);
            }
            case 4 -> {   // Magna: embers rising off every page
                for (int i = 0; i < 3; i++) {
                    double a = a0 + w * (0.25 + 0.25 * i), h = 3 + 3 * Math.abs(Math.sin(time * 2.4 + am * 7 + i));
                    tri(bb, m, cx, cy, a - 0.03, ro, a + 0.03, ro, a, ro + h, 1.0F, 0.55F, 0.1F, 0.9F * A);
                }
            }
            case 5 -> {   // Luck: the page's outer edge cracks in a zigzag of bolt
                double r = ro - 1.5, a = a0 + w * 0.08;
                for (int k = 0; k < 6; k++) {
                    double a1n = a0 + w * (0.08 + 0.84 * (k + 1) / 6.0), r1 = ro - 1.5 + (k % 2 == 0 ? 3.2 : -0.6);
                    seg(bb, m, cx, cy, a, r, a1n, r1, 1.3, ac[0], ac[1], ac[2], 0.85F * A);
                    seg(bb, m, cx, cy, a, r, a1n, r1, 0.5, 1.0F, 1.0F, 1.0F, 0.9F * A);
                    a = a1n; r = r1;
                }
            }
            case 6 -> {   // Mereoleona: every page sweeps into a flame claw
                tri(bb, m, cx, cy, a0 + w * 0.1, ro, a1 - w * 0.25, ro, a1 + 0.05, ro + 6.0 + 3.0 * p, 0.85F, 0.1F, 0.05F, 0.95F * A);
                tri(bb, m, cx, cy, a0 + w * 0.3, ro, a1 - w * 0.4, ro, a1 - 0.02, ro + 3.5 + 2.0 * p, 1.0F, 0.62F, 0.25F, 0.9F * A);
            }
            case 7 -> {   // Zenon: each page an arch of rib, with a knuckle at its foot
                ring(bb, m, cx, cy, ro - 6, ro - 4.6, a0 + w * 0.12, a1 - w * 0.12, t[0], t[1], t[2], 0.9F * A, t[0], t[1], t[2], 0.9F * A, 8);
                line(bb, m, cx, cy, a0 + w * 0.12, ri + 3, ro - 5.3, 1.3, t[0], t[1], t[2], 0.9F * A);
                line(bb, m, cx, cy, a1 - w * 0.12, ri + 3, ro - 5.3, 1.3, t[0], t[1], t[2], 0.9F * A);
                disc(bb, m, cx + Math.sin(am) * (ri + 5), cy - Math.cos(am) * (ri + 5), 1.4, t[0], t[1], t[2], 0.95F * A);
            }
            case 8 -> {   // Klaus: bolted plates, a rivet in every corner
                for (int c = 0; c < 4; c++) {
                    double a = c < 2 ? a0 + w * 0.14 : a1 - w * 0.14, r = c % 2 == 0 ? ri + 4 : ro - 4;
                    disc(bb, m, cx + Math.sin(a) * r, cy - Math.cos(a) * r, 1.15, 0.82F, 0.86F, 0.92F, 0.95F * A);
                }
                ring(bb, m, cx, cy, ri + 2.5, ri + 3.1, a0 + w * 0.08, a1 - w * 0.08, t[0], t[1], t[2], 0.8F * A, t[0], t[1], t[2], 0.8F * A, 6);
            }
            case 9 -> {   // Vanessa: stitched patches - a dashed seam round every page and a needle in the middle
                for (int d = 0; d < 6; d++) {
                    double s0 = a0 + w * (0.08 + 0.15 * d);
                    ring(bb, m, cx, cy, ro - 4.2, ro - 3.4, s0, s0 + w * 0.09, t[0], t[1], t[2], 0.95F * A, t[0], t[1], t[2], 0.95F * A, 2);
                    ring(bb, m, cx, cy, ri + 3.4, ri + 4.2, s0, s0 + w * 0.09, t[0], t[1], t[2], 0.95F * A, t[0], t[1], t[2], 0.95F * A, 2);
                }
                line(bb, m, cx, cy, am, ri + 6, ro - 7, 0.7, ac[0], ac[1], ac[2], 0.5F * A);
            }
            case 10 -> {   // Finral: each page a little gate - an arch outline with a glowing doorway
                ring(bb, m, cx, cy, ro - 7, ro - 6, a0 + w * 0.2, a1 - w * 0.2, ac[0], ac[1], ac[2], 0.9F * A, ac[0], ac[1], ac[2], 0.9F * A, 8);
                line(bb, m, cx, cy, a0 + w * 0.2, ri + 4, ro - 6.5, 1.0, ac[0], ac[1], ac[2], 0.9F * A);
                line(bb, m, cx, cy, a1 - w * 0.2, ri + 4, ro - 6.5, 1.0, ac[0], ac[1], ac[2], 0.9F * A);
                ring(bb, m, cx, cy, ri + 5, ro - 7.5, a0 + w * 0.22, a1 - w * 0.22, ac[0], ac[1], ac[2], (0.08F + 0.2F * p) * A, ac[0], ac[1], ac[2], (0.04F + 0.12F * p) * A, 8);
            }
            case 11 -> {   // Noelle: a wave crest curling across each page, with a bubble above it
                double prevA = a0 + w * 0.12, prevR = mid - 2;
                for (int k = 1; k <= 6; k++) {
                    double aa = a0 + w * (0.12 + 0.76 * k / 6.0), rr = mid - 2 + Math.sin(k * 1.1 + time * 2.0 + am * 3) * 2.2;
                    seg(bb, m, cx, cy, prevA, prevR, aa, rr, 1.2, t[0], t[1], t[2], 0.85F * A);
                    prevA = aa; prevR = rr;
                }
                disc(bb, m, cx + Math.sin(am) * (mid + 6), cy - Math.cos(am) * (mid + 6), 1.5 + p, ac[0], ac[1], ac[2], 0.85F * A);
            }
            case 12 -> {   // Gauche: every page a small mirror - a framed pane with a diagonal glint
                ring(bb, m, cx, cy, ri + 5, ro - 5, a0 + w * 0.2, a1 - w * 0.2, t[0], t[1], t[2], 0.35F * A, t[0], t[1], t[2], 0.35F * A, 6);
                seg(bb, m, cx, cy, a0 + w * 0.3, ri + 7, a1 - w * 0.3, ro - 7, 0.9, ac[0], ac[1], ac[2], (0.5F + 0.4F * p) * A);
                seg(bb, m, cx, cy, a0 + w * 0.38, ri + 6, a1 - w * 0.22, ro - 9, 0.5, 1.0F, 1.0F, 1.0F, 0.6F * A);
            }
            case 14 -> {   // Fuegoleon: a tongue of flame on each page, a paler one inside it
                tri(bb, m, cx, cy, a0 + w * 0.2, ro - 3, a1 - w * 0.2, ro - 3, am, ro + 5.0 + 3.0 * p, ac[0], ac[1], ac[2], 0.9F * A);
                tri(bb, m, cx, cy, a0 + w * 0.38, ro - 3, a1 - w * 0.38, ro - 3, am, ro + 1.0 + 2.0 * p, t[0], t[1], t[2], 0.85F * A);
            }
            case 15 -> {   // Leopold: three claw marks raked across each page
                for (int k = 0; k < 3; k++) {
                    double o = (k - 1) * w * 0.2;
                    seg(bb, m, cx, cy, am + o - w * 0.12, ro - 4, am + o + w * 0.12, ri + 5, 1.1, ac[0], ac[1], ac[2], (0.75F + 0.2F * p) * A);
                }
            }
            case 16 -> {   // Jack: two thin cuts across each page, the second shorter, crossing
                seg(bb, m, cx, cy, a0 + w * 0.1, ro - 2, a1 - w * 0.1, ri + 3, 0.9, ac[0], ac[1], ac[2], 0.95F * A);
                seg(bb, m, cx, cy, a0 + w * 0.1, ro - 2, a1 - w * 0.1, ri + 3, 0.35, 1.0F, 1.0F, 1.0F, 0.95F * A);
                seg(bb, m, cx, cy, a0 + w * 0.3, ri + 3, a1 - w * 0.05, mid + 3, 0.6, ac[0], ac[1], ac[2], (0.4F + 0.4F * p) * A);
            }
            case 17 -> {   // Sol: a slab on each page, split by a crack
                ring(bb, m, cx, cy, ri + 4, ro - 4, a0 + w * 0.18, a1 - w * 0.18, t[0], t[1], t[2], 0.55F * A, t[0], t[1], t[2], 0.55F * A, 4);
                seg(bb, m, cx, cy, a0 + w * 0.3, ro - 5, am + w * 0.05, mid, 0.8, ac[0], ac[1], ac[2], 0.8F * A);
                seg(bb, m, cx, cy, am + w * 0.05, mid, a1 - w * 0.28, ri + 6, 0.8, ac[0], ac[1], ac[2], 0.8F * A);
            }
            case 18 -> {   // Julius: a small clock on each page - a cyan ring, two hands
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid, rr = 4.2 + p;
                float[] in = th.pageIn;
                disc(bb, m, px, py, rr, ac[0], ac[1], ac[2], 0.9F * A);
                disc(bb, m, px, py, rr - 1.0, in[0], in[1], in[2], 0.95F * A);
                double hh = time * 0.8 + am * 3, mm = time * 2.4 + am * 7;
                double hx = px + Math.sin(hh) * rr * 0.5, hy = py - Math.cos(hh) * rr * 0.5, mx = px + Math.sin(mm) * rr * 0.8, my = py - Math.cos(mm) * rr * 0.8;
                double pa = Math.atan2(px - cx, -(py - cy)), pr = Math.hypot(px - cx, py - cy);
                seg(bb, m, cx, cy, pa, pr, Math.atan2(hx - cx, -(hy - cy)), Math.hypot(hx - cx, hy - cy), 0.9, t[0], t[1], t[2], 0.95F * A);
                seg(bb, m, cx, cy, pa, pr, Math.atan2(mx - cx, -(my - cy)), Math.hypot(mx - cx, my - cy), 0.6, ac[0], ac[1], ac[2], 0.95F * A);
                disc(bb, m, px, py, 0.8, t[0], t[1], t[2], A);
            }
            case 19 -> {   // Patolli: a sword of light pointing out of each page, a star glint on its tip
                double tw = 0.7 + 0.3 * Math.sin(time * 3 + am * 5);
                seg(bb, m, cx, cy, am, ri + 4, am, ro - 3, 1.3, ac[0], ac[1], ac[2], 0.9F * A);
                seg(bb, m, cx, cy, am, ri + 4, am, ro - 3, 0.5, 1.0F, 1.0F, 1.0F, 0.95F * A);
                seg(bb, m, cx, cy, am - w * 0.14, ri + 8, am + w * 0.14, ri + 8, 0.8, t[0], t[1], t[2], 0.9F * A);
                double px = cx + Math.sin(am) * (ro - 3), py = cy - Math.cos(am) * (ro - 3);
                disc(bb, m, px, py, 1.4 * tw, 1.0F, 1.0F, 0.9F, (float) tw * A);
            }
            case 20 -> {   // Blood: a drop of blood hanging off each page's outer edge, a thin red vein down the page
                seg(bb, m, cx, cy, am, ri + 4, am, ro - 2, 0.9, ac[0] * 0.7F, ac[1], ac[2], (0.5F + 0.4F * p) * A);
                double px = cx + Math.sin(am) * (ro + 2 + 2 * p), py = cy - Math.cos(am) * (ro + 2 + 2 * p);
                tri(bb, m, cx, cy, am - 0.03, ro - 1, am + 0.03, ro - 1, am, ro + 2 + 2 * p, 0.6F, 0.03F, 0.08F, 0.95F * A);
                disc(bb, m, px, py, 2.0, 0.6F, 0.03F, 0.08F, 0.95F * A);
                disc(bb, m, px - 0.6, py - 0.6, 0.6, 1.0F, 0.7F, 0.7F, 0.9F * A);
            }
            case 21 -> {   // Gravity: a small black world in each page, a violet ring orbiting it
                double rr = mid + (ro - ri) * 0.08;
                double px = cx + Math.sin(am) * rr, py = cy - Math.cos(am) * rr;
                double tilt = time * 1.6 + am * 3;
                for (int k = 0; k < 10; k++) {
                    double q0 = k * Math.PI / 5 + tilt, q1 = (k + 1) * Math.PI / 5 + tilt;
                    double ax = px + Math.cos(q0) * 4.2, ay = py + Math.sin(q0) * 1.5, bx = px + Math.cos(q1) * 4.2, by = py + Math.sin(q1) * 1.5;
                    seg(bb, m, cx, cy, Math.atan2(ax - cx, -(ay - cy)), Math.hypot(ax - cx, ay - cy), Math.atan2(bx - cx, -(by - cy)), Math.hypot(bx - cx, by - cy), 0.5, ac[0], ac[1], ac[2], (0.5F + 0.4F * p) * A);
                }
                disc(bb, m, px, py, 2.4, 0.03F, 0.01F, 0.06F, A);
                disc(bb, m, px - 0.7, py - 0.7, 0.7, t[0], t[1], t[2], 0.8F * A);
            }
            case 22 -> {   // Sound: three arcs of sound rippling out of each page, the outer ones fainter
                for (int k = 0; k < 3; k++) {
                    double ph = (time * 0.8 + k / 3.0) % 1.0;
                    double rr = ri + 5 + (ro - ri - 8) * ph;
                    double half = w * (0.12 + 0.22 * ph);
                    for (int s = 0; s < 4; s++) {
                        double q0 = am - half + 2 * half * s / 4, q1 = am - half + 2 * half * (s + 1) / 4;
                        seg(bb, m, cx, cy, q0, rr, q1, rr, 0.7, ac[0], ac[1], ac[2], (float) (1 - ph) * 0.95F * A);
                    }
                }
                double px = cx + Math.sin(am) * (ri + 4), py = cy - Math.cos(am) * (ri + 4);
                disc(bb, m, px, py, 1.3, 1.0F, 1.0F, 1.0F, 0.9F * A);
            }
            case 23 -> {   // Ink: a brush stroke across each page, thick then thin, a drop hanging off its end
                double a2 = a0 + w * 0.2, a3 = a1 - w * 0.2;
                seg(bb, m, cx, cy, a2, mid - 4, am, mid + 2, 2.2, 0.02F, 0.02F, 0.06F, 0.95F * A);
                seg(bb, m, cx, cy, am, mid + 2, a3, mid + 5, 1.0, 0.02F, 0.02F, 0.06F, 0.95F * A);
                seg(bb, m, cx, cy, a2, mid - 4, a3, mid + 5, 0.4, ac[0], ac[1], ac[2], 0.5F * A);
                double px = cx + Math.sin(a3) * (mid + 8 + 2 * p), py = cy - Math.cos(a3) * (mid + 8 + 2 * p);
                disc(bb, m, px, py, 1.4, 0.02F, 0.02F, 0.06F, 0.95F * A);
            }
            case 24 -> {   // Error: a broken bar on each page, its colours slipping apart; it jumps now and then
                double jump = Math.floor(time * 4 + am * 7) % 3 - 1;
                double r0 = mid - 3 + jump, r1 = mid + 3 + jump;
                seg(bb, m, cx, cy, am - w * 0.25 + 0.03, r0, am + w * 0.1 + 0.03, r0, 1.4, 1.0F, 0.2F, 0.8F, 0.85F * A);
                seg(bb, m, cx, cy, am - w * 0.25 - 0.03, r0, am + w * 0.1 - 0.03, r0, 1.4, 0.2F, 0.95F, 1.0F, 0.85F * A);
                seg(bb, m, cx, cy, am - w * 0.05, r1, am + w * 0.28, r1, 1.0, 1.0F, 1.0F, 1.0F, 0.8F * A);
            }
            case 25 -> {   // Treasure: a gold ripple on each page, a blade point coming out of it
                double rr = mid + 1;
                double px = cx + Math.sin(am) * rr, py = cy - Math.cos(am) * rr;
                for (int k = 0; k < 10; k++) {
                    double q0 = k * Math.PI / 5, q1 = (k + 1) * Math.PI / 5;
                    double ax = px + Math.cos(q0) * 3.4, ay = py + Math.sin(q0) * 3.4, bx = px + Math.cos(q1) * 3.4, by = py + Math.sin(q1) * 3.4;
                    seg(bb, m, cx, cy, Math.atan2(ax - cx, -(ay - cy)), Math.hypot(ax - cx, ay - cy), Math.atan2(bx - cx, -(by - cy)), Math.hypot(bx - cx, by - cy), 0.6, ac[0], ac[1], ac[2], (0.6F + 0.3F * p) * A);
                }
                seg(bb, m, cx, cy, am, rr, am, rr + 6 + 2 * p, 1.2, 0.85F, 0.88F, 0.95F, 0.95F * A);
                disc(bb, m, px, py, 1.0, 1.0F, 0.95F, 0.75F, A);
            }
            case 26 -> {   // Chain: three links of chain hanging down each page, a gold glint on the last
                for (int k = 0; k < 3; k++) {
                    double r0 = ri + 5 + k * 5.2, ex = cx + Math.sin(am) * r0, ey = cy - Math.cos(am) * r0;
                    for (int q = 0; q < 8; q++) {
                        double b0 = q * Math.PI / 4, b1 = (q + 1) * Math.PI / 4, sx = k % 2 == 0 ? 1.6 : 0.9, sy = 2.9;
                        double x0 = ex + Math.cos(b0) * sx * Math.cos(am) - Math.sin(b0) * sy * Math.sin(am), y0 = ey + Math.cos(b0) * sx * Math.sin(am) + Math.sin(b0) * sy * Math.cos(am);
                        double x1 = ex + Math.cos(b1) * sx * Math.cos(am) - Math.sin(b1) * sy * Math.sin(am), y1 = ey + Math.cos(b1) * sx * Math.sin(am) + Math.sin(b1) * sy * Math.cos(am);
                        seg(bb, m, cx, cy, Math.atan2(x0 - cx, -(y0 - cy)), Math.hypot(x0 - cx, y0 - cy), Math.atan2(x1 - cx, -(y1 - cy)), Math.hypot(x1 - cx, y1 - cy), 0.7, t[0], t[1], t[2], 0.9F * A);
                    }
                }
                disc(bb, m, cx + Math.sin(am) * (ri + 15.4), cy - Math.cos(am) * (ri + 15.4), 0.9, ac[0], ac[1], ac[2], (0.5F + 0.5F * p) * A);
            }
            case 27 -> {   // Hunter: a saw's teeth along each page's outer edge, a drop of blood at its middle
                int teeth = 5;
                for (int k = 0; k < teeth; k++) {
                    double q0 = a0 + w * (0.1 + 0.8 * k / teeth), q1 = a0 + w * (0.1 + 0.8 * (k + 1) / teeth);
                    tri(bb, m, cx, cy, q0, ro - 5, q1, ro - 5, q1, ro - 1.5, t[0], t[1], t[2], 0.85F * A);
                }
                disc(bb, m, cx + Math.sin(am) * (mid - 2), cy - Math.cos(am) * (mid - 2), 1.3 + 0.3 * p, ac[0], ac[1], ac[2], 0.95F * A);
            }
            case 28 -> {   // Void: a square hole of nothing on each page, edged in white
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid, s2 = 3.2 + 0.6 * p;
                for (int k = 0; k < 4; k++) {   // its white edge
                    double c0 = k * Math.PI / 2 + am + Math.PI / 4, c1 = c0 + Math.PI / 2;
                    double x0 = px + Math.cos(c0) * s2 * 1.41, y0 = py + Math.sin(c0) * s2 * 1.41, x1 = px + Math.cos(c1) * s2 * 1.41, y1 = py + Math.sin(c1) * s2 * 1.41;
                    seg(bb, m, cx, cy, Math.atan2(x0 - cx, -(y0 - cy)), Math.hypot(x0 - cx, y0 - cy), Math.atan2(x1 - cx, -(y1 - cy)), Math.hypot(x1 - cx, y1 - cy), 0.6, 1.0F, 1.0F, 1.0F, 0.95F * A);
                }
                disc(bb, m, px, py, s2 * 0.9, 0.0F, 0.0F, 0.0F, A);
            }
            case 29 -> {   // Gambler: a die on each page, a different face on each
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid;
                disc(bb, m, px, py, 4.2, 0.96F, 0.94F, 0.88F, 0.95F * A);
                int face = 1 + (int) Math.floor(Math.abs(am) * 7.3) % 6;
                double[] pips = new double[][]{{0, 0}, {-1, -1, 1, 1}, {-1, -1, 0, 0, 1, 1}, {-1, -1, 1, -1, -1, 1, 1, 1}, {-1, -1, 1, -1, 0, 0, -1, 1, 1, 1}, {-1, -1, 1, -1, -1, 0, 1, 0, -1, 1, 1, 1}}[face - 1];
                for (int k = 0; k + 1 < pips.length; k += 2) disc(bb, m, px + pips[k] * 1.9, py + pips[k + 1] * 1.9, 0.75, face == 1 ? ac[0] : 0.1F, face == 1 ? ac[1] : 0.1F, face == 1 ? ac[2] : 0.1F, A);
            }
            case 30 -> {   // Tarot: a little card standing on each page, a gold star on it
                double r0 = ri + 4, r1 = ro - 4, half = w * 0.18;
                tri(bb, m, cx, cy, am - half, r0, am + half, r0, am + half, r1, 0.95F, 0.9F, 0.8F, 0.9F * A);
                tri(bb, m, cx, cy, am - half, r0, am + half, r1, am - half, r1, 0.95F, 0.9F, 0.8F, 0.9F * A);
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid;
                for (int k = 0; k < 4; k++) {
                    double sa = k * Math.PI / 4 + time * 0.5;
                    double x0 = px + Math.cos(sa) * 2.4, y0 = py + Math.sin(sa) * 2.4, x1 = px - Math.cos(sa) * 2.4, y1 = py - Math.sin(sa) * 2.4;
                    seg(bb, m, cx, cy, Math.atan2(x0 - cx, -(y0 - cy)), Math.hypot(x0 - cx, y0 - cy), Math.atan2(x1 - cx, -(y1 - cy)), Math.hypot(x1 - cx, y1 - cy), 0.5, t[0], t[1], t[2], 0.95F * A);
                }
            }
            case 31 -> {   // Abyss: a lure on a curving stalk hanging into each page, glowing
                seg(bb, m, cx, cy, a0 + w * 0.2, ro - 3, am, ro - 8, 0.6, 0.1F, 0.18F, 0.28F, 0.95F * A);
                seg(bb, m, cx, cy, am, ro - 8, am + w * 0.12, mid - 2, 0.6, 0.1F, 0.18F, 0.28F, 0.95F * A);
                double px = cx + Math.sin(am + w * 0.12) * (mid - 3), py = cy - Math.cos(am + w * 0.12) * (mid - 3);
                float glow = 0.6F + 0.4F * (float) Math.sin(time * 3 + am * 5);
                disc(bb, m, px, py, 2.6, ac[0], ac[1], ac[2], 0.3F * glow * A);
                disc(bb, m, px, py, 1.3, 0.85F, 1.0F, 0.95F, glow * A);
            }
            case 32 -> {   // Mech: a gear turning on each page
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid, spin = time * 1.5;
                for (int k = 0; k < 8; k++) {
                    double ga = spin + k * Math.PI / 4;
                    double x0 = px + Math.cos(ga) * 2.6, y0 = py + Math.sin(ga) * 2.6, x1 = px + Math.cos(ga) * 4.4, y1 = py + Math.sin(ga) * 4.4;
                    seg(bb, m, cx, cy, Math.atan2(x0 - cx, -(y0 - cy)), Math.hypot(x0 - cx, y0 - cy), Math.atan2(x1 - cx, -(y1 - cy)), Math.hypot(x1 - cx, y1 - cy), 0.9, t[0], t[1], t[2], 0.9F * A);
                }
                disc(bb, m, px, py, 3.0, t[0], t[1], t[2], 0.9F * A);
                disc(bb, m, px, py, 1.2, 0.05F, 0.05F, 0.06F, A);
            }
            case 33 -> {   // Weather: a little cloud on each page, and under it sun, rain or a bolt by turns
                double px = cx + Math.sin(am) * (mid + 2), py = cy - Math.cos(am) * (mid + 2);
                int kind = (int) Math.floor(Math.abs(am) * 5.1 + time * 0.25) % 3;
                if (kind == 0) disc(bb, m, px + 2.2, py - 1.8, 2.0, 1.0F, 0.83F, 0.3F, A);
                disc(bb, m, px - 1.6, py, 2.0, 0.95F, 0.97F, 1.0F, 0.95F * A);
                disc(bb, m, px + 0.8, py - 0.8, 2.5, 0.95F, 0.97F, 1.0F, 0.95F * A);
                disc(bb, m, px + 2.8, py + 0.2, 1.8, 0.95F, 0.97F, 1.0F, 0.95F * A);
                double rr = Math.hypot(px - cx, py - cy);
                if (kind == 1) for (int k = -1; k <= 1; k++) seg(bb, m, cx, cy, am + k * w * 0.1, rr - 3, am + k * w * 0.1 - 0.02, rr - 6.5, 0.5, 0.55F, 0.75F, 1.0F, 0.9F * A);
                if (kind == 2) { seg(bb, m, cx, cy, am, rr - 3, am + w * 0.06, rr - 5, 0.7, 1.0F, 0.9F, 0.3F, A); seg(bb, m, cx, cy, am + w * 0.06, rr - 5, am - w * 0.02, rr - 7.5, 0.7, 1.0F, 0.9F, 0.3F, A); }
            }
            case 34 -> {   // Overdrive: a heartbeat trace across each page - flat, a spike, flat - beating in turn round the ring
                double rr = mid, beatK = Math.max(0, 1 - ((time * 3.4 + (am + Math.PI) / (Math.PI * 2) * 4) % 4.0) * 1.5);
                double s0 = a0 + w * 0.12, s1 = am - w * 0.08, s2 = am - w * 0.02, s3 = am + w * 0.04, s4 = am + w * 0.1, s5 = a1 - w * 0.12;
                float br = 0.55F + 0.45F * (float) beatK;
                seg(bb, m, cx, cy, s0, rr, s1, rr, 0.7, ac[0], ac[1], ac[2], br * A);
                seg(bb, m, cx, cy, s1, rr, s2, rr + 6 + 2 * beatK, 0.7, 1.0F, 1.0F, 1.0F, br * A);
                seg(bb, m, cx, cy, s2, rr + 6 + 2 * beatK, s3, rr - 5, 0.7, 1.0F, 1.0F, 1.0F, br * A);
                seg(bb, m, cx, cy, s3, rr - 5, s4, rr, 0.7, ac[0], ac[1], ac[2], br * A);
                seg(bb, m, cx, cy, s4, rr, s5, rr, 0.7, ac[0], ac[1], ac[2], br * A);
            }
            case 36 -> {   // Shadow: a wisp of black smoke rising off each page, its tip burning blue
                double sway = Math.sin(time * 1.6 + am * 4) * w * 0.05;
                for (int k = 0; k < 6; k++) {
                    double r0 = mid - 6 + k * 2.2, r1 = r0 + 2.2;
                    float aa = (float) (1 - k / 6.0) * A;
                    seg(bb, m, cx, cy, am + sway * k / 6, r0, am + sway * (k + 1) / 6, r1, 1.1 - k * 0.12, k > 3 ? ac[0] : 0.05F, k > 3 ? ac[1] : 0.06F, k > 3 ? ac[2] : 0.12F, aa);
                }
            }
            case 35 -> {   // Dream: a little crescent moon on each page with a star beside it, the stars twinkling in turn
                double rr = mid, tw = 0.5 + 0.5 * Math.sin(time * 2.2 + am * 3);
                for (int k = 0; k <= 8; k++) {
                    double u0 = am - w * 0.12 + w * 0.24 * k / 8.0, u1 = am - w * 0.12 + w * 0.24 * (k + 1) / 8.0;
                    double b0 = 4.5 * Math.sin(Math.PI * k / 8.0), b1 = 4.5 * Math.sin(Math.PI * (k + 1) / 8.0);
                    if (k < 8) seg(bb, m, cx, cy, u0, rr + b0, u1, rr + b1, 0.9, 1.0F, 0.94F, 0.72F, 0.9F * A);
                }
                seg(bb, m, cx, cy, am + w * 0.2, rr + 5 - 2.5, am + w * 0.2, rr + 5 + 2.5, 0.6, ac[0], ac[1], ac[2], (float) (0.4 + 0.6 * tw) * A);
                seg(bb, m, cx, cy, am + w * 0.17, rr + 5, am + w * 0.23, rr + 5, 0.6, ac[0], ac[1], ac[2], (float) (0.4 + 0.6 * tw) * A);
            }
            case ICE -> {   // ice: a crystal standing in each page, frost feathering out from its foot
                double h = (ro - ri) * (0.62 + 0.12 * p);
                tri(bb, m, cx, cy, am - w * 0.1, ri + 4, am + w * 0.1, ri + 4, am, ri + 4 + h, 0.62F, 0.8F, 0.96F, 0.75F * A);
                tri(bb, m, cx, cy, am - w * 0.03, ri + 4, am + w * 0.05, ri + 4, am, ri + 4 + h * 0.96, 1.0F, 1.0F, 1.0F, 0.7F * A);
                seg(bb, m, cx, cy, am - w * 0.1, ri + 4, am - w * 0.32, ri + 9, 0.6, 0.85F, 0.93F, 1.0F, 0.6F * A);
                seg(bb, m, cx, cy, am + w * 0.1, ri + 4, am + w * 0.32, ri + 9, 0.6, 0.85F, 0.93F, 1.0F, 0.6F * A);
            }
            case PARASITE -> {   // Parasite: a vein branching through each page, its knot pulsing with the heartbeat
                double beat = 0.5 + 0.5 * Math.sin(time * 5 + am * 2);
                seg(bb, m, cx, cy, am, ri + 3, am + w * 0.06, mid, 1.2, ac[0], ac[1], ac[2], (0.55F + 0.35F * p) * A);
                seg(bb, m, cx, cy, am + w * 0.06, mid, am - w * 0.14, ro - 4, 0.9, ac[0], ac[1], ac[2], (0.5F + 0.3F * p) * A);
                seg(bb, m, cx, cy, am + w * 0.06, mid, am + w * 0.22, ro - 6, 0.7, ac[0], ac[1], ac[2], (0.45F + 0.3F * p) * A);
                double px = cx + Math.sin(am + w * 0.06) * mid, py = cy - Math.cos(am + w * 0.06) * mid;
                disc(bb, m, px, py, 1.6 + 0.8 * beat, ac[0], ac[1] * 0.6F, ac[2] * 0.6F, (0.7F + 0.3F * (float) beat) * A);
            }
            case HUNGER -> {   // Hunger Blade: a fang - a curved blade tooth - jutting out of each page's rim
                tri(bb, m, cx, cy, am - w * 0.14, ro - 1, am + w * 0.1, ro - 1, am + w * 0.04, ro + 5 + 3 * p, 0.9F, 0.86F, 0.78F, 0.95F * A);
                seg(bb, m, cx, cy, am - w * 0.14, ro - 1, am + w * 0.04, ro + 5 + 3 * p, 0.6, ac[0], ac[1], ac[2], 0.85F * A);
                seg(bb, m, cx, cy, am - w * 0.2, ri + 5, am + w * 0.2, ri + 5, 0.7, ac[0], ac[1], ac[2], (0.35F + 0.4F * p) * A);
            }
            case ARCHITECT -> {   // Architect: a drafted plan - a square with a cross through it, and a ruler line
                double rr = mid, d = 3.6 + 0.6 * p;
                seg(bb, m, cx, cy, am - w * 0.16, rr - d, am + w * 0.16, rr - d, 0.6, t[0], t[1], t[2], 0.9F * A);
                seg(bb, m, cx, cy, am + w * 0.16, rr - d, am + w * 0.16, rr + d, 0.6, t[0], t[1], t[2], 0.9F * A);
                seg(bb, m, cx, cy, am + w * 0.16, rr + d, am - w * 0.16, rr + d, 0.6, t[0], t[1], t[2], 0.9F * A);
                seg(bb, m, cx, cy, am - w * 0.16, rr + d, am - w * 0.16, rr - d, 0.6, t[0], t[1], t[2], 0.9F * A);
                seg(bb, m, cx, cy, am - w * 0.16, rr - d, am + w * 0.16, rr + d, 0.4, ac[0], ac[1], ac[2], 0.8F * A);
                seg(bb, m, cx, cy, am - w * 0.3, ro - 3, am + w * 0.3, ro - 3, 0.5, ac[0], ac[1], ac[2], (0.4F + 0.4F * p) * A);
            }
            case MERIDIAN -> {   // Meridian: a little sun on each page, its rays turning
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid;
                for (int k = 0; k < 8; k++) {
                    double ra = time * 0.8 + k * Math.PI / 4;
                    double ax = px + Math.cos(ra) * 3.2, ay = py + Math.sin(ra) * 3.2, bx = px + Math.cos(ra) * (5.0 + p), by = py + Math.sin(ra) * (5.0 + p);
                    seg(bb, m, cx, cy, Math.atan2(ax - cx, -(ay - cy)), Math.hypot(ax - cx, ay - cy), Math.atan2(bx - cx, -(by - cy)), Math.hypot(bx - cx, by - cy), 0.55, ac[0], ac[1], ac[2], 0.9F * A);
                }
                disc(bb, m, px, py, 2.6, ac[0], ac[1], ac[2], A);
                disc(bb, m, px, py, 1.5, 1.0F, 0.97F, 0.85F, A);
            }
            case BOUND -> {   // Bound Demon: three claw marks torn across each page, crimson in the wound
                for (int k = -1; k <= 1; k++) {
                    double o = k * w * 0.11;
                    seg(bb, m, cx, cy, am + o - w * 0.08, ro - 3, am + o + w * 0.08, ri + 4, 1.3, 0.02F, 0.02F, 0.05F, 0.95F * A);
                    seg(bb, m, cx, cy, am + o - w * 0.08, ro - 3, am + o + w * 0.08, ri + 4, 0.5, ac[0], ac[1], ac[2], (0.6F + 0.35F * p) * A);
                }
            }
            case VECTOR -> {   // Vector: an arrow pointing out of each page - a vector - its head white
                seg(bb, m, cx, cy, am, ri + 4, am, ro - 2 + 2 * p, 0.9, t[0], t[1], t[2], 0.95F * A);
                tri(bb, m, cx, cy, am - w * 0.1, ro - 5 + 2 * p, am + w * 0.1, ro - 5 + 2 * p, am, ro + 1 + 2 * p, 1.0F, 1.0F, 1.0F, 0.95F * A);
                seg(bb, m, cx, cy, am - w * 0.22, mid - 2, am - w * 0.22, mid + 3, 0.5, ac[0], ac[1], ac[2], 0.6F * A);
            }
            case FUSE -> {   // Quiet Fuse: a bomb on each page, its wick fizzing
                double px = cx + Math.sin(am) * (mid - 1.5), py = cy - Math.cos(am) * (mid - 1.5);
                disc(bb, m, px, py, 3.3, 0.06F, 0.05F, 0.05F, 0.97F * A);
                disc(bb, m, px - 1.1, py - 1.1, 0.9, 0.6F, 0.6F, 0.65F, 0.8F * A);
                double fz = 0.5 + 0.5 * Math.sin(time * 9 + am * 5);
                seg(bb, m, cx, cy, am, mid + 1.6, am + w * 0.08, mid + 5, 0.6, t[0], t[1], t[2], 0.9F * A);
                double sx = cx + Math.sin(am + w * 0.08) * (mid + 5.5), sy = cy - Math.cos(am + w * 0.08) * (mid + 5.5);
                disc(bb, m, sx, sy, 0.9 + 0.6 * fz, ac[0], ac[1], ac[2], (0.6F + 0.4F * (float) fz) * A);
            }
            case FORESEEN -> {   // Foreseen: an eye on each page, its pupil following the turn of the ring
                double rr = mid;
                for (int k = 0; k < 8; k++) {   // the eye's lids
                    double u0 = am - w * 0.17 + w * 0.34 * k / 8.0, u1 = am - w * 0.17 + w * 0.34 * (k + 1) / 8.0;
                    double b0 = 3.2 * Math.sin(Math.PI * k / 8.0), b1 = 3.2 * Math.sin(Math.PI * (k + 1) / 8.0);
                    seg(bb, m, cx, cy, u0, rr + b0, u1, rr + b1, 0.6, t[0], t[1], t[2], 0.9F * A);
                    seg(bb, m, cx, cy, u0, rr - b0, u1, rr - b1, 0.6, t[0], t[1], t[2], 0.9F * A);
                }
                double look = Math.sin(time * 0.9 + am) * w * 0.05;
                double px = cx + Math.sin(am + look) * rr, py = cy - Math.cos(am + look) * rr;
                disc(bb, m, px, py, 1.7 + 0.4 * p, ac[0], ac[1], ac[2], A);
                disc(bb, m, px, py, 0.8, 0.02F, 0.03F, 0.06F, A);
            }
            case OMEN -> {   // Ill Omen: a coin on each page with a crack through it
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid;
                disc(bb, m, px, py, 3.6, t[0] * 0.75F, t[1] * 0.75F, t[2] * 0.7F, 0.95F * A);
                disc(bb, m, px, py, 2.8, 0.12F, 0.13F, 0.18F, 0.95F * A);
                seg(bb, m, cx, cy, am - w * 0.06, mid + 3.4, am + w * 0.02, mid, 0.5, ac[0], ac[1], ac[2], (0.6F + 0.4F * p) * A);
                seg(bb, m, cx, cy, am + w * 0.02, mid, am - w * 0.03, mid - 3.4, 0.5, ac[0], ac[1], ac[2], (0.6F + 0.4F * p) * A);
            }
            case TWINS -> {   // Masked Twins: a mask on each page - half pale, half dark - with two eye slits
                double px = cx + Math.sin(am) * mid, py = cy - Math.cos(am) * mid;
                disc(bb, m, px, py, 4.0, 0.92F, 0.9F, 0.96F, 0.95F * A);
                disc(bb, m, px + 1.4, py, 2.6, 0.08F, 0.06F, 0.1F, 0.9F * A);
                disc(bb, m, px - 1.6, py - 1.0, 0.7, 0.05F, 0.05F, 0.08F, A);
                disc(bb, m, px + 1.6, py - 1.0, 0.7, ac[0], ac[1], ac[2], A);
            }
            case 13 -> {   // Langris: a straight cut of violet light across each page, with a crack off it
                seg(bb, m, cx, cy, a0 + w * 0.12, ro - 3, a1 - w * 0.12, ri + 4, 1.4, ac[0], ac[1], ac[2], 0.9F * A);
                seg(bb, m, cx, cy, a0 + w * 0.12, ro - 3, a1 - w * 0.12, ri + 4, 0.5, 1.0F, 0.9F, 1.0F, 0.9F * A);
                seg(bb, m, cx, cy, am, mid, a1 - w * 0.05, mid + 6, 0.7, ac[0], ac[1], ac[2], (0.4F + 0.4F * p) * A);
            }
        }
    }

    /** The marks turning between the two outer rings. */
    private static void marks(BufferBuilder bb, Matrix4f m, int cx, int cy, Theme th, double rOut, double time, float A) {
        float[] t = th.trim;
        int n = 48;
        for (int i = 0; i < n; i++) {
            double a = i * TAU / n + time * 0.15;
            boolean big = i % 4 == 0;
            switch (th.marks) {
                case M_DOTS -> { if (big || i % 2 == 0) ring(bb, m, cx, cy, rOut + 5.5, rOut + (big ? 8.0 : 7.0), a - 0.02, a + 0.02, t[0], t[1], t[2], 0.85F * A, t[0], t[1], t[2], 0.85F * A, 2); }
                case M_CRESCENTS -> { if (big) ring(bb, m, cx, cy, rOut + 5.0, rOut + 7.8, a - 0.09, a + 0.09, t[0], t[1], t[2], 0.0F, t[0], t[1], t[2], 0.9F * A, 4); }
                case M_NOTCHES -> line(bb, m, cx, cy, a, rOut + 3.2, rOut + (big ? 7.0 : 5.0), big ? 1.6 : 0.8, t[0], t[1], t[2], 0.75F * A);
                default -> line(bb, m, cx, cy, a, rOut + 4.5, rOut + 4.5 + (big ? 5.0 : 2.5), big ? 1.4 : 0.9, t[0], t[1], t[2], 0.8F * A);
            }
        }
    }

    /** The grimoire's own ornament round the outside of the wheel, always gently moving. */
    private static void ornaments(BufferBuilder bb, Matrix4f m, int cx, int cy, Theme th, double base, float ease, double time, float A) {
        float[] col = th.accent, t = th.trim;
        switch (th.ornament) {
            case O_SMOKE -> {   // darkness drifting round the ring, swelling and thinning
                for (int i = 0; i < 16; i++) {
                    double a = i * TAU / 16 + time * 0.12 + Math.sin(time * 0.8 + i) * 0.06;
                    double r = (3.0 + 2.5 * (0.5 + 0.5 * Math.sin(time * 1.7 + i * 2.1))) * ease;
                    double d = base + 2.0 + r * 0.6;
                    disc(bb, m, cx + Math.sin(a) * d, cy - Math.cos(a) * d, r, 0.02F, 0.0F, 0.04F, 0.8F * A);
                    disc(bb, m, cx + Math.sin(a) * d, cy - Math.cos(a) * d, r * 0.45, col[0] * 0.5F, col[1] * 0.5F, col[2] * 0.5F, 0.35F * A);
                }
            }
            case O_WIND -> {   // wind arcs racing round in two directions
                for (int i = 0; i < 6; i++) {
                    double a0 = i * TAU / 6 + time * 1.1;
                    ring(bb, m, cx, cy, base + 2.0, base + 3.4, a0, a0 + 0.7, col[0], col[1], col[2], 0.0F, 1.0F, 1.0F, 1.0F, 0.85F * A, 10);
                    double b0 = i * TAU / 6 - time * 0.7 + 0.5;
                    ring(bb, m, cx, cy, base + 6.0, base + 7.0, b0, b0 + 0.45, col[0], col[1], col[2], 0.0F, col[0], col[1], col[2], 0.7F * A, 8);
                }
            }
            case O_DROPS -> {   // mercury drops hanging off the ring, swaying
                for (int i = 0; i < 12; i++) {
                    double a = i * TAU / 12 + Math.sin(time * 1.2 + i) * 0.03;
                    double len = (6.0 + 1.5 * Math.sin(time * 2.0 + i * 1.3)) * ease;
                    double tipR = base + len;
                    double x = cx + Math.sin(a) * (tipR - 2.2), y = cy - Math.cos(a) * (tipR - 2.2);
                    tri(bb, m, cx, cy, a - 0.04, base, a + 0.04, base, a, tipR - 2.0, 0.62F, 0.67F, 0.75F, 0.95F * A);
                    disc(bb, m, x, y, 2.4, 0.62F, 0.67F, 0.75F, 0.95F * A);
                    disc(bb, m, x - 0.7, y - 0.7, 0.8, 1.0F, 1.0F, 1.0F, 0.9F * A);
                }
            }
            case O_FIRE -> {   // roaring flames, orange with yellow hearts
                for (int f = 0; f < 22; f++) {
                    double a = f * TAU / 22 + Math.sin(time * 0.9 + f) * 0.05;
                    double h = (6.0 + 5.0 * Math.abs(Math.sin(time * 3.7 + f * 1.3))) * ease;
                    tri(bb, m, cx, cy, a - 0.09, base, a + 0.09, base, a + Math.sin(time * 2.6 + f) * 0.06, base + h, 0.9F, 0.25F, 0.04F, 0.9F * A);
                    tri(bb, m, cx, cy, a - 0.045, base, a + 0.045, base, a, base + h * 0.55, 1.0F, 0.85F, 0.3F, 0.85F * A);
                }
            }
            case O_BOLTS -> {   // lightning crackling off the ring, re-forking several times a second
                java.util.Random rnd = new java.util.Random((long) (time * 9.0));
                for (int b = 0; b < 8; b++) {
                    double a = b * TAU / 8 + rnd.nextDouble() * 0.3, r0 = base;
                    for (int s = 0; s < 3; s++) {
                        double a1 = a + (rnd.nextDouble() - 0.5) * 0.12, r1 = r0 + (3.0 + rnd.nextDouble() * 2.5) * ease;
                        seg(bb, m, cx, cy, a, r0, a1, r1, 2.2, col[0], col[1], col[2], 0.45F * A);
                        seg(bb, m, cx, cy, a, r0, a1, r1, 0.9, 0.92F, 0.97F, 1.0F, 0.95F * A);
                        a = a1; r0 = r1;
                    }
                }
            }
            case O_MANE -> {   // a lion's mane: curved flame claws sweeping round, swaying
                for (int i = 0; i < 20; i++) {
                    double a = i * TAU / 20 + Math.sin(time * 1.1 + i * 0.7) * 0.04;
                    double h = (8.0 + 3.0 * Math.sin(time * 2.3 + i)) * ease;
                    tri(bb, m, cx, cy, a - 0.1, base, a + 0.08, base, a + 0.16, base + h, 0.85F, 0.08F, 0.05F, 0.92F * A);
                    tri(bb, m, cx, cy, a - 0.05, base, a + 0.04, base, a + 0.1, base + h * 0.6, 1.0F, 0.62F, 0.25F, 0.85F * A);
                }
            }
            case O_BONES -> {   // ribs of bone standing round the ring, each with a knuckle at the tip
                for (int i = 0; i < 16; i++) {
                    double a = i * TAU / 16 + time * 0.05;
                    double len = (6.0 + (i % 2) * 2.0) * ease;
                    line(bb, m, cx, cy, a, base, base + len, 1.6, t[0], t[1], t[2], 0.95F * A);
                    double x = cx + Math.sin(a) * (base + len), y = cy - Math.cos(a) * (base + len);
                    double sx = Math.cos(a) * 1.1, sy = Math.sin(a) * 1.1;
                    disc(bb, m, x + sx, y + sy, 1.3, t[0], t[1], t[2], 0.95F * A);
                    disc(bb, m, x - sx, y - sy, 1.3, t[0], t[1], t[2], 0.95F * A);
                }
            }
            case O_BLOOD -> {   // blood running down off the ring in drops that stretch, fall and gather again
                for (int i = 0; i < 14; i++) {
                    double a = i * TAU / 14 + 0.11 * i % 0.3;
                    double ph = (time * 0.35 + i * 0.37) % 1.0;
                    double len = (3.0 + 7.0 * ph) * ease;
                    tri(bb, m, cx, cy, a - 0.035, base, a + 0.035, base, a, base + len, 0.55F, 0.02F, 0.06F, 0.95F * A);
                    double x = cx + Math.sin(a) * (base + len), y = cy - Math.cos(a) * (base + len);
                    disc(bb, m, x, y, 1.6 + 0.6 * ph, 0.6F, 0.03F, 0.08F, 0.95F * A);
                    disc(bb, m, x - 0.5, y - 0.5, 0.5, 1.0F, 0.7F, 0.7F, 0.8F * A);
                    if (ph > 0.75) {   // a drop letting go
                        double d = base + len + (ph - 0.75) * 40 * ease;
                        double dx = cx + Math.sin(a) * d, dy = cy - Math.cos(a) * d;
                        disc(bb, m, dx, dy, 1.2, 0.6F, 0.03F, 0.08F, (float) (1 - (ph - 0.75) * 4) * 0.9F * A);
                    }
                }
            }
            case O_STARS -> {   // gold stars stamped round the ring, twinkling, a fine band under them
                ring(bb, m, cx, cy, base, base + 1.4, 0, TAU, 0.91F, 0.75F, 0.4F, 0.55F * A, 0.91F, 0.75F, 0.4F, 0.0F, 72);
                for (int i = 0; i < 16; i++) {
                    double a = i * TAU / 16 + time * 0.02;
                    double r = base + (i % 2 == 0 ? 6.0 : 4.0) * ease;
                    float tw = (float) (0.65 + 0.35 * Math.sin(time * 1.7 + i * 2.3));
                    double len = (i % 2 == 0 ? 3.6 : 2.2) * tw;
                    int x = (int) Math.round(cx + Math.sin(a) * r), y = (int) Math.round(cy - Math.cos(a) * r);
                    line(bb, m, x, y, 0, -len, len, 0.9, 1.0F, 0.85F, 0.45F, tw * A);
                    line(bb, m, x, y, Math.PI / 2, -len, len, 0.9, 1.0F, 0.85F, 0.45F, tw * A);
                    line(bb, m, x, y, Math.PI / 4, -len * 0.45, len * 0.45, 0.6, 1.0F, 1.0F, 0.9F, tw * A);
                    line(bb, m, x, y, -Math.PI / 4, -len * 0.45, len * 0.45, 0.6, 1.0F, 1.0F, 0.9F, tw * A);
                }
            }
            case O_FROST -> {   // crystals of ice standing round the ring, glinting, with frost between them
                ring(bb, m, cx, cy, base, base + 2.0, 0, TAU, 0.85F, 0.93F, 1.0F, 0.5F * A, 0.85F, 0.93F, 1.0F, 0.0F, 72);
                for (int i = 0; i < 24; i++) {
                    double a = i * TAU / 24 + time * 0.03;
                    double h = (i % 3 == 0 ? 10.0 : i % 3 == 1 ? 6.0 : 4.0) * ease * (0.92 + 0.08 * Math.sin(time * 1.3 + i));
                    double wa = i % 3 == 0 ? 0.05 : 0.035;
                    tri(bb, m, cx, cy, a - wa, base, a + wa, base, a, base + h, 0.62F, 0.8F, 0.96F, 0.85F * A);
                    tri(bb, m, cx, cy, a - wa * 0.4, base, a + wa * 0.15, base, a, base + h * 0.95, 1.0F, 1.0F, 1.0F, 0.75F * A);
                    float tw = (float) Math.max(0, Math.sin(time * 2.2 + i * 1.7));
                    if (i % 3 == 0 && tw > 0.6F) {   // a glint on the tip
                        double x = cx + Math.sin(a) * (base + h), y = cy - Math.cos(a) * (base + h);
                        line(bb, m, (int) Math.round(x), (int) Math.round(y), 0, -2.5 * tw, 2.5 * tw, 0.7, 1, 1, 1, tw * A);
                        line(bb, m, (int) Math.round(x), (int) Math.round(y), Math.PI / 2, -2.5 * tw, 2.5 * tw, 0.7, 1, 1, 1, tw * A);
                    }
                }
            }
            case O_RIVETS -> {   // a riveted steel band with seams
                ring(bb, m, cx, cy, base + 1.0, base + 5.0, 0, TAU, 0.3F, 0.34F, 0.4F, 0.95F * A, 0.48F, 0.53F, 0.6F, 0.95F * A, 72);
                for (int i = 0; i < 24; i++) {
                    double a = i * TAU / 24;
                    double x = cx + Math.sin(a) * (base + 3.0), y = cy - Math.cos(a) * (base + 3.0);
                    disc(bb, m, x, y, 1.1, 0.82F, 0.86F, 0.92F, 0.95F * A);
                    if (i % 3 == 0) line(bb, m, cx, cy, a + TAU / 48, base + 1.0, base + 5.0, 0.7, 0.12F, 0.13F, 0.16F, 0.9F * A);
                }
            }
            default -> {   // Asta: jagged black flames with a red heart
                for (int f = 0; f < 18; f++) {
                    double a = f * TAU / 18 + Math.sin(time * 0.7 + f) * 0.08;
                    double h = (5.0 + 4.0 * Math.abs(Math.sin(time * 3.1 + f * 1.7))) * ease;
                    double sway = Math.sin(time * 2 + f) * 0.05;
                    tri(bb, m, cx, cy, a - 0.08, base, a + 0.02, base, a - 0.03 + sway, base + h, 0.02F, 0.0F, 0.02F, 0.9F * A);
                    tri(bb, m, cx, cy, a - 0.01, base, a + 0.08, base, a + 0.05 + sway, base + h * 0.75, 0.02F, 0.0F, 0.02F, 0.9F * A);
                    tri(bb, m, cx, cy, a - 0.035, base, a + 0.035, base, a + sway * 0.5, base + h * 0.5, col[0] * 0.8F, col[1] * 0.8F, col[2] * 0.8F, 0.55F * A);
                }
            }
        }
    }

    /** A straight segment between two polar points, w wide. */
    private static void seg(BufferBuilder bb, Matrix4f m, int cx, int cy, double a0, double r0, double a1, double r1, double w, float r, float g, float b, float al) {
        float x0 = px(cx, a0, r0), y0 = py(cy, a0, r0), x1 = px(cx, a1, r1), y1 = py(cy, a1, r1);
        double dx = x1 - x0, dy = y1 - y0, len = Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy));
        float nx = (float) (-dy / len * w * 0.5), ny = (float) (dx / len * w * 0.5);
        v(bb, m, x0 - nx, y0 - ny, r, g, b, al); v(bb, m, x1 + nx, y1 + ny, r, g, b, al); v(bb, m, x1 - nx, y1 - ny, r, g, b, al);
        v(bb, m, x0 - nx, y0 - ny, r, g, b, al); v(bb, m, x0 + nx, y0 + ny, r, g, b, al); v(bb, m, x1 + nx, y1 + ny, r, g, b, al);
    }

    /** The page under the wheel: name, level, mana, cooldown - in the grimoire's colours. */
    private static void infoPage(GuiGraphics g, Font font, LocalPlayer pl, SpellSelectionManager sm, SpellData sd, int sel, int cx, int top, Theme th, float A) {
        AbstractSpell sp = sd.getSpell();
        int lvl = sp.getLevelFor(sd.getLevel(), pl);
        boolean hidden = false;
        try {
            ItemStack bk = Utils.getPlayerSpellbookStack(pl);
            hidden = MasteryClient.enabled() && bk != null && GrimoireMastery.lockedFor(bk, sp.getSpellResource().getPath());
        } catch (Throwable ignored) {}
        Component name = hidden ? sp.getDisplayName(pl).copy().withStyle(net.minecraft.ChatFormatting.OBFUSCATED) : sp.getDisplayName(pl);   // not unlocked yet: scribbled
        Component level = Component.translatable("ui.irons_spellbooks.level", lvl);
        Component mana = Component.translatable("ui.irons_spellbooks.mana_cost", sp.getManaCost(lvl)).withStyle(net.minecraft.ChatFormatting.AQUA);
        Component cool = null;
        try {
            int cdTicks = io.redspace.ironsspellbooks.capabilities.magic.MagicManager.getEffectiveSpellCooldown(sp, pl, sm.getSpellSlot(sel).getCastSource());
            cool = Component.translatable("tooltip.irons_spellbooks.cooldown_length_seconds", Utils.timeFromTicks(cdTicks, 1)).withStyle(net.minecraft.ChatFormatting.YELLOW);
        } catch (Throwable ignored) {}
        java.util.List<Component> info = new java.util.ArrayList<>();   // damage etc., as the spell itself reports it
        try {
            for (Component c : sp.getUniqueInfo(lvl, pl)) { if (info.size() < 2) info.add(c); }
            if (info.isEmpty()) info.add(Component.translatable("ui.irons_spellbooks.damage", String.format("%.1f", sp.getSpellPower(lvl, pl))));
        } catch (Throwable ignored) {}
        int w = Math.max(font.width(name), Math.max(font.width(mana), cool == null ? 0 : font.width(cool)));
        for (Component c : info) w = Math.max(w, font.width(c));
        w += 18;
        int h = (cool == null ? 34 : 44) + info.size() * 10;
        top = Math.max(2, top - h);   // 'top' comes in as the bottom edge: the page sits above the wheel
        int x0 = cx - w / 2, x1 = cx + w / 2;
        int a = Mth.clamp((int) (A * 255), 8, 255);
        g.fill(x0, top, x1, top + h, (int) (A * 0xD8) << 24 | th.panel);
        float[] t = th.trim, col = th.accent;
        int trim = a << 24 | ((int) (t[0] * 255) << 16) | ((int) (t[1] * 255) << 8) | (int) (t[2] * 255);
        g.fill(x0, top, x1, top + 1, trim); g.fill(x0, top + h - 1, x1, top + h, trim);
        g.fill(x0, top, x0 + 1, top + h, trim); g.fill(x1 - 1, top, x1, top + h, trim);
        g.fill(x0 + 2, top + 2, x0 + 4, top + 4, trim); g.fill(x1 - 4, top + 2, x1 - 2, top + 4, trim);   // corner studs
        int accent = a << 24 | ((int) (col[0] * 255) << 16) | ((int) (col[1] * 255) << 8) | (int) (col[2] * 255);
        g.fill(x0 + 3, top + 12, x1 - 3, top + 13, accent);
        g.drawCenteredString(font, name, cx, top + 3, th.title | a << 24);
        g.drawCenteredString(font, level, cx, top + 15, 0xBFB49A | a << 24);
        g.drawCenteredString(font, mana, cx, top + 25, 0xFFFFFF | a << 24);
        int ly = top + 35;
        if (cool != null) { g.drawCenteredString(font, cool, cx, ly, 0xFFFFFF | a << 24); ly += 10; }
        for (Component c : info) { g.drawCenteredString(font, c, cx, ly, 0xFF8A70 | a << 24); ly += 10; }
    }

    private static ResourceLocation icon(AbstractSpell sp) {
        if (com.ironspellgrimoire.spells.IceView.applies(sp)) return com.ironspellgrimoire.spells.IceView.icon(sp);
        ResourceLocation id = sp.getSpellResource();
        return new ResourceLocation(id.getNamespace(), "textures/gui/spell_icons/" + id.getPath() + ".png");
    }

    private static float backOut(float x) {
        float c1 = 1.4F, c3 = c1 + 1.0F;
        float t = x - 1.0F;
        return 1.0F + c3 * t * t * t + c1 * t * t;
    }

    // ------------------------------------------------------------------ shapes (GUI space; angle 0 = up, clockwise)
    private static float px(int cx, double a, double r) { return (float) (cx + Math.sin(a) * r); }
    private static float py(int cy, double a, double r) { return (float) (cy - Math.cos(a) * r); }

    private static void v(BufferBuilder bb, Matrix4f m, float x, float y, float r, float g, float b, float a) {
        bb.vertex(m, x, y, 0.0F).color(r, g, b, a).endVertex();
    }

    /** An annular sector from radius r0 to r1 and angle a0 to a1, coloured inner -> outer. */
    private static void ring(BufferBuilder bb, Matrix4f m, int cx, int cy, double r0, double r1, double a0, double a1,
                             float ir, float ig, float ib, float ia, float or, float og, float ob, float oa, int seg) {
        for (int s = 0; s < seg; s++) {
            double b0 = a0 + (a1 - a0) * s / seg, b1 = a0 + (a1 - a0) * (s + 1) / seg;
            float x00 = px(cx, b0, r0), y00 = py(cy, b0, r0), x01 = px(cx, b0, r1), y01 = py(cy, b0, r1);
            float x10 = px(cx, b1, r0), y10 = py(cy, b1, r0), x11 = px(cx, b1, r1), y11 = py(cy, b1, r1);
            v(bb, m, x00, y00, ir, ig, ib, ia); v(bb, m, x11, y11, or, og, ob, oa); v(bb, m, x01, y01, or, og, ob, oa);
            v(bb, m, x00, y00, ir, ig, ib, ia); v(bb, m, x10, y10, ir, ig, ib, ia); v(bb, m, x11, y11, or, og, ob, oa);
        }
    }

    /** A radial line at angle a from r0 to r1, w wide. */
    private static void line(BufferBuilder bb, Matrix4f m, int cx, int cy, double a, double r0, double r1, double w, float r, float g, float b, float al) {
        double sx = Math.cos(a) * w * 0.5, sy = Math.sin(a) * w * 0.5;
        float x0 = px(cx, a, r0), y0 = py(cy, a, r0), x1 = px(cx, a, r1), y1 = py(cy, a, r1);
        v(bb, m, (float) (x0 - sx), (float) (y0 - sy), r, g, b, al); v(bb, m, (float) (x1 + sx), (float) (y1 + sy), r, g, b, al); v(bb, m, (float) (x1 - sx), (float) (y1 - sy), r, g, b, al);
        v(bb, m, (float) (x0 - sx), (float) (y0 - sy), r, g, b, al); v(bb, m, (float) (x0 + sx), (float) (y0 + sy), r, g, b, al); v(bb, m, (float) (x1 + sx), (float) (y1 + sy), r, g, b, al);
    }

    /** A triangle given in polar points. */
    private static void tri(BufferBuilder bb, Matrix4f m, int cx, int cy, double a0, double r0, double a1, double r1, double a2, double r2, float r, float g, float b, float al) {
        v(bb, m, px(cx, a0, r0), py(cy, a0, r0), r, g, b, al);
        v(bb, m, px(cx, a2, r2), py(cy, a2, r2), r, g, b, al);
        v(bb, m, px(cx, a1, r1), py(cy, a1, r1), r, g, b, al);
    }

    /** A filled disc at (x, y). */
    private static void disc(BufferBuilder bb, Matrix4f m, double x, double y, double rad, float r, float g, float b, float al) {
        int seg = 18;
        for (int s = 0; s < seg; s++) {
            double a0 = s * TAU / seg, a1 = (s + 1) * TAU / seg;
            v(bb, m, (float) x, (float) y, r, g, b, al);
            v(bb, m, (float) (x + Math.sin(a1) * rad), (float) (y - Math.cos(a1) * rad), r, g, b, al);
            v(bb, m, (float) (x + Math.sin(a0) * rad), (float) (y - Math.cos(a0) * rad), r, g, b, al);
        }
    }

    // Asta's five-leaf clover: five broad heart-shaped leaves, each the union of two round lobes seen from the
    // centre, with a shallow notch at the top, deep rounded V's between neighbours and a thin straight slit between
    // them down to the middle.
    private static final double H_D = 0.545, H_OFF = 0.105, H_RAD = 0.248, H_GAP = 0.03;

    /** Distance from the centre to the leaf's edge along local angle phi (0 = the leaf's axis), 0 if past its side. */
    private static double heartEdge(double phi) {
        double dx = Math.cos(phi), dy = Math.sin(phi), best = 0.0;
        for (int s = -1; s <= 1; s += 2) {
            double cxl = H_D, cyl = H_OFF * s;
            double bq = dx * cxl + dy * cyl, cq = cxl * cxl + cyl * cyl - H_RAD * H_RAD, disc = bq * bq - cq;
            if (disc >= 0) best = Math.max(best, bq + Math.sqrt(disc));
        }
        return best;
    }

    /** One heart leaf of the five-leaf clover pointing out at angle a (fan of triangles from just off the centre). */
    private static void heartLeaf(BufferBuilder bb, Matrix4f m, int cx, int cy, double a, double rl, double grow, float r, float g, float b, float al) {
        double R = rl * 1.23;   // the leaf's tip reaches about as far as the old leaves did
        double fx = Math.sin(a), fy = -Math.cos(a), sx = Math.cos(a), sy = Math.sin(a);
        double half = Math.PI / 5.0;
        double tipOff = (H_GAP * R * 0.5 - grow) / Math.sin(half);   // where the two slits meet this leaf
        double tx = cx + fx * tipOff, ty = cy + fy * tipOff;
        int steps = 28;
        double px = 0, py = 0;
        boolean have = false;
        for (int i = 0; i <= steps; i++) {
            double phi = -half + 2.0 * half * i / steps;
            double e = heartEdge(phi);
            if (e <= 0.0) continue;
            double rr = e * R + grow;
            double ux = Math.cos(phi), uy = Math.sin(phi);
            double qx = cx + (fx * ux + sx * uy) * rr, qy = cy + (fy * ux + sy * uy) * rr;
            if (have) {
                v(bb, m, (float) tx, (float) ty, r, g, b, al);
                v(bb, m, (float) px, (float) py, r, g, b, al);
                v(bb, m, (float) qx, (float) qy, r, g, b, al);
            }
            px = qx; py = qy; have = true;
        }
    }

    /** One heart-shaped clover leaf pointing out at angle a: two lobes and a point at the centre. */
    private static void leaf(BufferBuilder bb, Matrix4f m, int cx, int cy, double a, double rl, double grow, float r, float g, float b, float al) {
        if (leafLobe < 0.25) { heartLeaf(bb, m, cx, cy, a, rl, grow, r, g, b, al); return; }   // Asta's five
        double lobe = rl * leafLobe + grow;   // separate heart-shaped leaves, not one blob
        double off = rl * 0.27;
        double dist = rl * 0.74;
        double fx = Math.sin(a), fy = -Math.cos(a), sx = Math.cos(a), sy = Math.sin(a);
        double lx = cx + fx * dist, ly = cy + fy * dist;
        disc(bb, m, lx + sx * off, ly + sy * off, lobe, r, g, b, al);
        disc(bb, m, lx - sx * off, ly - sy * off, lobe, r, g, b, al);
        double tipX = cx - fx * grow, tipY = cy - fy * grow;
        double w = off + lobe * 0.75;
        v(bb, m, (float) tipX, (float) tipY, r, g, b, al);
        v(bb, m, (float) (lx + sx * w), (float) (ly + sy * w), r, g, b, al);
        v(bb, m, (float) (lx - sx * w), (float) (ly - sy * w), r, g, b, al);
    }
}
